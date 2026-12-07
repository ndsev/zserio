#include <limits>
#include <type_traits>

#include "gtest/gtest.h"
#include "zserio/CheckedDivision.h"
#include "zserio/CppRuntimeException.h"

namespace zserio
{

namespace detail
{

namespace
{

template <typename T, typename U>
void checkSameAsOperators(T dividend, U divisor)
{
    static_assert(std::is_same<decltype(checkedDivide(dividend, divisor)), decltype(dividend / divisor)>::value,
            "checkedDivide must have the type of the plain operator!");
    static_assert(std::is_same<decltype(checkedModulo(dividend, divisor)), decltype(dividend % divisor)>::value,
            "checkedModulo must have the type of the plain operator!");

    // the plain operator converts both operands to the type of its result, here explicitly
    using ResultType = decltype(dividend / divisor);
    const ResultType convertedDividend = static_cast<ResultType>(dividend);
    const ResultType convertedDivisor = static_cast<ResultType>(divisor);
    ASSERT_EQ(convertedDividend / convertedDivisor, checkedDivide(dividend, divisor));
    ASSERT_EQ(convertedDividend % convertedDivisor, checkedModulo(dividend, divisor));
}

} // namespace

TEST(CheckedDivisionTest, unsignedOperands)
{
    checkSameAsOperators(static_cast<uint8_t>(10), static_cast<uint8_t>(3));
    checkSameAsOperators(static_cast<uint16_t>(65535), static_cast<uint16_t>(256));
    checkSameAsOperators(static_cast<uint32_t>(10), static_cast<uint32_t>(3));
    checkSameAsOperators(std::numeric_limits<uint32_t>::max(), static_cast<uint32_t>(2));
    checkSameAsOperators(std::numeric_limits<uint64_t>::max(), static_cast<uint64_t>(7));
    checkSameAsOperators(static_cast<uint64_t>(0), std::numeric_limits<uint64_t>::max());
    checkSameAsOperators(static_cast<uint32_t>(0), std::numeric_limits<uint32_t>::max());
}

TEST(CheckedDivisionTest, signedOperands)
{
    checkSameAsOperators(static_cast<int8_t>(-7), static_cast<int8_t>(2));
    checkSameAsOperators(static_cast<int8_t>(-128), static_cast<int8_t>(-1));
    checkSameAsOperators(static_cast<int16_t>(-32768), static_cast<int16_t>(-1));
    checkSameAsOperators(static_cast<int32_t>(7), static_cast<int32_t>(-2));
    checkSameAsOperators(static_cast<int32_t>(-7), static_cast<int32_t>(2));
    checkSameAsOperators(static_cast<int32_t>(-7), static_cast<int32_t>(-2));
    checkSameAsOperators(std::numeric_limits<int32_t>::min(), static_cast<int32_t>(1));
    checkSameAsOperators(std::numeric_limits<int32_t>::min(), static_cast<int32_t>(-2));
    checkSameAsOperators(std::numeric_limits<int32_t>::max(), static_cast<int32_t>(-1));
    checkSameAsOperators(static_cast<int64_t>(-9), static_cast<int64_t>(4));
    checkSameAsOperators(std::numeric_limits<int64_t>::min(), static_cast<int64_t>(2));
    checkSameAsOperators(std::numeric_limits<int64_t>::max(), static_cast<int64_t>(-1));
}

TEST(CheckedDivisionTest, mixedOperands)
{
    checkSameAsOperators(static_cast<uint8_t>(200), static_cast<int8_t>(-3));
    checkSameAsOperators(static_cast<int32_t>(-10), static_cast<uint8_t>(3));
    checkSameAsOperators(static_cast<uint32_t>(10), static_cast<int32_t>(-1));
    checkSameAsOperators(static_cast<int32_t>(-10), static_cast<uint32_t>(3));
    checkSameAsOperators(static_cast<int64_t>(-10), static_cast<uint32_t>(3));
    checkSameAsOperators(static_cast<uint64_t>(10), static_cast<int64_t>(-1));
    checkSameAsOperators(static_cast<int32_t>(100), static_cast<int64_t>(-7));
}

TEST(CheckedDivisionTest, divisorZero)
{
    ASSERT_THROW(checkedDivide(static_cast<uint32_t>(1), static_cast<uint32_t>(0)), CppRuntimeException);
    ASSERT_THROW(checkedDivide(static_cast<int64_t>(1), static_cast<int8_t>(0)), CppRuntimeException);
    ASSERT_THROW(checkedModulo(static_cast<uint8_t>(1), static_cast<uint8_t>(0)), CppRuntimeException);
    ASSERT_THROW(checkedModulo(static_cast<int32_t>(1), static_cast<uint64_t>(0)), CppRuntimeException);

    try
    {
        checkedDivide(1, 0);
        FAIL() << "Expected CppRuntimeException";
    }
    catch (const CppRuntimeException& exception)
    {
        ASSERT_STREQ("Division by zero in an expression!", exception.what());
    }

    try
    {
        checkedModulo(1, 0);
        FAIL() << "Expected CppRuntimeException";
    }
    catch (const CppRuntimeException& exception)
    {
        ASSERT_STREQ("Modulo by zero in an expression!", exception.what());
    }
}

TEST(CheckedDivisionTest, signedOverflow)
{
    ASSERT_THROW(
            checkedDivide(std::numeric_limits<int32_t>::min(), static_cast<int32_t>(-1)), CppRuntimeException);
    ASSERT_THROW(
            checkedDivide(std::numeric_limits<int64_t>::min(), static_cast<int64_t>(-1)), CppRuntimeException);
    ASSERT_THROW(
            checkedDivide(std::numeric_limits<int64_t>::min(), static_cast<int32_t>(-1)), CppRuntimeException);
    ASSERT_THROW(
            checkedModulo(std::numeric_limits<int32_t>::min(), static_cast<int32_t>(-1)), CppRuntimeException);
    ASSERT_THROW(
            checkedModulo(std::numeric_limits<int64_t>::min(), static_cast<int64_t>(-1)), CppRuntimeException);

    try
    {
        checkedDivide(std::numeric_limits<int32_t>::min(), -1);
        FAIL() << "Expected CppRuntimeException";
    }
    catch (const CppRuntimeException& exception)
    {
        ASSERT_STREQ("Overflow of a signed division in an expression!", exception.what());
    }

    try
    {
        checkedModulo(std::numeric_limits<int64_t>::min(), static_cast<int64_t>(-1));
        FAIL() << "Expected CppRuntimeException";
    }
    catch (const CppRuntimeException& exception)
    {
        ASSERT_STREQ("Overflow of a signed modulo in an expression!", exception.what());
    }
}

} // namespace detail

} // namespace zserio
