"""
The module implements limits which bound the memory a single reader can create while reading data.

The default limits are module constants, read once from the environment when this module is imported:
the larger of :obj:`DEFAULT_MEMORY_LIMIT_MIN` and :obj:`DEFAULT_MEMORY_LIMIT_FACTOR` times the size of the read
buffer. They are set by the environment variables ``ZSERIO_READ_MEMORY_LIMIT_MIN`` (minimum memory limit in
bytes) and ``ZSERIO_READ_MEMORY_LIMIT_FACTOR`` (multiple of the read buffer size). A value of 0 makes its part
zero, so both values 0 give a limit of 0 bytes. A value of -1 in either variable switches the memory limit off.
A value which is not one of them is ignored.
"""

import os
import typing

from zserio.exception import PythonRuntimeException

ARRAY_ELEMENT_SIZE: typing.Final[int] = 24
"""
Size of one array element in memory in bytes, as charged against the memory limit of a reader: a reference
in the list and a minimal object. For an element which is an object, it is a floor of what the element really
uses, not a bound; booleans and small integers, which Python shares between all their uses, take less.
"""

_UNLIMITED: typing.Final[int] = (1 << 64) - 1

MEMORY_LIMIT_MIN_ENV: typing.Final[str] = "ZSERIO_READ_MEMORY_LIMIT_MIN"
"""Environment variable which sets the default minimum memory limit in bytes."""

MEMORY_LIMIT_FACTOR_ENV: typing.Final[str] = "ZSERIO_READ_MEMORY_LIMIT_FACTOR"
"""Environment variable which sets the default memory limit factor for the read buffer size."""

BUILTIN_MEMORY_LIMIT_MIN: typing.Final[int] = 64 * 1024 * 1024
"""Built-in default minimum memory limit in bytes, used when the environment variable is not set."""

BUILTIN_MEMORY_LIMIT_FACTOR: typing.Final[int] = 1024
"""Built-in default memory limit factor, used when the environment variable is not set."""


def read_default(env_name: str, builtin_value: int) -> int:
    """
    Reads the default value of a part of the memory limit from an environment variable: the value of the part,
    0 included, or -1 for no limit.

    :param env_name: Name of the environment variable.
    :param builtin_value: Value to use when the variable is not set or has another value.
    :returns: Default value, UNLIMITED for -1.
    """

    value = os.environ.get(env_name)
    if value is None:
        return builtin_value

    try:
        parsed_value = int(value.strip())
    except ValueError:
        return builtin_value

    if parsed_value == -1:
        return _UNLIMITED

    if parsed_value < 0 or parsed_value > _UNLIMITED:
        return builtin_value

    return parsed_value


DEFAULT_MEMORY_LIMIT_MIN: typing.Final[int] = read_default(MEMORY_LIMIT_MIN_ENV, BUILTIN_MEMORY_LIMIT_MIN)
"""Default minimum memory limit in bytes, UNLIMITED for -1 (see :obj:`MEMORY_LIMIT_MIN_ENV`)."""

DEFAULT_MEMORY_LIMIT_FACTOR: typing.Final[int] = read_default(
    MEMORY_LIMIT_FACTOR_ENV, BUILTIN_MEMORY_LIMIT_FACTOR
)
"""
Default memory limit factor for the read buffer size, UNLIMITED for -1 (see :obj:`MEMORY_LIMIT_FACTOR_ENV`).
"""


def calc_memory_limit(memory_limit_min: int, memory_limit_factor: int, buffer_byte_size: int) -> int:
    """
    Calculates the memory limit as the larger of the minimum limit and of the factor multiplied by the size of
    the read buffer. The result saturates at UNLIMITED.

    :param memory_limit_min: Minimum memory limit in bytes, UNLIMITED for no limit.
    :param memory_limit_factor: Factor to multiply the buffer size with, UNLIMITED for no limit.
    :param buffer_byte_size: Size of the read buffer in bytes.
    :returns: Memory limit in bytes, UNLIMITED when either part is UNLIMITED.
    """

    # checked separately, as a factor without limit must not depend on the buffer size, which can be 0
    if memory_limit_factor == _UNLIMITED:
        return _UNLIMITED

    relative_limit = min(buffer_byte_size * memory_limit_factor, _UNLIMITED)

    return max(relative_limit, memory_limit_min)


class ReadLimits:
    """
    Limits which bound the memory a single reader can create while reading data.

    Every array read charges its number of elements multiplied by the size of one element in memory
    (:obj:`ARRAY_ELEMENT_SIZE`) against the memory limit, once, before its first element is created. A read
    which would exceed the limit raises PythonRuntimeException.

    The limit bounds how far reading can grow; it is not a budget of the memory really used. For elements which
    are objects, the 24 bytes per element are a floor, not a bound: a real Python object, its attributes and the
    objects it holds take more, by a factor which depends on the schema. Booleans and small integers, which
    Python shares between all their uses, take less.

    The amount charged only grows within one reader. Reading the same data again after the bit position was
    set back charges it again.

    A reader which only imitates :class:`zserio.bitreader.BitStreamReader` and has no ``charge_array_memory``
    method still reads, but the arrays it reads are not charged, so it is not protected by any memory limit.

    By default, the memory limit is the larger of :obj:`DEFAULT_MEMORY_LIMIT_MIN` and
    :obj:`DEFAULT_MEMORY_LIMIT_FACTOR` times the size of the read buffer, see the module documentation.
    """

    UNLIMITED: typing.Final[int] = _UNLIMITED
    """Memory limit value which switches the limit off."""

    def __init__(self) -> None:
        """
        Constructor which sets the default limits.
        """

        self._memory_limit_min = DEFAULT_MEMORY_LIMIT_MIN
        self._memory_limit_factor = DEFAULT_MEMORY_LIMIT_FACTOR
        self._is_fixed = False

    def set_memory_limit(self, memory_limit: int) -> None:
        """
        Sets a fixed memory limit which does not depend on the size of the read buffer.

        :param memory_limit: Memory limit in bytes. Only UNLIMITED switches the limit off, 0 is a limit of
                             0 bytes which allows only empty arrays.
        :raises PythonRuntimeException: If the memory limit is negative or bigger than UNLIMITED.
        """

        if memory_limit < 0 or memory_limit > _UNLIMITED:
            raise PythonRuntimeException(f"ReadLimits: Memory limit '{memory_limit}' is out of range!")

        self._memory_limit_min = memory_limit
        self._memory_limit_factor = 0
        self._is_fixed = True

    def get_memory_limit(self, buffer_byte_size: int) -> int:
        """
        Gets the memory limit which applies to a reader of a buffer of the given size.

        :param buffer_byte_size: Size of the read buffer in bytes.
        :returns: Memory limit in bytes, UNLIMITED when the limit is switched off.
        """

        if self._is_fixed:
            return self._memory_limit_min

        return calc_memory_limit(self._memory_limit_min, self._memory_limit_factor, buffer_byte_size)
