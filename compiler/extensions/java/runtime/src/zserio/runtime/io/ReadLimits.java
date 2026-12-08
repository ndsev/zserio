package zserio.runtime.io;

/**
 * Limits which bound the memory a single reader can create while reading data.
 * <p>
 * Each packed array read charges its number of elements multiplied by the size of one element in memory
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
 * which are read once when this class is loaded. The limit is the larger of the minimum and of the factor times
 * the size of the read buffer, so a value of 0 makes its part zero and both values 0 give a limit of 0 bytes.
 * A value of -1 in either property switches the memory limit off. A value which is not one of them is ignored.
 */
public final class ReadLimits
{
    /** Memory limit value which switches the limit off. */
    public static final long UNLIMITED = Long.MAX_VALUE;

    /** System property which sets the default minimum memory limit in bytes. */
    public static final String MEMORY_LIMIT_MIN_PROPERTY = "zserio.readMemoryLimitMin";

    /** System property which sets the default memory limit factor for the read buffer size. */
    public static final String MEMORY_LIMIT_FACTOR_PROPERTY = "zserio.readMemoryLimitFactor";

    /** Built-in default minimum memory limit in bytes, used when the system property is not set. */
    public static final long BUILTIN_MEMORY_LIMIT_MIN = 64L * 1024 * 1024;

    /** Built-in default memory limit factor, used when the system property is not set. */
    public static final long BUILTIN_MEMORY_LIMIT_FACTOR = 1024;

    /** Default minimum memory limit in bytes (see {@link #MEMORY_LIMIT_MIN_PROPERTY}), UNLIMITED for -1. */
    public static final long DEFAULT_MEMORY_LIMIT_MIN =
            readDefault(MEMORY_LIMIT_MIN_PROPERTY, BUILTIN_MEMORY_LIMIT_MIN);

    /**
     * Default memory limit factor for the read buffer size (see {@link #MEMORY_LIMIT_FACTOR_PROPERTY}),
     * UNLIMITED for -1.
     */
    public static final long DEFAULT_MEMORY_LIMIT_FACTOR =
            readDefault(MEMORY_LIMIT_FACTOR_PROPERTY, BUILTIN_MEMORY_LIMIT_FACTOR);

    /**
     * Constructor which sets the default limits.
     */
    public ReadLimits()
    {
        memoryLimitMin = DEFAULT_MEMORY_LIMIT_MIN;
        memoryLimitFactor = DEFAULT_MEMORY_LIMIT_FACTOR;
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
     * Calculates the memory limit as the larger of the minimum limit and of the factor multiplied by
     * the size of the read buffer. The multiplication saturates.
     *
     * @param memoryLimitMin Minimum memory limit in bytes, UNLIMITED for no limit.
     * @param memoryLimitFactor Factor to multiply the buffer size with, UNLIMITED for no limit.
     * @param bufferByteSize Size of the read buffer in bytes.
     *
     * @return Memory limit in bytes, UNLIMITED when either part is UNLIMITED.
     */
    static long calcMemoryLimit(long memoryLimitMin, long memoryLimitFactor, long bufferByteSize)
    {
        // checked separately, as a factor without limit must not depend on the buffer size, which can be 0
        if (memoryLimitFactor == UNLIMITED)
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
     * Reads the default value of a part of the memory limit from a system property: the value of the part,
     * 0 included, or -1 for no limit.
     *
     * @param property Name of the system property.
     * @param builtinValue Value to use when the property is not set or has another value.
     *
     * @return Default value, UNLIMITED for -1.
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
}
