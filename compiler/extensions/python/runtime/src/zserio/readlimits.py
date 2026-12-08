"""
The module implements limits which bound the memory a single reader can create and the nesting depth it can
read.

The default limits are module constants, read once from the environment when this module is imported:
the larger of :obj:`DEFAULT_MEMORY_LIMIT_MIN` and :obj:`DEFAULT_MEMORY_LIMIT_FACTOR` times the size of the read
buffer. They are set by the environment variables ``ZSERIO_READ_MEMORY_LIMIT_MIN`` (minimum memory limit in
bytes) and ``ZSERIO_READ_MEMORY_LIMIT_FACTOR`` (multiple of the read buffer size). A value of 0 removes its part
of the limit, when both values are 0, the memory limit is switched off. A memory value which is not
a non-negative integer is ignored.

The default maximum nesting depth of recursive types is :obj:`DEFAULT_MAX_DEPTH`, set by the environment
variable ``ZSERIO_READ_MAX_DEPTH``: the maximum number of levels, 0 included, or -1, which switches the depth
limit off. Any other value is ignored and the built-in default of 256 levels applies.
"""

import os
import types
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

MAX_DEPTH_ENV: typing.Final[str] = "ZSERIO_READ_MAX_DEPTH"
"""Environment variable which sets the default maximum nesting depth of recursive types."""

BUILTIN_MAX_DEPTH: typing.Final[int] = 256
"""Built-in default maximum nesting depth of recursive types, used when the environment variable is not set."""


def read_default(env_name: str, builtin_value: int) -> int:
    """
    Reads a default value from an environment variable.

    :param env_name: Name of the environment variable.
    :param builtin_value: Value to use when the variable is not set or is not a non-negative integer
                          within UNLIMITED.
    :returns: Default value.
    """

    value = os.environ.get(env_name)
    if value is None:
        return builtin_value

    try:
        parsed_value = int(value.strip())
    except ValueError:
        return builtin_value

    if parsed_value < 0 or parsed_value > _UNLIMITED:
        return builtin_value

    return parsed_value


DEFAULT_MEMORY_LIMIT_MIN: typing.Final[int] = read_default(MEMORY_LIMIT_MIN_ENV, BUILTIN_MEMORY_LIMIT_MIN)
"""Default minimum memory limit in bytes (see :obj:`MEMORY_LIMIT_MIN_ENV`)."""

DEFAULT_MEMORY_LIMIT_FACTOR: typing.Final[int] = read_default(
    MEMORY_LIMIT_FACTOR_ENV, BUILTIN_MEMORY_LIMIT_FACTOR
)
"""Default memory limit factor for the read buffer size (see :obj:`MEMORY_LIMIT_FACTOR_ENV`)."""


def read_max_depth_default(env_name: str, builtin_value: int) -> int:
    """
    Reads the default maximum depth from an environment variable: the maximum number of levels, 0 included, or
    -1 for no limit.

    :param env_name: Name of the environment variable.
    :param builtin_value: Value to use when the variable is not set or has another value.
    :returns: Default maximum depth, UNLIMITED for -1.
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


DEFAULT_MAX_DEPTH: typing.Final[int] = read_max_depth_default(MAX_DEPTH_ENV, BUILTIN_MAX_DEPTH)
"""Default maximum nesting depth of recursive types, UNLIMITED for -1 (see :obj:`MAX_DEPTH_ENV`)."""


def calc_memory_limit(memory_limit_min: int, memory_limit_factor: int, buffer_byte_size: int) -> int:
    """
    Calculates the memory limit as the larger of the minimum limit and of the factor multiplied by the size of
    the read buffer. The result saturates at UNLIMITED.

    :param memory_limit_min: Minimum memory limit in bytes, 0 removes this part of the limit.
    :param memory_limit_factor: Factor to multiply the buffer size with, 0 removes this part of the limit.
    :param buffer_byte_size: Size of the read buffer in bytes.
    :returns: Memory limit in bytes, UNLIMITED when both parts are 0.
    """

    if memory_limit_min == 0 and memory_limit_factor == 0:
        return _UNLIMITED

    relative_limit = min(buffer_byte_size * memory_limit_factor, _UNLIMITED)

    return max(relative_limit, memory_limit_min)


class ReadLimits:
    """
    Limits which bound the memory a single reader can create and the nesting depth it can read.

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

    Each read of a recursive field, a field whose type is the type that contains it, enters one nesting level
    and leaves it when that read ends. Such a field is an optional field, which counts when it is present, or an
    array, which counts also when it is empty. A read which would exceed the maximum depth raises
    PythonRuntimeException. By default, the maximum depth is :obj:`DEFAULT_MAX_DEPTH`, see the module
    documentation. The JSON reader applies the same limit when it creates the value of a recursive field.

    Python itself limits the depth of nested calls (see :func:`sys.getrecursionlimit`). A read of a recursive
    type uses up to 6 nested calls per level, so with the default recursion limit of 1000 a read can stop before
    the maximum depth is reached. Such a read raises PythonRuntimeException as well.
    """

    UNLIMITED: typing.Final[int] = _UNLIMITED
    """Limit value which switches the limit off."""

    def __init__(self) -> None:
        """
        Constructor which sets the default limits.
        """

        self._memory_limit_min = DEFAULT_MEMORY_LIMIT_MIN
        self._memory_limit_factor = DEFAULT_MEMORY_LIMIT_FACTOR
        self._is_fixed = False
        self._max_depth = DEFAULT_MAX_DEPTH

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

    def set_max_depth(self, max_depth: int) -> None:
        """
        Sets the maximum nesting depth of recursive types.

        :param max_depth: Maximum number of nesting levels. Only UNLIMITED switches the limit off, 0 is a limit
                          of 0 levels which allows no recursive field to be read.
        :raises PythonRuntimeException: If the maximum depth is negative or bigger than UNLIMITED.
        """

        if max_depth < 0 or max_depth > ReadLimits.UNLIMITED:
            raise PythonRuntimeException(f"ReadLimits: Maximum depth '{max_depth}' is out of range!")

        self._max_depth = max_depth

    def get_max_depth(self) -> int:
        """
        Gets the maximum nesting depth of recursive types.

        :returns: Maximum number of nesting levels, UNLIMITED when the limit is switched off.
        """

        return self._max_depth


class ReadDepthGuard:
    """
    Context manager which enters one nesting level of a recursive type for its lifetime.

    Generated code uses it around the read of a recursive field. The level is left when the context ends, also
    by an exception. When the outermost level ends by RecursionError, because the recursion limit of Python was
    reached, PythonRuntimeException is raised instead.

    A reader which only imitates :class:`zserio.bitreader.BitStreamReader` and lacks one of
    ``enter_recursive_read``, ``leave_recursive_read`` and ``depth`` still reads, but its levels are not
    counted, so it is not protected by any depth limit, and a RecursionError from it stays as it is.
    """

    def __init__(self, reader: typing.Any) -> None:
        """
        Constructor.

        :param reader: Bit stream reader which counts the nesting depth.
        """

        self._reader = reader
        self._counts_levels = (
            hasattr(reader, "enter_recursive_read")
            and hasattr(reader, "leave_recursive_read")
            and hasattr(reader, "depth")
        )

    def __enter__(self) -> None:
        if self._counts_levels:
            self._reader.enter_recursive_read()

    def __exit__(
        self,
        exc_type: typing.Optional[typing.Type[BaseException]],
        exc_value: typing.Optional[BaseException],
        traceback: typing.Optional[types.TracebackType],
    ) -> None:
        if not self._counts_levels:
            return

        self._reader.leave_recursive_read()
        if isinstance(exc_value, RecursionError) and self._reader.depth == 0:
            raise PythonRuntimeException(
                "BitStreamReader: Python recursion limit reached while reading a recursive type!"
            ) from exc_value
