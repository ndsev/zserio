package zserio.runtime.io;

/**
 * Limits which bound the memory a single reader can create and the nesting depth it can read.
 * <p>
 * Every array read charges its number of elements multiplied by the size of one element in memory
 * against the memory limit, once, before its first element is created. A read which would exceed the limit
 * throws IOException. The size of one element is the width of a primitive element, 8 bytes for an element of
 * an enum type and 24 bytes for any other object element (a reference and a minimal object).
 * <p>
 * The limit bounds how far reading can grow; it is not a budget of the memory really used. The 24 bytes per
 * object element are a floor, not a bound: a real object, its fields and the objects it holds take more, by a
 * factor which depends on the schema. While an array grows, its old and its new storage also exist at the same
 * time.
 * <p>
 * The amount charged only grows within one reader. Reading the same data again after the bit position was set
 * back charges it again.
 * <p>
 * By default, the memory limit is the larger of 64 MiB and 1024 times the size of the read buffer. These
 * defaults can be set for the whole process by the system properties {@code zserio.readMemoryLimitMin}
 * (minimum memory limit in bytes) and {@code zserio.readMemoryLimitFactor} (multiple of the read buffer size),
 * which are read once when this class is loaded. A value of 0 removes its part of the limit, when both values
 * are 0, the memory limit is switched off. A value which is not a non-negative integer is ignored. This differs
 * from {@link #setMemoryLimit(long)}, where 0 is a limit of 0 bytes and only {@link #UNLIMITED} switches the
 * limit off.
 * <p>
 * Each read of a recursive field, a field whose type is the type that contains it, enters one nesting level
 * and leaves it when that read ends. Such a field is an optional field, which counts when it is present, or an
 * array, which counts also when it is empty. A read which would exceed the maximum depth throws IOException.
 * By default, the maximum depth is 256 levels. This default can be set for the whole process by the system
 * property {@code zserio.readMaxDepth}, which is read once when this class is loaded: the maximum number of
 * levels, 0 included, or -1, which switches the depth limit off. A value which is not one of them is ignored.
 * The JSON reader applies the same limit when it creates the value of a recursive field.
 */
public final class ReadLimits
{
    /** Limit value which switches the limit off. */
    public static final long UNLIMITED = Long.MAX_VALUE;

    /** System property which sets the default minimum memory limit in bytes. */
    public static final String MEMORY_LIMIT_MIN_PROPERTY = "zserio.readMemoryLimitMin";

    /** System property which sets the default memory limit factor for the read buffer size. */
    public static final String MEMORY_LIMIT_FACTOR_PROPERTY = "zserio.readMemoryLimitFactor";

    /** System property which sets the default maximum nesting depth of recursive types. */
    public static final String MAX_DEPTH_PROPERTY = "zserio.readMaxDepth";

    /** Built-in default minimum memory limit in bytes, used when the system property is not set. */
    public static final long BUILTIN_MEMORY_LIMIT_MIN = 64L * 1024 * 1024;

    /** Built-in default memory limit factor, used when the system property is not set. */
    public static final long BUILTIN_MEMORY_LIMIT_FACTOR = 1024;

    /** Built-in default maximum nesting depth of recursive types, used when the system property is not set. */
    public static final long BUILTIN_MAX_DEPTH = 256;

    /** Default minimum memory limit in bytes (see {@link #MEMORY_LIMIT_MIN_PROPERTY}). */
    public static final long DEFAULT_MEMORY_LIMIT_MIN =
            readDefault(MEMORY_LIMIT_MIN_PROPERTY, BUILTIN_MEMORY_LIMIT_MIN);

    /** Default memory limit factor for the read buffer size (see {@link #MEMORY_LIMIT_FACTOR_PROPERTY}). */
    public static final long DEFAULT_MEMORY_LIMIT_FACTOR =
            readDefault(MEMORY_LIMIT_FACTOR_PROPERTY, BUILTIN_MEMORY_LIMIT_FACTOR);

    /**
     * Default maximum nesting depth of recursive types (see {@link #MAX_DEPTH_PROPERTY}), UNLIMITED when the
     * property is -1.
     */
    public static final long DEFAULT_MAX_DEPTH = readMaxDepthDefault(MAX_DEPTH_PROPERTY, BUILTIN_MAX_DEPTH);

    /**
     * Constructor which sets the default limits.
     */
    public ReadLimits()
    {
        memoryLimitMin = DEFAULT_MEMORY_LIMIT_MIN;
        memoryLimitFactor = DEFAULT_MEMORY_LIMIT_FACTOR;
        maxDepth = DEFAULT_MAX_DEPTH;
    }

    /**
     * Sets a fixed memory limit which does not depend on the size of the read buffer.
     *
     * @param memoryLimit Memory limit in bytes. Only UNLIMITED switches the limit off, 0 is a limit of 0 bytes
     *                    which allows only empty arrays.
     *
     * @throws IllegalArgumentException If the memory limit is negative.
     */
    public void setMemoryLimit(long memoryLimit)
    {
        if (memoryLimit < 0)
            throw new IllegalArgumentException("ReadLimits: Memory limit must not be negative!");

        memoryLimitMin = memoryLimit;
        memoryLimitFactor = 0;
        isFixed = true;
    }

    /**
     * Gets the memory limit which applies to a reader of a buffer of the given size.
     *
     * @param bufferByteSize Size of the read buffer in bytes.
     *
     * @return Memory limit in bytes, UNLIMITED when the limit is switched off.
     */
    public long getMemoryLimit(long bufferByteSize)
    {
        return isFixed ? memoryLimitMin : calcMemoryLimit(memoryLimitMin, memoryLimitFactor, bufferByteSize);
    }

    /**
     * Sets the maximum nesting depth of recursive types.
     *
     * @param maxDepth Maximum number of nesting levels. Only UNLIMITED switches the limit off, 0 is a limit of
     *                 0 levels which allows no recursive field to be read.
     *
     * @throws IllegalArgumentException If the maximum depth is negative.
     */
    public void setMaxDepth(long maxDepth)
    {
        if (maxDepth < 0)
            throw new IllegalArgumentException("ReadLimits: Maximum depth must not be negative!");

        this.maxDepth = maxDepth;
    }

    /**
     * Gets the maximum nesting depth of recursive types.
     *
     * @return Maximum number of nesting levels, UNLIMITED when the limit is switched off.
     */
    public long getMaxDepth()
    {
        return maxDepth;
    }

    /**
     * Calculates the memory limit as the larger of the minimum limit and of the factor multiplied by
     * the size of the read buffer. The multiplication saturates.
     *
     * @param memoryLimitMin Minimum memory limit in bytes, 0 removes this part of the limit.
     * @param memoryLimitFactor Factor to multiply the buffer size with, 0 removes this part of the limit.
     * @param bufferByteSize Size of the read buffer in bytes.
     *
     * @return Memory limit in bytes, UNLIMITED when both parts are 0.
     */
    static long calcMemoryLimit(long memoryLimitMin, long memoryLimitFactor, long bufferByteSize)
    {
        if (memoryLimitMin == 0 && memoryLimitFactor == 0)
            return UNLIMITED;

        long relativeLimit = 0;
        if (memoryLimitFactor != 0)
        {
            relativeLimit = (bufferByteSize > UNLIMITED / memoryLimitFactor)
                    ? UNLIMITED
                    : bufferByteSize * memoryLimitFactor;
        }

        return Math.max(relativeLimit, memoryLimitMin);
    }

    /**
     * Reads a default value from a system property.
     *
     * @param property Name of the system property.
     * @param builtinValue Value to use when the property is not set or is not a non-negative integer.
     *
     * @return Default value.
     */
    static long readDefault(String property, long builtinValue)
    {
        final String value;
        try
        {
            value = System.getProperty(property);
        }
        catch (SecurityException exception)
        {
            return builtinValue;
        }

        if (value == null)
            return builtinValue;

        try
        {
            final long parsedValue = Long.parseLong(value.trim());
            return (parsedValue < 0) ? builtinValue : parsedValue;
        }
        catch (NumberFormatException exception)
        {
            return builtinValue;
        }
    }

    /**
     * Reads the default maximum depth from a system property: the maximum number of levels, 0 included, or -1
     * for no limit.
     *
     * @param property Name of the system property.
     * @param builtinValue Value to use when the property is not set or has another value.
     *
     * @return Default maximum depth, UNLIMITED for -1.
     */
    static long readMaxDepthDefault(String property, long builtinValue)
    {
        final String value;
        try
        {
            value = System.getProperty(property);
        }
        catch (SecurityException exception)
        {
            return builtinValue;
        }

        if (value == null)
            return builtinValue;

        try
        {
            final long parsedValue = Long.parseLong(value.trim());
            if (parsedValue == -1)
                return UNLIMITED;

            return (parsedValue < 0) ? builtinValue : parsedValue;
        }
        catch (NumberFormatException exception)
        {
            return builtinValue;
        }
    }

    private long memoryLimitMin;
    private long memoryLimitFactor;
    private boolean isFixed = false;
    private long maxDepth;
}
