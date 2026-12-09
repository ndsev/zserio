#include "zserio/CheckedDivision.h"
#include "zserio/CppRuntimeException.h"

namespace zserio
{

namespace detail
{

void throwDivisionByZero()
{
    throw CppRuntimeException("Division by zero in an expression!");
}

void throwModuloByZero()
{
    throw CppRuntimeException("Modulo by zero in an expression!");
}

void throwDivisionOverflow()
{
    throw CppRuntimeException("Overflow of a signed division in an expression!");
}

void throwModuloOverflow()
{
    throw CppRuntimeException("Overflow of a signed modulo in an expression!");
}

} // namespace detail

} // namespace zserio
