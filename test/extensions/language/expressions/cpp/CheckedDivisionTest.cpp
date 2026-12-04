#include <limits>

#include "expressions/checked_division/CheckedDivision.h"
#include "gtest/gtest.h"
#include "zserio/RebindAlloc.h"
#include "zserio/SerializeUtil.h"

namespace expressions
{
namespace checked_division
{

using allocator_type = CheckedDivision::allocator_type;
template <typename T>
using vector_type = zserio::vector<T, zserio::RebindAlloc<allocator_type, T>>;

class CheckedDivisionTest : public ::testing::Test
{
protected:
    static CheckedDivision createCheckedDivision()
    {
        CheckedDivision checkedDivision;
        checkedDivision.setDivisor(DIVISOR);
        checkedDivision.setTotal(TOTAL);
        checkedDivision.setItems(vector_type<uint8_t>{{0x01, 0x02}});
        checkedDivision.setRemainder(0x07);
        checkedDivision.setBounded(TOTAL / DIVISOR);
        checkedDivision.setQuotient(Quotient(TOTAL / DIVISOR));
        checkedDivision.setRemainderBits(5);
        checkedDivision.setDividend32(7);
        checkedDivision.setDivisor32(2);
        checkedDivision.setDividend64(9000000000);
        checkedDivision.setDivisor64(7);
        checkedDivision.setDividendU64(DIVIDEND_U64);

        return checkedDivision;
    }

    static constexpr uint8_t DIVISOR = 4;
    static constexpr uint16_t TOTAL = 10;
    static constexpr uint64_t DIVIDEND_U64 = UINT64_C(9223372036854779907); // 2^63 + 4099
};

TEST_F(CheckedDivisionTest, writeRead)
{
    CheckedDivision checkedDivision = createCheckedDivision();

    auto bitBuffer = zserio::serialize(checkedDivision);
    auto readCheckedDivision = zserio::deserialize<CheckedDivision>(bitBuffer);
    ASSERT_EQ(checkedDivision, readCheckedDivision);
    ASSERT_EQ(2, readCheckedDivision.getItems().size());
    ASSERT_TRUE(readCheckedDivision.isRemainderUsed());
    ASSERT_EQ(2, readCheckedDivision.getQuotient().getExpected());
    ASSERT_EQ(5, readCheckedDivision.getRemainderBits());
}

TEST_F(CheckedDivisionTest, remainderNotUsed)
{
    CheckedDivision checkedDivision = createCheckedDivision();
    checkedDivision.setTotal(8);
    checkedDivision.resetRemainder();
    checkedDivision.setBounded(1);
    checkedDivision.setQuotient(Quotient(2));
    checkedDivision.setRemainderBits(1);

    auto bitBuffer = zserio::serialize(checkedDivision);
    auto readCheckedDivision = zserio::deserialize<CheckedDivision>(bitBuffer);
    ASSERT_EQ(checkedDivision, readCheckedDivision);
    ASSERT_FALSE(readCheckedDivision.isRemainderUsed());
}

TEST_F(CheckedDivisionTest, functions)
{
    CheckedDivision checkedDivision = createCheckedDivision();
    ASSERT_EQ(3, checkedDivision.funcDivide32());
    ASSERT_EQ(1, checkedDivision.funcModulo32());
    ASSERT_EQ(1285714285, checkedDivision.funcDivide64());
    ASSERT_EQ(5, checkedDivision.funcModulo64());
    ASSERT_EQ(UINT64_C(2305843009213694976), checkedDivision.funcDivideU64()); // 2^61 + 1024
    ASSERT_EQ(3, checkedDivision.funcModuloU64());
    ASSERT_DOUBLE_EQ(2.5, checkedDivision.funcDivideFloat());
}

TEST_F(CheckedDivisionTest, signedDivision)
{
    CheckedDivision checkedDivision = createCheckedDivision();
    checkedDivision.setDividend32(-7);
    checkedDivision.setDivisor32(2);
    checkedDivision.setDividend64(-9000000000);
    checkedDivision.setDivisor64(7);
    ASSERT_EQ(-3, checkedDivision.funcDivide32());
    ASSERT_EQ(-1, checkedDivision.funcModulo32());
    ASSERT_EQ(-1285714285, checkedDivision.funcDivide64());
    ASSERT_EQ(-5, checkedDivision.funcModulo64());

    checkedDivision.setDividend32(std::numeric_limits<int32_t>::min());
    checkedDivision.setDivisor32(2);
    checkedDivision.setDividend64(std::numeric_limits<int64_t>::min());
    checkedDivision.setDivisor64(-2);
    ASSERT_EQ(std::numeric_limits<int32_t>::min() / 2, checkedDivision.funcDivide32());
    ASSERT_EQ(0, checkedDivision.funcModulo32());
    ASSERT_EQ(std::numeric_limits<int64_t>::min() / -2, checkedDivision.funcDivide64());
    ASSERT_EQ(0, checkedDivision.funcModulo64());
}

} // namespace checked_division
} // namespace expressions
