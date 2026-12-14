import concurrent.futures
import sys
import typing


def call_at_recursion_limit(
    limit: int, func: typing.Callable[[], typing.Any]
) -> typing.Optional[BaseException]:
    """
    Calls the function in another thread with the given recursion limit of Python.

    Python removes a trace function in which the recursion limit is reached, like the pure Python tracer of
    coverage. In another thread only the tracer of that thread is lost, and the rest of the tests is measured.

    :param limit: Recursion limit of Python for the call.
    :param func: Function to call.
    :returns: Exception raised by the function, None when it returned.
    """

    old_limit = sys.getrecursionlimit()
    sys.setrecursionlimit(limit)
    try:
        with concurrent.futures.ThreadPoolExecutor(max_workers=1) as executor:
            return executor.submit(func).exception()
    finally:
        sys.setrecursionlimit(old_limit)
