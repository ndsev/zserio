#include <limits>

#include "gtest/gtest.h"
#include "zserio/BitPositionUtil.h"
#include "zserio/CppRuntimeException.h"

namespace zserio
{

TEST(BitPositionUtilTest, alignTo)
{
    const size_t bitPosition = 5;
    EXPECT_EQ(5, alignTo(0, bitPosition));
    EXPECT_EQ(5, alignTo(1, bitPosition));
    EXPECT_EQ(6, alignTo(2, bitPosition));
    EXPECT_EQ(6, alignTo(3, bitPosition));
    EXPECT_EQ(8, alignTo(4, bitPosition));
    EXPECT_EQ(5, alignTo(5, bitPosition));
    EXPECT_EQ(6, alignTo(6, bitPosition));
    EXPECT_EQ(7, alignTo(7, bitPosition));
    EXPECT_EQ(8, alignTo(8, bitPosition));
}

TEST(BitPositionUtilTest, bitSizeToByteSize)
{
    EXPECT_EQ(0, bitSizeToByteSize(0));
    EXPECT_EQ(1, bitSizeToByteSize(1));
    EXPECT_EQ(1, bitSizeToByteSize(7));
    EXPECT_EQ(1, bitSizeToByteSize(8));
    EXPECT_EQ(2, bitSizeToByteSize(9));
    EXPECT_EQ(2, bitSizeToByteSize(16));
    EXPECT_EQ(3, bitSizeToByteSize(17));

    // the conversion is exact up to the largest bit size
    const size_t maxBitSize = std::numeric_limits<size_t>::max();
    EXPECT_EQ(maxBitSize / 8, bitSizeToByteSize(maxBitSize - 7));
    EXPECT_EQ(maxBitSize / 8 + 1, bitSizeToByteSize(maxBitSize - 6));
    EXPECT_EQ(maxBitSize / 8 + 1, bitSizeToByteSize(maxBitSize));

    static_assert(bitSizeToByteSize(12) == 2, "bitSizeToByteSize is a constant expression");
}

} // namespace zserio
