import os
import sys
import unittest

from test_object.api import CreatorRecursive

import zserio
from zserio import readlimits
from zserio.bitreader import BitStreamReader
from zserio.readlimits import (
    ReadLimits,
    ReadDepthGuard,
    calc_memory_limit,
    read_default,
)
from zserio.exception import PythonRuntimeException


def _default_memory_limit(buffer_byte_size):
    # the default memory limit which the environment variables give when they are read
    return calc_memory_limit(
        read_default(readlimits.MEMORY_LIMIT_MIN_ENV, readlimits.BUILTIN_MEMORY_LIMIT_MIN),
        read_default(readlimits.MEMORY_LIMIT_FACTOR_ENV, readlimits.BUILTIN_MEMORY_LIMIT_FACTOR),
        buffer_byte_size,
    )


def _restore_env(env_name, saved_value):
    if saved_value is None:
        os.environ.pop(env_name, None)
    else:
        os.environ[env_name] = saved_value


class ReadLimitsTest(unittest.TestCase):

    def test_default_values(self):
        self.assertEqual(64 * 1024 * 1024, readlimits.BUILTIN_MEMORY_LIMIT_MIN)
        self.assertEqual(1024, readlimits.BUILTIN_MEMORY_LIMIT_FACTOR)
        self.assertEqual(256, readlimits.BUILTIN_MAX_DEPTH)
        self.assertEqual(2**64 - 1, ReadLimits.UNLIMITED)

        # the tests run without the environment variables
        self.assertEqual(readlimits.BUILTIN_MEMORY_LIMIT_MIN, readlimits.DEFAULT_MEMORY_LIMIT_MIN)
        self.assertEqual(readlimits.BUILTIN_MEMORY_LIMIT_FACTOR, readlimits.DEFAULT_MEMORY_LIMIT_FACTOR)
        self.assertEqual(readlimits.BUILTIN_MAX_DEPTH, readlimits.DEFAULT_MAX_DEPTH)

    def test_read_default(self):
        env_name = "ZSERIO_TEST_READ_LIMITS_ENV"
        try:
            os.environ.pop(env_name, None)
            self.assertEqual(5, read_default(env_name, 5))

            os.environ[env_name] = "1000"
            self.assertEqual(1000, read_default(env_name, 5))

            # 0 is a value
            os.environ[env_name] = " 0 "
            self.assertEqual(0, read_default(env_name, 5))

            # -1 switches the limit off
            os.environ[env_name] = "-1"
            self.assertEqual(ReadLimits.UNLIMITED, read_default(env_name, 5))

            # any other value is ignored
            os.environ[env_name] = "-2"
            self.assertEqual(5, read_default(env_name, 5))

            os.environ[env_name] = str(ReadLimits.UNLIMITED + 1)
            self.assertEqual(5, read_default(env_name, 5))

            os.environ[env_name] = "64MiB"
            self.assertEqual(5, read_default(env_name, 5))
        finally:
            os.environ.pop(env_name, None)

    def test_memory_limit_min_env(self):
        # the factor keeps its built-in default, the buffer of 1 KiB gives 1 MiB by the factor
        buffer_byte_size = 1024
        by_factor = readlimits.BUILTIN_MEMORY_LIMIT_FACTOR * buffer_byte_size
        env_name = readlimits.MEMORY_LIMIT_MIN_ENV
        saved_value = os.environ.get(env_name)
        try:
            # not set
            os.environ.pop(env_name, None)
            self.assertEqual(readlimits.BUILTIN_MEMORY_LIMIT_MIN, _default_memory_limit(buffer_byte_size))

            # -1 switches the memory limit off
            os.environ[env_name] = "-1"
            self.assertEqual(ReadLimits.UNLIMITED, _default_memory_limit(buffer_byte_size))

            # 0 makes the minimum zero
            os.environ[env_name] = "0"
            self.assertEqual(by_factor, _default_memory_limit(buffer_byte_size))
            self.assertEqual(0, _default_memory_limit(0))

            # another negative value is ignored
            os.environ[env_name] = "-2"
            self.assertEqual(readlimits.BUILTIN_MEMORY_LIMIT_MIN, _default_memory_limit(buffer_byte_size))

            # a positive value is the minimum
            os.environ[env_name] = "2097152"
            self.assertEqual(2097152, _default_memory_limit(buffer_byte_size))
            os.environ[env_name] = "1000"
            self.assertEqual(by_factor, _default_memory_limit(buffer_byte_size))
        finally:
            _restore_env(env_name, saved_value)

    def test_memory_limit_factor_env(self):
        # the minimum keeps its built-in default, the buffer of 1 MiB gives more by the factor
        buffer_byte_size = 1024 * 1024
        env_name = readlimits.MEMORY_LIMIT_FACTOR_ENV
        saved_value = os.environ.get(env_name)
        try:
            # not set
            os.environ.pop(env_name, None)
            self.assertEqual(
                readlimits.BUILTIN_MEMORY_LIMIT_FACTOR * buffer_byte_size,
                _default_memory_limit(buffer_byte_size),
            )

            # -1 switches the memory limit off, also for an empty buffer
            os.environ[env_name] = "-1"
            self.assertEqual(ReadLimits.UNLIMITED, _default_memory_limit(buffer_byte_size))
            self.assertEqual(ReadLimits.UNLIMITED, _default_memory_limit(0))

            # 0 makes the factor zero
            os.environ[env_name] = "0"
            self.assertEqual(readlimits.BUILTIN_MEMORY_LIMIT_MIN, _default_memory_limit(buffer_byte_size))

            # another negative value is ignored
            os.environ[env_name] = "-2"
            self.assertEqual(
                readlimits.BUILTIN_MEMORY_LIMIT_FACTOR * buffer_byte_size,
                _default_memory_limit(buffer_byte_size),
            )

            # a positive value is the factor
            os.environ[env_name] = "100"
            self.assertEqual(100 * buffer_byte_size, _default_memory_limit(buffer_byte_size))
            os.environ[env_name] = "10"
            self.assertEqual(readlimits.BUILTIN_MEMORY_LIMIT_MIN, _default_memory_limit(buffer_byte_size))
        finally:
            _restore_env(env_name, saved_value)

    def test_memory_limit_envs_both_zero(self):
        saved_min = os.environ.get(readlimits.MEMORY_LIMIT_MIN_ENV)
        saved_factor = os.environ.get(readlimits.MEMORY_LIMIT_FACTOR_ENV)
        try:
            # both 0 give a limit of 0 bytes
            os.environ[readlimits.MEMORY_LIMIT_MIN_ENV] = "0"
            os.environ[readlimits.MEMORY_LIMIT_FACTOR_ENV] = "0"
            self.assertEqual(0, _default_memory_limit(0))
            self.assertEqual(0, _default_memory_limit(1024 * 1024))
        finally:
            _restore_env(readlimits.MEMORY_LIMIT_MIN_ENV, saved_min)
            _restore_env(readlimits.MEMORY_LIMIT_FACTOR_ENV, saved_factor)

    def test_unlimited_is_exported(self):
        self.assertEqual(ReadLimits.UNLIMITED, zserio.ReadLimits.UNLIMITED)

    def test_default_memory_limit(self):
        read_limits = ReadLimits()
        min_limit = readlimits.DEFAULT_MEMORY_LIMIT_MIN
        factor = readlimits.DEFAULT_MEMORY_LIMIT_FACTOR

        self.assertEqual(min_limit, read_limits.get_memory_limit(0))
        self.assertEqual(min_limit, read_limits.get_memory_limit(1))
        self.assertEqual(min_limit, read_limits.get_memory_limit(min_limit // factor))
        self.assertEqual(min_limit + factor, read_limits.get_memory_limit(min_limit // factor + 1))
        self.assertEqual(factor * 1024 * 1024, read_limits.get_memory_limit(1024 * 1024))

    def test_set_memory_limit(self):
        read_limits = ReadLimits()
        read_limits.set_memory_limit(1000)
        self.assertEqual(1000, read_limits.get_memory_limit(0))
        self.assertEqual(1000, read_limits.get_memory_limit(1024 * 1024))

        read_limits.set_memory_limit(ReadLimits.UNLIMITED)
        self.assertEqual(ReadLimits.UNLIMITED, read_limits.get_memory_limit(0))
        self.assertEqual(ReadLimits.UNLIMITED, read_limits.get_memory_limit(1024 * 1024))

        # only UNLIMITED switches a set limit off, 0 is a limit of 0 bytes
        read_limits.set_memory_limit(0)
        self.assertEqual(0, read_limits.get_memory_limit(0))
        self.assertEqual(0, read_limits.get_memory_limit(1024 * 1024))

        with self.assertRaises(PythonRuntimeException):
            read_limits.set_memory_limit(-1)
        with self.assertRaises(PythonRuntimeException):
            read_limits.set_memory_limit(ReadLimits.UNLIMITED + 1)

    def test_calc_memory_limit(self):
        # both parts
        self.assertEqual(100, calc_memory_limit(100, 10, 0))
        self.assertEqual(100, calc_memory_limit(100, 10, 10))
        self.assertEqual(110, calc_memory_limit(100, 10, 11))

        # minimum only
        self.assertEqual(100, calc_memory_limit(100, 0, 0))
        self.assertEqual(100, calc_memory_limit(100, 0, 1024 * 1024))

        # factor only
        self.assertEqual(0, calc_memory_limit(0, 10, 0))
        self.assertEqual(10240, calc_memory_limit(0, 10, 1024))

        # both parts 0 give a limit of 0 bytes
        self.assertEqual(0, calc_memory_limit(0, 0, 0))
        self.assertEqual(0, calc_memory_limit(0, 0, 1024))

        # either part without limit switches the limit off
        self.assertEqual(ReadLimits.UNLIMITED, calc_memory_limit(ReadLimits.UNLIMITED, 0, 0))
        self.assertEqual(ReadLimits.UNLIMITED, calc_memory_limit(ReadLimits.UNLIMITED, 10, 1024))
        self.assertEqual(ReadLimits.UNLIMITED, calc_memory_limit(0, ReadLimits.UNLIMITED, 0))
        self.assertEqual(ReadLimits.UNLIMITED, calc_memory_limit(100, ReadLimits.UNLIMITED, 1024))

        # saturation
        self.assertEqual(ReadLimits.UNLIMITED, calc_memory_limit(0, ReadLimits.UNLIMITED, 2))
        self.assertEqual(ReadLimits.UNLIMITED, calc_memory_limit(0, 1, ReadLimits.UNLIMITED))

    def test_default_max_depth(self):
        read_limits = ReadLimits()
        self.assertEqual(readlimits.DEFAULT_MAX_DEPTH, read_limits.get_max_depth())

    def test_set_max_depth(self):
        read_limits = ReadLimits()
        read_limits.set_max_depth(10)
        self.assertEqual(10, read_limits.get_max_depth())

        read_limits.set_max_depth(ReadLimits.UNLIMITED)
        self.assertEqual(ReadLimits.UNLIMITED, read_limits.get_max_depth())

        # only UNLIMITED switches the limit off, 0 is a limit
        read_limits.set_max_depth(0)
        self.assertEqual(0, read_limits.get_max_depth())

        with self.assertRaises(PythonRuntimeException):
            read_limits.set_max_depth(-1)
        with self.assertRaises(PythonRuntimeException):
            read_limits.set_max_depth(ReadLimits.UNLIMITED + 1)

        # the memory limit is independent of the maximum depth
        read_limits.set_max_depth(10)
        read_limits.set_memory_limit(1000)
        self.assertEqual(10, read_limits.get_max_depth())
        self.assertEqual(1000, read_limits.get_memory_limit(0))

    def test_read_depth_guard(self):
        read_limits = ReadLimits()
        read_limits.set_max_depth(1)
        reader = BitStreamReader(bytes(16), read_limits=read_limits)

        with ReadDepthGuard(reader):
            self.assertEqual(1, reader.depth)
            with self.assertRaises(PythonRuntimeException):
                with ReadDepthGuard(reader):
                    pass
            self.assertEqual(1, reader.depth)
        self.assertEqual(0, reader.depth)

        # the level is left also when the read ends by an exception
        with self.assertRaises(PythonRuntimeException):
            with ReadDepthGuard(reader):
                reader.bitposition = 16 * 8 - 8
                reader.read_bits(32)
        self.assertEqual(0, reader.depth)

    def test_read_depth_guard_recursion_error(self):
        read_limits = ReadLimits()
        read_limits.set_max_depth(ReadLimits.UNLIMITED)
        reader = BitStreamReader(bytes(16), read_limits=read_limits)

        # only the outermost level replaces RecursionError, the inner levels let it pass
        with self.assertRaises(PythonRuntimeException) as context:
            with ReadDepthGuard(reader):
                try:
                    with ReadDepthGuard(reader):
                        raise RecursionError("maximum recursion depth exceeded")
                except RecursionError:
                    self.assertEqual(1, reader.depth)
                    raise
        self.assertEqual(
            "BitStreamReader: Python recursion limit reached while reading a recursive type!",
            str(context.exception),
        )
        self.assertIsInstance(context.exception.__cause__, RecursionError)
        self.assertEqual(0, reader.depth)

    def test_read_depth_guard_without_depth_methods(self):
        # a reader which only imitates BitStreamReader and has no depth methods is not counted
        class ImitatingReader:
            def __init__(self):
                self.bitposition = 0

        reader = ImitatingReader()
        with ReadDepthGuard(reader):
            with ReadDepthGuard(reader):
                pass

        with self.assertRaises(RecursionError):
            with ReadDepthGuard(reader):
                raise RecursionError("maximum recursion depth exceeded")

    def test_read_depth_guard_without_depth_property(self):
        # a reader with the two methods but without depth is not counted either
        class ImitatingReader:
            def enter_recursive_read(self):
                raise AssertionError("not expected to be called")

            def leave_recursive_read(self):
                raise AssertionError("not expected to be called")

        reader = ImitatingReader()
        with self.assertRaises(RecursionError):
            with ReadDepthGuard(reader):
                raise RecursionError("maximum recursion depth exceeded")

    def test_read_recursive_type_recursion_limit(self):
        # a binary read which reaches the recursion limit of Python ends in PythonRuntimeException
        old_recursion_limit = sys.getrecursionlimit()
        try:
            sys.setrecursionlimit(max(old_recursion_limit, 10000))
            recursive = CreatorRecursive(0)
            for value in range(1, 101):
                recursive = CreatorRecursive(value, recursive, [])
            bitbuffer = zserio.serialize(recursive)

            read_limits = ReadLimits()
            read_limits.set_max_depth(ReadLimits.UNLIMITED)
            reader = BitStreamReader.from_bitbuffer(bitbuffer, read_limits=read_limits)
            sys.setrecursionlimit(200)
            with self.assertRaises(PythonRuntimeException) as context:
                CreatorRecursive.from_reader(reader)
        finally:
            sys.setrecursionlimit(old_recursion_limit)

        self.assertEqual(
            "BitStreamReader: Python recursion limit reached while reading a recursive type!",
            str(context.exception),
        )
        self.assertIsInstance(context.exception.__cause__, RecursionError)
        self.assertEqual(0, reader.depth)

    def test_read_recursive_type_without_depth_methods(self):
        recursive = CreatorRecursive(1, CreatorRecursive(2, None, []), [])
        bitbuffer = zserio.serialize(recursive)

        # a reader which only imitates BitStreamReader and has no depth methods still reads recursive types
        class ImitatingReader:
            def __init__(self, reader):
                self._reader = reader

            def __getattr__(self, name):
                if name in ("enter_recursive_read", "leave_recursive_read", "depth", "max_depth"):
                    raise AttributeError(name)
                return getattr(self._reader, name)

        read_limits = ReadLimits()
        read_limits.set_max_depth(0)
        reader = ImitatingReader(BitStreamReader.from_bitbuffer(bitbuffer, read_limits=read_limits))
        self.assertEqual(recursive, CreatorRecursive.from_reader(reader))
