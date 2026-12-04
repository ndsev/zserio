#ifndef ZSERIO_CHECKED_DIVISION_H_INC
#define ZSERIO_CHECKED_DIVISION_H_INC

#include <limits>
#include <type_traits>

/**
 * \file
 * Checked integer division and modulo used by the generated code.
 *
 * Generated expressions which divide by, or take the modulo by, an integer value which is not a constant call
 * these functions instead of the plain operators. A divisor of zero and a signed division or modulo of the
 * most negative value by minus one throw CppRuntimeException instead of the undefined behaviour of the plain
 * operators. All other results are the same as the results of the plain operators.
 */

namespace zserio
{

namespace detail
{

/**
 * Throws CppRuntimeException with the message about a division by zero.
 */
[[noreturn]] void throwDivisionByZero();

/**
 * Throws CppRuntimeException with the message about a modulo by zero.
 */
[[noreturn]] void throwModuloByZero();

/**
 * Throws CppRuntimeException with the message about an overflow of a signed division.
 */
[[noreturn]] void throwDivisionOverflow();

/**
 * Throws CppRuntimeException with the message about an overflow of a signed modulo.
 */
[[noreturn]] void throwModuloOverflow();

/**
 * Checks whether a signed division or modulo would overflow.
 *
 * \param dividend Dividend converted to the type of the result.
 * \param divisor Divisor converted to the type of the result.
 *
 * \return True when the dividend is the most negative value and the divisor is minus one.
 */
template <typename T, typename std::enable_if<std::is_signed<T>::value, int>::type = 0>
constexpr bool isSignedOverflow(T dividend, T divisor)
{
    return divisor == -1 && dividend == std::numeric_limits<T>::min();
}

/**
 * Overload for unsigned types, which cannot overflow in a division or modulo.
 *
 * \return Always false.
 */
template <typename T, typename std::enable_if<!std::is_signed<T>::value, int>::type = 0>
constexpr bool isSignedOverflow(T, T)
{
    return false;
}

/**
 * Divides two integer values.
 *
 * The result has the same type and value as the result of the plain operator <tt>dividend / divisor</tt>.
 *
 * \param dividend Dividend.
 * \param divisor Divisor.
 *
 * \return Result of the division.
 *
 * \throw CppRuntimeException When the divisor is zero or when the most negative value is divided by minus one.
 */
template <typename T, typename U>
inline auto checkedDivide(T dividend, U divisor) -> decltype(dividend / divisor)
{
    using ResultType = decltype(dividend / divisor);
    static_assert(std::is_integral<ResultType>::value, "Only integer division is checked!");

    // the plain operator converts both operands to the type of its result as well
    const ResultType convertedDividend = static_cast<ResultType>(dividend);
    const ResultType convertedDivisor = static_cast<ResultType>(divisor);
    if (convertedDivisor == 0)
    {
        throwDivisionByZero();
    }
    if (isSignedOverflow(convertedDividend, convertedDivisor))
    {
        throwDivisionOverflow();
    }

    return convertedDividend / convertedDivisor;
}

/**
 * Calculates the modulo of two integer values.
 *
 * The result has the same type and value as the result of the plain operator <tt>dividend % divisor</tt>.
 *
 * \param dividend Dividend.
 * \param divisor Divisor.
 *
 * \return Result of the modulo.
 *
 * \throw CppRuntimeException When the divisor is zero or when the modulo of the most negative value by minus
 *                            one is calculated.
 */
template <typename T, typename U>
inline auto checkedModulo(T dividend, U divisor) -> decltype(dividend % divisor)
{
    using ResultType = decltype(dividend % divisor);
    static_assert(std::is_integral<ResultType>::value, "Only integer modulo is checked!");

    // the plain operator converts both operands to the type of its result as well
    const ResultType convertedDividend = static_cast<ResultType>(dividend);
    const ResultType convertedDivisor = static_cast<ResultType>(divisor);
    if (convertedDivisor == 0)
    {
        throwModuloByZero();
    }
    if (isSignedOverflow(convertedDividend, convertedDivisor))
    {
        throwModuloOverflow();
    }

    return convertedDividend % convertedDivisor;
}

} // namespace detail

} // namespace zserio

#endif // ZSERIO_CHECKED_DIVISION_H_INC
