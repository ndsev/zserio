#ifndef ZSERIO_READ_LIMITS_H_INC
#define ZSERIO_READ_LIMITS_H_INC

#include <cstddef>
#include <limits>

#include "zserio/Types.h"

/**
 * \file
 * Limits which bound the memory a single reader can create while reading data.
 *
 * The default limits are compiled into the zserio runtime library. They can be set by the following
 * definitions when the runtime library is built (see ReadLimits.cpp); other translation units do not need
 * them and are not affected by them.
 *
 * - ZSERIO_READ_MEMORY_LIMIT_MIN    Minimum memory limit in bytes (default 64 MiB).
 * - ZSERIO_READ_MEMORY_LIMIT_FACTOR Memory limit as a multiple of the size of the read buffer (default 1024).
 *
 * The default memory limit is the larger of the minimum and of the factor multiplied by the size of the read
 * buffer, so a value of 0 makes its part zero and both values 0 give a limit of 0 bytes. A value of -1 in
 * either definition switches the memory limit off. Any other negative value is ignored and the built-in default
 * applies.
 */

namespace zserio
{

namespace detail
{

/**
 * Calculates the memory limit in bytes as the larger of the minimum limit and of the factor multiplied by
 * the size of the read buffer. The multiplication saturates.
 *
 * \param memoryLimitMin Minimum memory limit in bytes, the maximum value of uint64_t for no limit.
 * \param memoryLimitFactor Factor to multiply the buffer size with, the maximum value of uint64_t for no limit.
 * \param bufferByteSize Size of the read buffer in bytes.
 *
 * \return Memory limit in bytes, the maximum value of uint64_t when either part is the maximum value.
 */
inline uint64_t calcReadMemoryLimit(uint64_t memoryLimitMin, uint64_t memoryLimitFactor, size_t bufferByteSize)
{
    // checked separately, as a factor without limit must not depend on the buffer size, which can be 0
    if (memoryLimitFactor == std::numeric_limits<uint64_t>::max())
    {
        return std::numeric_limits<uint64_t>::max();
    }

    const uint64_t byteSize = static_cast<uint64_t>(bufferByteSize);
    uint64_t relativeLimit = 0;
    if (memoryLimitFactor != 0)
    {
        relativeLimit = (byteSize > std::numeric_limits<uint64_t>::max() / memoryLimitFactor)
                ? std::numeric_limits<uint64_t>::max()
                : byteSize * memoryLimitFactor;
    }

    return (relativeLimit > memoryLimitMin) ? relativeLimit : memoryLimitMin;
}

/**
 * Converts the value of a memory limit build definition (ZSERIO_READ_MEMORY_LIMIT_MIN or
 * ZSERIO_READ_MEMORY_LIMIT_FACTOR) to the default value of its part of the memory limit.
 *
 * \param value Value of the build definition: the value of the part, 0 included, or -1 for no limit.
 * \param builtinValue Value of the part to use for any other value.
 *
 * \return Default value of the part, the maximum value of uint64_t for -1.
 */
constexpr uint64_t calcDefaultMemoryLimitPart(int64_t value, uint64_t builtinValue) noexcept
{
    return (value == -1)
            ? std::numeric_limits<uint64_t>::max()
            : ((value < 0) ? builtinValue : static_cast<uint64_t>(value));
}

} // namespace detail

/**
 * Limits which bound the memory a single reader can create while reading data.
 *
 * Each packed array read charges its number of elements multiplied by the size of one element in memory
 * (sizeof) against the memory limit, once, before its first element is created. A read which would exceed
 * the limit throws CppRuntimeException.
 *
 * The limit bounds how far reading can grow; it is not a budget of the memory really used. The charged amount
 * is an estimate: elements which own heap memory, such as choices and unions, use more than their sizeof, and
 * while an array grows, its old and its new memory exist at the same time.
 *
 * The amount charged only grows within one reader. Reading the same data again after the bit position was set
 * back charges it again.
 *
 * By default, the memory limit is the larger of 64 MiB and 1024 times the size of the read buffer.
 */
class ReadLimits
{
public:
    /** Memory limit value which switches the limit off. */
    static constexpr uint64_t UNLIMITED = std::numeric_limits<uint64_t>::max();

    /**
     * Default minimum memory limit in bytes, compiled into the runtime library
     * (see ZSERIO_READ_MEMORY_LIMIT_MIN). UNLIMITED when the runtime library was built with -1.
     */
    static const uint64_t DEFAULT_MEMORY_LIMIT_MIN;

    /**
     * Default memory limit factor for the read buffer size, compiled into the runtime library
     * (see ZSERIO_READ_MEMORY_LIMIT_FACTOR). UNLIMITED when the runtime library was built with -1.
     */
    static const uint64_t DEFAULT_MEMORY_LIMIT_FACTOR;

    /**
     * Built-in default minimum memory limit in bytes, used when ZSERIO_READ_MEMORY_LIMIT_MIN has no valid
     * value.
     */
    static constexpr uint64_t BUILTIN_MEMORY_LIMIT_MIN = UINT64_C(64) * 1024 * 1024;

    /** Built-in default memory limit factor, used when ZSERIO_READ_MEMORY_LIMIT_FACTOR has no valid value. */
    static constexpr uint64_t BUILTIN_MEMORY_LIMIT_FACTOR = 1024;

    /**
     * Default constructor sets the default limits.
     */
    ReadLimits() = default;

    /**
     * Sets a fixed memory limit which does not depend on the size of the read buffer.
     *
     * \param memoryLimit Memory limit in bytes. Only UNLIMITED switches the limit off, 0 is a limit of 0 bytes
     *                    which allows only empty arrays.
     */
    void setMemoryLimit(uint64_t memoryLimit)
    {
        m_memoryLimitMin = memoryLimit;
        m_memoryLimitFactor = 0;
        m_isFixed = true;
    }

    /**
     * Gets the memory limit which applies to a reader of a buffer of the given size.
     *
     * \param bufferByteSize Size of the read buffer in bytes.
     *
     * \return Memory limit in bytes, UNLIMITED when the limit is switched off.
     */
    uint64_t getMemoryLimit(size_t bufferByteSize) const
    {
        return m_isFixed ? m_memoryLimitMin
                         : detail::calcReadMemoryLimit(m_memoryLimitMin, m_memoryLimitFactor, bufferByteSize);
    }

private:
    uint64_t m_memoryLimitMin = DEFAULT_MEMORY_LIMIT_MIN;
    uint64_t m_memoryLimitFactor = DEFAULT_MEMORY_LIMIT_FACTOR;
    bool m_isFixed = false;
};

} // namespace zserio

#endif // ZSERIO_READ_LIMITS_H_INC
