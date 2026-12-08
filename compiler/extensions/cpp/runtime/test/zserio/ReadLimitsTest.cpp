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

TEST(ReadLimitsTest, calcDefaultMaxDepth)
{
    // the maximum number of levels, 0 included
    ASSERT_EQ(0, detail::calcDefaultMaxDepth(0, 256));
    ASSERT_EQ(1, detail::calcDefaultMaxDepth(1, 256));
    ASSERT_EQ(1024, detail::calcDefaultMaxDepth(1024, 256));
    ASSERT_EQ(static_cast<uint64_t>(std::numeric_limits<int64_t>::max()),
            detail::calcDefaultMaxDepth(std::numeric_limits<int64_t>::max(), 256));

    // -1 switches the limit off
    ASSERT_EQ(ReadLimits::UNLIMITED, detail::calcDefaultMaxDepth(-1, 256));

    // any other value gives the built-in default
    ASSERT_EQ(256, detail::calcDefaultMaxDepth(-2, 256));
    ASSERT_EQ(256, detail::calcDefaultMaxDepth(std::numeric_limits<int64_t>::min(), 256));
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

    // switched off
    ASSERT_EQ(std::numeric_limits<uint64_t>::max(), detail::calcReadMemoryLimit(0, 0, 0));
    ASSERT_EQ(std::numeric_limits<uint64_t>::max(), detail::calcReadMemoryLimit(0, 0, 1024));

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

} // namespace zserio
