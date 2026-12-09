// The build definitions are set here before the header is included, as an application could set them in
// its own translation units. The defaults are compiled into the runtime library, so they must not change.
#define ZSERIO_READ_MEMORY_LIMIT_MIN 1
#define ZSERIO_READ_MEMORY_LIMIT_FACTOR 1
#define ZSERIO_READ_MAX_DEPTH 1

#include "gtest/gtest.h"
#include "zserio/ReadLimits.h"

namespace zserio
{

TEST(ReadLimitsDefinitionsTest, definitionsOutsideRuntimeLibraryDoNotChangeDefaults)
{
    // the definitions are in effect in this translation unit
    ASSERT_EQ(1, ZSERIO_READ_MEMORY_LIMIT_MIN);
    ASSERT_EQ(1, ZSERIO_READ_MEMORY_LIMIT_FACTOR);
    ASSERT_EQ(1, ZSERIO_READ_MAX_DEPTH);

    ASSERT_EQ(UINT64_C(64) * 1024 * 1024, ReadLimits::DEFAULT_MEMORY_LIMIT_MIN);
    ASSERT_EQ(UINT64_C(1024), ReadLimits::DEFAULT_MEMORY_LIMIT_FACTOR);
    ASSERT_EQ(UINT64_C(64) * 1024 * 1024, ReadLimits().getMemoryLimit(16));
    ASSERT_EQ(UINT64_C(256), ReadLimits::DEFAULT_MAX_DEPTH);
    ASSERT_EQ(UINT64_C(256), ReadLimits().getMaxDepth());
}

} // namespace zserio
