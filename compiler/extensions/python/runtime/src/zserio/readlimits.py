"""
The module implements limits which bound the memory a single reader can create while reading data.
"""

from zserio.exception import PythonRuntimeException

ARRAY_ELEMENT_SIZE = 24
"""
Size of one array element in memory in bytes, as charged against the memory limit of a reader: a reference
in the list and a minimal object.
"""


class ReadLimits:
    """
    Limits which bound the memory a single reader can create while reading data.

    Each array read charges its number of elements multiplied by the size of one element in memory
    (:obj:`ARRAY_ELEMENT_SIZE`) against the memory limit, once, before its first element is created. A read
    which would exceed the limit raises PythonRuntimeException. The charged amount is an estimate: the memory
    really used can be higher.

    The amount charged only grows within one reader. Reading the same data again after the bit position was
    set back charges it again.

    By default, the memory limit is the larger of 64 MiB and 1024 times the size of the read buffer.
    """

    UNLIMITED = (1 << 64) - 1
    """Memory limit value which switches the limit off."""

    DEFAULT_MEMORY_LIMIT_MIN = 64 * 1024 * 1024
    """Default minimum memory limit in bytes."""

    DEFAULT_MEMORY_LIMIT_FACTOR = 1024
    """Default memory limit factor for the read buffer size."""

    def __init__(self) -> None:
        """
        Constructor which sets the default limits.
        """

        self._memory_limit_min = ReadLimits.DEFAULT_MEMORY_LIMIT_MIN
        self._memory_limit_factor = ReadLimits.DEFAULT_MEMORY_LIMIT_FACTOR

    def set_memory_limit(self, memory_limit: int) -> None:
        """
        Sets a fixed memory limit which does not depend on the size of the read buffer.

        :param memory_limit: Memory limit in bytes. UNLIMITED or 0 switch the limit off.
        :raises PythonRuntimeException: If the memory limit is negative or bigger than UNLIMITED.
        """

        if memory_limit < 0 or memory_limit > ReadLimits.UNLIMITED:
            raise PythonRuntimeException(f"ReadLimits: Memory limit '{memory_limit}' is out of range!")

        self._memory_limit_min = memory_limit
        self._memory_limit_factor = 0

    def get_memory_limit(self, buffer_byte_size: int) -> int:
        """
        Gets the memory limit which applies to a reader of a buffer of the given size.

        :param buffer_byte_size: Size of the read buffer in bytes.
        :returns: Memory limit in bytes, UNLIMITED when the limit is switched off.
        """

        return calc_memory_limit(self._memory_limit_min, self._memory_limit_factor, buffer_byte_size)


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
        return ReadLimits.UNLIMITED

    relative_limit = min(buffer_byte_size * memory_limit_factor, ReadLimits.UNLIMITED)

    return max(relative_limit, memory_limit_min)
