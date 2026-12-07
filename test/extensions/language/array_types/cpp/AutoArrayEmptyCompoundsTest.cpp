#include <vector>

#include "array_types/auto_array_empty_compounds/AutoArray.h"
#include "gtest/gtest.h"
#include "zserio/CppRuntimeException.h"
#include "zserio/ReadLimits.h"
#include "zserio/RebindAlloc.h"
#include "zserio/SerializeUtil.h"

namespace array_types
{
namespace auto_array_empty_compounds
{

using allocator_type = AutoArray::allocator_type;
template <typename T>
using vector_type = zserio::vector<T, allocator_type>;

class AutoArrayEmptyCompoundsTest : public ::testing::Test
{
protected:
    static AutoArray createAutoArray(size_t numElements)
    {
        AutoArray autoArray{vector_type<EmptyStruct>(numElements),
                vector_type<DisabledFieldsStruct>(numElements), vector_type<EmptyCaseChoice>(numElements)};
        autoArray.initializeChildren();
        return autoArray;
    }

    static uint64_t calcNeededMemory(size_t numElements)
    {
        return numElements * (sizeof(EmptyStruct) + sizeof(DisabledFieldsStruct) + sizeof(EmptyCaseChoice));
    }
};

TEST_F(AutoArrayEmptyCompoundsTest, bitSizeOf)
{
    // only the three array lengths occupy bits
    AutoArray autoArray = createAutoArray(5);
    ASSERT_EQ(3 * 8, autoArray.bitSizeOf());
}

TEST_F(AutoArrayEmptyCompoundsTest, readWithMemoryLimit)
{
    const size_t numElements = 5;
    AutoArray autoArray = createAutoArray(numElements);
    const zserio::BitBuffer bitBuffer = zserio::serialize(autoArray);
    const uint64_t neededMemory = calcNeededMemory(numElements);

    // limit which is exactly enough
    {
        zserio::ReadLimits readLimits;
        readLimits.setMemoryLimit(neededMemory);
        zserio::BitStreamReader reader(bitBuffer, zserio::ArrayPreallocation(), readLimits);
        const AutoArray readAutoArray(reader);
        ASSERT_EQ(autoArray, readAutoArray);
        ASSERT_EQ(neededMemory, reader.getMemoryUsed());
    }

    // limit which is one byte too small
    {
        zserio::ReadLimits readLimits;
        readLimits.setMemoryLimit(neededMemory - 1);
        zserio::BitStreamReader reader(bitBuffer, zserio::ArrayPreallocation(), readLimits);
        ASSERT_THROW(AutoArray readAutoArray(reader), zserio::CppRuntimeException);
    }
}

TEST_F(AutoArrayEmptyCompoundsTest, deserializeWithMemoryLimit)
{
    const size_t numElements = 5;
    AutoArray autoArray = createAutoArray(numElements);
    const zserio::BitBuffer bitBuffer = zserio::serialize(autoArray);
    const uint64_t neededMemory = calcNeededMemory(numElements);

    zserio::ReadLimits readLimits;
    readLimits.setMemoryLimit(neededMemory);
    ASSERT_EQ(autoArray, zserio::deserialize<AutoArray>(bitBuffer, readLimits));

    readLimits.setMemoryLimit(neededMemory - 1);
    try
    {
        zserio::deserialize<AutoArray>(bitBuffer, readLimits);
        FAIL() << "Expected CppRuntimeException!";
    }
    catch (const zserio::CppRuntimeException& exception)
    {
        ASSERT_STREQ("BitStreamReader: Memory limit exceeded while reading an array!", exception.what());
    }
}

} // namespace auto_array_empty_compounds
} // namespace array_types
