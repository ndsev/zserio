#include <limits>

#include "expressions/checked_division/CheckedDivision.h"
#include "expressions/checked_division/NEGATED_HALF_UNITS.h"
#include "expressions/checked_division/NEGATED_UNITS.h"
#include "expressions/checked_division/NEGATED_UNITS_LEFT.h"
#include "expressions/checked_division/SelectedByConstant.h"
#include "expressions/checked_division/SelectedBySignedConstant.h"
#include "expressions/checked_division/UNITS_LEFT.h"
#include "expressions/checked_division/UNITS_PER_ITEM.h"
#include "expressions/checked_division/WideOperands.h"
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

TEST(CheckedDivisionConstantTest, constants)
{
    static_assert(UNITS_PER_ITEM == 50, "UNITS_PER_ITEM must be a constant expression!");
    static_assert(UNITS_LEFT == 1, "UNITS_LEFT must be a constant expression!");
}

TEST(CheckedDivisionConstantTest, choiceWithConstantCases)
{
    SelectedByConstant small;
    small.initialize(UNITS_PER_ITEM);
    small.setSmall(0x12);
    ASSERT_EQ(SelectedByConstant::CHOICE_small, small.choiceTag());
    auto smallBitBuffer = zserio::serialize(small, UNITS_PER_ITEM);
    ASSERT_EQ(small, zserio::deserialize<SelectedByConstant>(smallBitBuffer, UNITS_PER_ITEM));

    SelectedByConstant large;
    large.initialize(33);
    large.setLarge(0x1234);
    ASSERT_EQ(SelectedByConstant::CHOICE_large, large.choiceTag());
    auto largeBitBuffer = zserio::serialize(large, static_cast<uint16_t>(33));
    ASSERT_EQ(large, zserio::deserialize<SelectedByConstant>(largeBitBuffer, static_cast<uint16_t>(33)));

    SelectedByConstant other;
    other.initialize(1);
    other.setOther(0x12345678);
    ASSERT_EQ(SelectedByConstant::CHOICE_other, other.choiceTag());
    auto otherBitBuffer = zserio::serialize(other, static_cast<uint16_t>(1));
    ASSERT_EQ(other, zserio::deserialize<SelectedByConstant>(otherBitBuffer, static_cast<uint16_t>(1)));
}

TEST(CheckedDivisionConstantTest, minusOneConstants)
{
    static_assert(NEGATED_UNITS == -100, "NEGATED_UNITS must be a constant expression!");
    static_assert(NEGATED_UNITS_LEFT == 0, "NEGATED_UNITS_LEFT must be a constant expression!");
    static_assert(NEGATED_HALF_UNITS == -50, "NEGATED_HALF_UNITS must be a constant expression!");
}

TEST(CheckedDivisionConstantTest, choiceWithMinusOneCases)
{
    SelectedBySignedConstant negated;
    negated.initialize(NEGATED_UNITS);
    negated.setNegated(0x12);
    ASSERT_EQ(SelectedBySignedConstant::CHOICE_negated, negated.choiceTag());
    auto negatedBitBuffer = zserio::serialize(negated, NEGATED_UNITS);
    ASSERT_EQ(negated, zserio::deserialize<SelectedBySignedConstant>(negatedBitBuffer, NEGATED_UNITS));

    SelectedBySignedConstant negatedNext;
    negatedNext.initialize(-101);
    negatedNext.setNegatedNext(0x1234);
    ASSERT_EQ(SelectedBySignedConstant::CHOICE_negatedNext, negatedNext.choiceTag());
    auto negatedNextBitBuffer = zserio::serialize(negatedNext, static_cast<int32_t>(-101));
    ASSERT_EQ(negatedNext,
            zserio::deserialize<SelectedBySignedConstant>(negatedNextBitBuffer, static_cast<int32_t>(-101)));

    SelectedBySignedConstant negatedHalf;
    negatedHalf.initialize(NEGATED_HALF_UNITS);
    negatedHalf.setNegatedHalf(0x12345678);
    ASSERT_EQ(SelectedBySignedConstant::CHOICE_negatedHalf, negatedHalf.choiceTag());
    auto negatedHalfBitBuffer = zserio::serialize(negatedHalf, NEGATED_HALF_UNITS);
    ASSERT_EQ(negatedHalf,
            zserio::deserialize<SelectedBySignedConstant>(negatedHalfBitBuffer, NEGATED_HALF_UNITS));

    SelectedBySignedConstant other;
    other.initialize(100);
    other.setOther(UINT64_C(0x123456789));
    ASSERT_EQ(SelectedBySignedConstant::CHOICE_other, other.choiceTag());
    auto otherBitBuffer = zserio::serialize(other, static_cast<int32_t>(100));
    ASSERT_EQ(other, zserio::deserialize<SelectedBySignedConstant>(otherBitBuffer, static_cast<int32_t>(100)));
}

TEST(CheckedDivisionWideTest, wideOperands)
{
    WideOperands wideOperands;
    wideOperands.setDividendVarint(INT64_C(-4611686018427394048)); // -(2^62 + 3 * 2^11)
    wideOperands.setDivisorVarint(2048);
    wideOperands.setDividendVaruint(UINT64_C(18446744073709549568)); // 2^64 - 2^11
    wideOperands.setDivisorVaruint(2048);
    wideOperands.setDividendInt32Bits(std::numeric_limits<int32_t>::min());
    wideOperands.setDivisorInt32Bits(2);
    wideOperands.setDividendUInt32Bits(std::numeric_limits<uint32_t>::max());
    wideOperands.setDivisorUInt32Bits(65536);
    wideOperands.setDividendInt64Bits(std::numeric_limits<int64_t>::min());
    wideOperands.setDivisorInt64Bits(2);
    wideOperands.setDividendUInt64Bits(UINT64_C(18446744073709547520)); // 2^64 - 2^12
    wideOperands.setDivisorUInt64Bits(UINT64_C(4294967296)); // 2^32

    ASSERT_EQ(INT64_C(-2251799813685251), wideOperands.funcDivideVarint());
    ASSERT_EQ(0, wideOperands.funcModuloVarint());
    ASSERT_EQ(UINT64_C(9007199254740991), wideOperands.funcDivideVaruint());
    ASSERT_EQ(0, wideOperands.funcModuloVaruint());
    ASSERT_EQ(-1073741824, wideOperands.funcDivideInt32Bits());
    ASSERT_EQ(0, wideOperands.funcModuloInt32Bits());
    ASSERT_EQ(65535, wideOperands.funcDivideUInt32Bits());
    ASSERT_EQ(65535, wideOperands.funcModuloUInt32Bits());
    ASSERT_EQ(INT64_C(-4611686018427387904), wideOperands.funcDivideInt64Bits());
    ASSERT_EQ(0, wideOperands.funcModuloInt64Bits());
    ASSERT_EQ(UINT64_C(4294967295), wideOperands.funcDivideUInt64Bits());
    ASSERT_EQ(UINT64_C(4294963200), wideOperands.funcModuloUInt64Bits());

    auto bitBuffer = zserio::serialize(wideOperands);
    ASSERT_EQ(wideOperands, zserio::deserialize<WideOperands>(bitBuffer));
}

} // namespace checked_division
} // namespace expressions
