#include <cstdint>
#include <limits>

#include "gtest/gtest.h"
#include "zserio/ReadLimits.h"

namespace zserio
{

TEST(ReadLimitsTest, defaultValues)
{
    ASSERT_EQ(UINT64_C(64) * 1024 * 1024, ReadLimits::DEFAULT_MEMORY_LIMIT_MIN);
    ASSERT_EQ(UINT64_C(1024), ReadLimits::DEFAULT_MEMORY_LIMIT_FACTOR);
    ASSERT_EQ(UINT64_C(64) * 1024 * 1024, ReadLimits::BUILTIN_MEMORY_LIMIT_MIN);
    ASSERT_EQ(UINT64_C(1024), ReadLimits::BUILTIN_MEMORY_LIMIT_FACTOR);
    ASSERT_EQ(UINT64_C(256), ReadLimits::DEFAULT_MAX_DEPTH);
    ASSERT_EQ(UINT64_C(256), ReadLimits::BUILTIN_MAX_DEPTH);
    ASSERT_EQ(std::numeric_limits<uint64_t>::max(), ReadLimits::UNLIMITED);
}

TEST(ReadLimitsTest, defaultMemoryLimit)
{
    const ReadLimits readLimits;
    const uint64_t minLimit = ReadLimits::DEFAULT_MEMORY_LIMIT_MIN;
    const uint64_t factor = ReadLimits::DEFAULT_MEMORY_LIMIT_FACTOR;

    ASSERT_EQ(minLimit, readLimits.getMemoryLimit(0));
    ASSERT_EQ(minLimit, readLimits.getMemoryLimit(1));
    ASSERT_EQ(minLimit, readLimits.getMemoryLimit(static_cast<size_t>(minLimit / factor)));
    ASSERT_EQ(minLimit + factor, readLimits.getMemoryLimit(static_cast<size_t>(minLimit / factor + 1)));
    ASSERT_EQ(factor * 1024 * 1024, readLimits.getMemoryLimit(1024 * 1024));
}

TEST(ReadLimitsTest, setMemoryLimit)
{
    ReadLimits readLimits;
    readLimits.setMemoryLimit(1000);
    ASSERT_EQ(1000, readLimits.getMemoryLimit(0));
    ASSERT_EQ(1000, readLimits.getMemoryLimit(1024 * 1024));

    readLimits.setMemoryLimit(ReadLimits::UNLIMITED);
    ASSERT_EQ(ReadLimits::UNLIMITED, readLimits.getMemoryLimit(0));
    ASSERT_EQ(ReadLimits::UNLIMITED, readLimits.getMemoryLimit(1024 * 1024));

    // only UNLIMITED switches a set limit off, 0 is a limit of 0 bytes
    readLimits.setMemoryLimit(0);
    ASSERT_EQ(0, readLimits.getMemoryLimit(0));
    ASSERT_EQ(0, readLimits.getMemoryLimit(1024 * 1024));
}

TEST(ReadLimitsTest, defaultMaxDepth)
{
    const ReadLimits readLimits;
    ASSERT_EQ(ReadLimits::DEFAULT_MAX_DEPTH, readLimits.getMaxDepth());
}

TEST(ReadLimitsTest, setMaxDepth)
{
    ReadLimits readLimits;
    readLimits.setMaxDepth(10);
    ASSERT_EQ(10, readLimits.getMaxDepth());

    readLimits.setMaxDepth(ReadLimits::UNLIMITED);
    ASSERT_EQ(ReadLimits::UNLIMITED, readLimits.getMaxDepth());

    // only UNLIMITED switches the limit off, 0 is a limit
    readLimits.setMaxDepth(0);
    ASSERT_EQ(0, readLimits.getMaxDepth());

    // the memory limit is independent of the maximum depth
    readLimits.setMaxDepth(10);
    readLimits.setMemoryLimit(1000);
    ASSERT_EQ(10, readLimits.getMaxDepth());
    ASSERT_EQ(1000, readLimits.getMemoryLimit(0));
}

TEST(ReadLimitsTest, copy)
{
    ReadLimits readLimits;
    readLimits.setMemoryLimit(1000);
    readLimits.setMaxDepth(10);
    const ReadLimits readLimitsCopy(readLimits);
    ASSERT_EQ(1000, readLimitsCopy.getMemoryLimit(1024 * 1024));
    ASSERT_EQ(10, readLimitsCopy.getMaxDepth());

    ReadLimits readLimitsAssigned;
    readLimitsAssigned = readLimits;
    ASSERT_EQ(1000, readLimitsAssigned.getMemoryLimit(1024 * 1024));
    ASSERT_EQ(10, readLimitsAssigned.getMaxDepth());
}

TEST(ReadLimitsTest, calcReadMemoryLimit)
{
    // both parts
    ASSERT_EQ(100, detail::calcReadMemoryLimit(100, 10, 0));
    ASSERT_EQ(100, detail::calcReadMemoryLimit(100, 10, 10));
    ASSERT_EQ(110, detail::calcReadMemoryLimit(100, 10, 11));

    // minimum only
    ASSERT_EQ(100, detail::calcReadMemoryLimit(100, 0, 0));
    ASSERT_EQ(100, detail::calcReadMemoryLimit(100, 0, 1024 * 1024));

    // factor only
    ASSERT_EQ(0, detail::calcReadMemoryLimit(0, 10, 0));
    ASSERT_EQ(10240, detail::calcReadMemoryLimit(0, 10, 1024));

    // both parts 0 give a limit of 0 bytes
    ASSERT_EQ(0, detail::calcReadMemoryLimit(0, 0, 0));
    ASSERT_EQ(0, detail::calcReadMemoryLimit(0, 0, 1024));

    // either part without limit switches the limit off
    ASSERT_EQ(ReadLimits::UNLIMITED, detail::calcReadMemoryLimit(ReadLimits::UNLIMITED, 0, 0));
    ASSERT_EQ(ReadLimits::UNLIMITED, detail::calcReadMemoryLimit(ReadLimits::UNLIMITED, 10, 1024));
    ASSERT_EQ(ReadLimits::UNLIMITED, detail::calcReadMemoryLimit(0, ReadLimits::UNLIMITED, 0));
    ASSERT_EQ(ReadLimits::UNLIMITED, detail::calcReadMemoryLimit(100, ReadLimits::UNLIMITED, 1024));

    // saturation
    const size_t maxSize = std::numeric_limits<size_t>::max();
    ASSERT_EQ(std::numeric_limits<uint64_t>::max(),
            detail::calcReadMemoryLimit(0, std::numeric_limits<uint64_t>::max(), 2));
    ASSERT_EQ(static_cast<uint64_t>(maxSize), detail::calcReadMemoryLimit(0, 1, maxSize));
#if SIZE_MAX == UINT64_MAX
    ASSERT_EQ(std::numeric_limits<uint64_t>::max(), detail::calcReadMemoryLimit(0, 2, maxSize));
#else
    ASSERT_EQ(static_cast<uint64_t>(maxSize) * 2, detail::calcReadMemoryLimit(0, 2, maxSize));
#endif
}

namespace
{

// the default memory limit which the runtime library gets when it is built with the given definition values
uint64_t defaultMemoryLimit(int64_t memoryLimitMin, int64_t memoryLimitFactor, size_t bufferByteSize)
{
    return detail::calcReadMemoryLimit(
            detail::calcDefaultReadLimit(memoryLimitMin, ReadLimits::BUILTIN_MEMORY_LIMIT_MIN),
            detail::calcDefaultReadLimit(memoryLimitFactor, ReadLimits::BUILTIN_MEMORY_LIMIT_FACTOR),
            bufferByteSize);
}

} // namespace

TEST(ReadLimitsTest, calcDefaultReadLimit)
{
    // the value of the limit, 0 included
    ASSERT_EQ(0, detail::calcDefaultReadLimit(0, 1024));
    ASSERT_EQ(1, detail::calcDefaultReadLimit(1, 1024));
    ASSERT_EQ(1000, detail::calcDefaultReadLimit(1000, 1024));
    ASSERT_EQ(static_cast<uint64_t>(std::numeric_limits<int64_t>::max()),
            detail::calcDefaultReadLimit(std::numeric_limits<int64_t>::max(), 1024));

    // -1 switches the limit off
    ASSERT_EQ(ReadLimits::UNLIMITED, detail::calcDefaultReadLimit(-1, 1024));

    // any other value gives the built-in default
    ASSERT_EQ(1024, detail::calcDefaultReadLimit(-2, 1024));
    ASSERT_EQ(1024, detail::calcDefaultReadLimit(std::numeric_limits<int64_t>::min(), 1024));

    // the same mapping for the maximum depth
    ASSERT_EQ(0, detail::calcDefaultReadLimit(0, ReadLimits::BUILTIN_MAX_DEPTH));
    ASSERT_EQ(1024, detail::calcDefaultReadLimit(1024, ReadLimits::BUILTIN_MAX_DEPTH));
    ASSERT_EQ(ReadLimits::UNLIMITED, detail::calcDefaultReadLimit(-1, ReadLimits::BUILTIN_MAX_DEPTH));
    ASSERT_EQ(ReadLimits::BUILTIN_MAX_DEPTH, detail::calcDefaultReadLimit(-2, ReadLimits::BUILTIN_MAX_DEPTH));
}

TEST(ReadLimitsTest, memoryLimitMinDefinition)
{
    // the factor keeps its built-in default, the buffer of 1 KiB gives 1 MiB by the factor
    const size_t bufferByteSize = 1024;
    const uint64_t byFactor = ReadLimits::BUILTIN_MEMORY_LIMIT_FACTOR * bufferByteSize;
    const int64_t builtinFactor = static_cast<int64_t>(ReadLimits::BUILTIN_MEMORY_LIMIT_FACTOR);

    // not set: the runtime library is built without the definitions
    ASSERT_EQ(ReadLimits::BUILTIN_MEMORY_LIMIT_MIN, ReadLimits::DEFAULT_MEMORY_LIMIT_MIN);
    ASSERT_EQ(ReadLimits::BUILTIN_MEMORY_LIMIT_MIN, ReadLimits().getMemoryLimit(bufferByteSize));

    // -1 switches the memory limit off
    ASSERT_EQ(ReadLimits::UNLIMITED, defaultMemoryLimit(-1, builtinFactor, bufferByteSize));

    // 0 makes the minimum zero
    ASSERT_EQ(byFactor, defaultMemoryLimit(0, builtinFactor, bufferByteSize));
    ASSERT_EQ(0, defaultMemoryLimit(0, builtinFactor, 0));

    // another negative value gives the built-in default
    ASSERT_EQ(ReadLimits::BUILTIN_MEMORY_LIMIT_MIN, defaultMemoryLimit(-2, builtinFactor, bufferByteSize));

    // a positive value is the minimum
    ASSERT_EQ(UINT64_C(2) * 1024 * 1024, defaultMemoryLimit(2 * 1024 * 1024, builtinFactor, bufferByteSize));
    ASSERT_EQ(byFactor, defaultMemoryLimit(1000, builtinFactor, bufferByteSize));
}

TEST(ReadLimitsTest, memoryLimitFactorDefinition)
{
    // the minimum keeps its built-in default, the buffer of 1 MiB gives more by the factor
    const size_t bufferByteSize = 1024 * 1024;
    const int64_t builtinMin = static_cast<int64_t>(ReadLimits::BUILTIN_MEMORY_LIMIT_MIN);

    // not set: the runtime library is built without the definitions
    ASSERT_EQ(ReadLimits::BUILTIN_MEMORY_LIMIT_FACTOR, ReadLimits::DEFAULT_MEMORY_LIMIT_FACTOR);
    ASSERT_EQ(ReadLimits::BUILTIN_MEMORY_LIMIT_FACTOR * bufferByteSize,
            ReadLimits().getMemoryLimit(bufferByteSize));

    // -1 switches the memory limit off, also for an empty buffer
    ASSERT_EQ(ReadLimits::UNLIMITED, defaultMemoryLimit(builtinMin, -1, bufferByteSize));
    ASSERT_EQ(ReadLimits::UNLIMITED, defaultMemoryLimit(builtinMin, -1, 0));

    // 0 makes the factor zero, both 0 give a limit of 0 bytes
    ASSERT_EQ(ReadLimits::BUILTIN_MEMORY_LIMIT_MIN, defaultMemoryLimit(builtinMin, 0, bufferByteSize));
    ASSERT_EQ(0, defaultMemoryLimit(0, 0, bufferByteSize));

    // another negative value gives the built-in default
    ASSERT_EQ(ReadLimits::BUILTIN_MEMORY_LIMIT_FACTOR * bufferByteSize,
            defaultMemoryLimit(builtinMin, -2, bufferByteSize));

    // a positive value is the factor
    ASSERT_EQ(UINT64_C(100) * bufferByteSize, defaultMemoryLimit(builtinMin, 100, bufferByteSize));
    ASSERT_EQ(ReadLimits::BUILTIN_MEMORY_LIMIT_MIN, defaultMemoryLimit(builtinMin, 10, bufferByteSize));
}

} // namespace zserio
