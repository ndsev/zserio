package zserio.runtime.io;

/**
 * Limits which bound the memory a single reader can create while reading data.
 * <p>
 * Each array read charges its number of elements multiplied by the size of one element in memory against
 * the memory limit, once, before its first element is created. A read which would exceed the limit throws
 * IOException. The size of one element is the width of a primitive element, 8 bytes for an element of an enum
 * type and 24 bytes for any other object element (a reference and a minimal object). The charged amount is
 * an estimate: the memory really used can be higher, especially while an array grows.
 * <p>
 * The amount charged only grows within one reader. Reading the same data again after the bit position was set
 * back charges it again.
 * <p>
 * By default, the memory limit is the larger of 64 MiB and 1024 times the size of the read buffer.
 */
public final class ReadLimits
{
    /** Memory limit value which switches the limit off. */
    public static final long UNLIMITED = Long.MAX_VALUE;

    /** Default minimum memory limit in bytes. */
    public static final long DEFAULT_MEMORY_LIMIT_MIN = 64L * 1024 * 1024;

    /** Default memory limit factor for the read buffer size. */
    public static final long DEFAULT_MEMORY_LIMIT_FACTOR = 1024;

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
     * @param memoryLimit Memory limit in bytes. UNLIMITED or 0 switch the limit off.
     *
     * @throws IllegalArgumentException If the memory limit is negative.
     */
    public void setMemoryLimit(long memoryLimit)
    {
        if (memoryLimit < 0)
            throw new IllegalArgumentException("ReadLimits: Memory limit must not be negative!");

        memoryLimitMin = memoryLimit;
        memoryLimitFactor = 0;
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
        return calcMemoryLimit(memoryLimitMin, memoryLimitFactor, bufferByteSize);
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

    private long memoryLimitMin;
    private long memoryLimitFactor;
}
