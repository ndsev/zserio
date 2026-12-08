#ifndef ZSERIO_READ_LIMITS_H_INC
#define ZSERIO_READ_LIMITS_H_INC

#include <cstddef>
#include <limits>

#include "zserio/Types.h"

/**
 * \file
 * Limits which bound the memory a single reader can create and the nesting depth it can read.
 *
 * The default limits are compiled into the zserio runtime library. They can be set by the following
 * definitions when the runtime library is built (see ReadLimits.cpp); other translation units do not need
 * them and are not affected by them.
 *
 * - ZSERIO_READ_MEMORY_LIMIT_MIN    Minimum memory limit in bytes (default 64 MiB).
 * - ZSERIO_READ_MEMORY_LIMIT_FACTOR Memory limit as a multiple of the size of the read buffer (default 1024).
 * - ZSERIO_READ_MAX_DEPTH           Maximum nesting depth of recursive types (default 256).
 *
 * The default memory limit is the larger of both memory values. A value of 0 removes its part of the limit,
 * when both values are 0, the memory limit is switched off.
 *
 * ZSERIO_READ_MAX_DEPTH is the maximum number of levels, 0 included; -1 switches the depth limit off. Any other
 * value is ignored and the built-in default of 256 levels applies.
 */

namespace zserio
{

namespace detail
{

/**
 * Calculates the memory limit in bytes as the larger of the minimum limit and of the factor multiplied by
 * the size of the read buffer. The multiplication saturates.
 *
 * \param memoryLimitMin Minimum memory limit in bytes, 0 removes this part of the limit.
 * \param memoryLimitFactor Factor to multiply the buffer size with, 0 removes this part of the limit.
 * \param bufferByteSize Size of the read buffer in bytes.
 *
 * \return Memory limit in bytes, or the maximum value of uint64_t when both parts are 0.
 */
inline uint64_t calcReadMemoryLimit(uint64_t memoryLimitMin, uint64_t memoryLimitFactor, size_t bufferByteSize)
{
    if (memoryLimitMin == 0 && memoryLimitFactor == 0)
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
 * Converts the value of the build definition ZSERIO_READ_MAX_DEPTH to the default maximum depth.
 *
 * \param value Value of the build definition: the maximum number of levels, 0 included, or -1 for no limit.
 * \param builtinMaxDepth Maximum depth to use for any other value.
 *
 * \return Default maximum depth, the maximum value of uint64_t for -1.
 */
constexpr uint64_t calcDefaultMaxDepth(int64_t value, uint64_t builtinMaxDepth)
{
    return (value == -1)
            ? std::numeric_limits<uint64_t>::max()
            : ((value < 0) ? builtinMaxDepth : static_cast<uint64_t>(value));
}

} // namespace detail

/**
 * Limits which bound the memory a single reader can create and the nesting depth it can read.
 *
 * Every array read charges its number of elements multiplied by the size of one element in memory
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
 *
 * Each read of a recursive field, a field whose type is the type that contains it, enters one nesting level
 * and leaves it when that read ends. Such a field is an optional field, which counts when it is present, or an
 * array, which counts also when it is empty. A read which would exceed the maximum depth throws
 * CppRuntimeException. By default, the maximum depth is 256 levels. The JSON reader applies the same limit when
 * it creates the value of a recursive field.
 *
 * Only UNLIMITED switches a set maximum depth off, a maximum depth of 0 levels allows no recursive field to be
 * read.
 */
class ReadLimits
{
public:
    /** Limit value which switches the limit off. */
    static constexpr uint64_t UNLIMITED = std::numeric_limits<uint64_t>::max();

    /**
     * Default minimum memory limit in bytes, compiled into the runtime library
     * (see ZSERIO_READ_MEMORY_LIMIT_MIN).
     */
    static const uint64_t DEFAULT_MEMORY_LIMIT_MIN;

    /**
     * Default memory limit factor for the read buffer size, compiled into the runtime library
     * (see ZSERIO_READ_MEMORY_LIMIT_FACTOR).
     */
    static const uint64_t DEFAULT_MEMORY_LIMIT_FACTOR;

    /**
     * Default maximum nesting depth of recursive types, compiled into the runtime library
     * (see ZSERIO_READ_MAX_DEPTH). UNLIMITED when the runtime library was built with -1.
     */
    static const uint64_t DEFAULT_MAX_DEPTH;

    /** Built-in default maximum nesting depth, used when ZSERIO_READ_MAX_DEPTH has no valid value. */
    static constexpr uint64_t BUILTIN_MAX_DEPTH = 256;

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

    /**
     * Sets the maximum nesting depth of recursive types.
     *
     * \param maxDepth Maximum number of nesting levels. Only UNLIMITED switches the limit off, 0 is a limit of
     *                 0 levels which allows no recursive field to be read.
     */
    void setMaxDepth(uint64_t maxDepth)
    {
        m_maxDepth = maxDepth;
    }

    /**
     * Gets the maximum nesting depth of recursive types.
     *
     * \return Maximum number of nesting levels, UNLIMITED when the limit is switched off.
     */
    uint64_t getMaxDepth() const
    {
        return m_maxDepth;
    }

private:
    uint64_t m_memoryLimitMin = DEFAULT_MEMORY_LIMIT_MIN;
    uint64_t m_memoryLimitFactor = DEFAULT_MEMORY_LIMIT_FACTOR;
    bool m_isFixed = false;
    uint64_t m_maxDepth = DEFAULT_MAX_DEPTH;
};

} // namespace zserio

#endif // ZSERIO_READ_LIMITS_H_INC
