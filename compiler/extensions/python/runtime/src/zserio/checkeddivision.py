"""
The module implements checked division and modulo used by the generated code.

Generated expressions which divide by, or take the modulo by, a value which is not an integer constant call
these functions instead of the plain operators. A divisor of zero raises PythonRuntimeException instead of
ZeroDivisionError. All other results are the same as the results of the plain operators.
"""

import typing

from zserio.exception import PythonRuntimeException


def checked_divide(
    dividend: typing.Union[int, float], divisor: typing.Union[int, float]
) -> typing.Union[int, float]:
    """
    Divides two values.

    :param dividend: Dividend.
    :param divisor: Divisor.
    :returns: The same result as dividend / divisor.
    :raises PythonRuntimeException: When the divisor is zero.
    """

    if divisor == 0:
        raise PythonRuntimeException("Division by zero in an expression!")

    return dividend / divisor


def checked_modulo(
    dividend: typing.Union[int, float], divisor: typing.Union[int, float]
) -> typing.Union[int, float]:
    """
    Calculates the modulo of two values.

    :param dividend: Dividend.
    :param divisor: Divisor.
    :returns: The same result as dividend % divisor.
    :raises PythonRuntimeException: When the divisor is zero.
    """

    if divisor == 0:
        raise PythonRuntimeException("Modulo by zero in an expression!")

    return dividend % divisor
