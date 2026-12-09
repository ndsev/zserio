import sys
import unittest

from test_object.api import CreatorEnum, CreatorBitmask, CreatorObject, CreatorRecursive

from zserio.exception import PythonRuntimeException
from zserio.creator import ZserioTreeCreator
from zserio.bitbuffer import BitBuffer
from zserio import readlimits
from zserio.readlimits import ReadLimits


def _create_recursive_levels(creator, num_levels):
    # creates a chain of the given number of nested values, each one level deeper than its parent
    for i in range(num_levels):
        creator.begin_compound("nested")
        creator.set_value("value", i + 1)
    for _ in range(num_levels):
        creator.end_compound()


class ZserioTreeCreatorTest(unittest.TestCase):

    def test_create_object(self):
        creator = ZserioTreeCreator(CreatorObject.type_info())
        creator.begin_root()
        obj = creator.end_root()
        self.assertTrue(isinstance(obj, CreatorObject))

    def test_create_object_set_fields(self):
        creator = ZserioTreeCreator(CreatorObject.type_info())

        creator.begin_root()
        creator.set_value("value", 13)
        creator.set_value("text", "test")
        obj = creator.end_root()

        self.assertEqual(13, obj.value)
        self.assertEqual("test", obj.text)

    def test_create_object_full(self):
        creator = ZserioTreeCreator(CreatorObject.type_info())

        creator.begin_root()
        creator.set_value("value", 13)
        creator.set_value("text", "test")
        creator.begin_compound("nested")
        creator.set_value("value", 10)
        creator.set_value("text", "nested")
        creator.set_value("externData", BitBuffer(bytes([0x3C]), 6))
        creator.set_value("bytesData", bytearray([0xFF]))
        creator.set_value("creatorEnum", CreatorEnum.ONE)
        creator.set_value("creatorBitmask", CreatorBitmask.Values.WRITE)
        creator.end_compound()
        creator.begin_array("nestedArray")
        creator.begin_compound_element()
        creator.set_value("value", 5)
        creator.set_value("text", "nestedArray")
        creator.set_value("creatorEnum", CreatorEnum.TWO)
        creator.set_value("creatorBitmask", CreatorBitmask.Values.READ)
        creator.end_compound_element()
        creator.end_array()
        creator.begin_array("textArray")
        creator.add_value_element("this")
        creator.add_value_element("is")
        creator.add_value_element("text")
        creator.add_value_element("array")
        creator.end_array()
        creator.begin_array("externArray")
        creator.add_value_element(BitBuffer(bytes([0x0F]), 4))
        creator.end_array()
        creator.begin_array("bytesArray")
        creator.add_value_element(bytearray([0xCA, 0xFE]))
        creator.end_array()
        creator.set_value("optionalBool", False)
        creator.begin_compound("optionalNested")
        creator.set_value("text", "optionalNested")
        creator.end_compound()
        obj = creator.end_root()

        self.assertEqual(13, obj.value)
        self.assertEqual("test", obj.text)
        self.assertEqual(13, obj.nested.param)
        self.assertEqual(10, obj.nested.value)
        self.assertEqual("nested", obj.nested.text)
        self.assertEqual(bytes([0x3C]), obj.nested.extern_data.buffer)
        self.assertEqual(bytes([0xFF]), obj.nested.bytes_data)
        self.assertEqual(6, obj.nested.extern_data.bitsize)
        self.assertEqual(CreatorEnum.ONE, obj.nested.creator_enum)
        self.assertEqual(CreatorBitmask.Values.WRITE, obj.nested.creator_bitmask)
        self.assertEqual(1, len(obj.nested_array))
        self.assertEqual(5, obj.nested_array[0].value)
        self.assertEqual("nestedArray", obj.nested_array[0].text)
        self.assertEqual(CreatorEnum.TWO, obj.nested_array[0].creator_enum)
        self.assertEqual(CreatorBitmask.Values.READ, obj.nested_array[0].creator_bitmask)
        self.assertEqual(["this", "is", "text", "array"], obj.text_array)
        self.assertEqual(1, len(obj.extern_array))
        self.assertEqual(bytes([0x0F]), obj.extern_array[0].buffer)
        self.assertEqual(4, obj.extern_array[0].bitsize)
        self.assertEqual(1, len(obj.bytes_array))
        self.assertEqual(bytes([0xCA, 0xFE]), obj.bytes_array[0])
        self.assertEqual(False, obj.optional_bool)
        self.assertEqual("optionalNested", obj.optional_nested.text)

    def test_create_recursive_object(self):
        read_limits = ReadLimits()
        read_limits.set_max_depth(3)
        creator = ZserioTreeCreator(CreatorRecursive.type_info(), read_limits=read_limits)
        creator.begin_root()
        creator.set_value("value", 0)
        creator.begin_compound("nested")
        creator.set_value("value", 1)
        creator.begin_compound("nested")
        creator.set_value("value", 2)
        creator.begin_array("children")
        creator.begin_compound_element()
        creator.set_value("value", 3)
        creator.end_compound_element()
        creator.begin_compound_element()
        creator.set_value("value", 4)
        creator.end_compound_element()
        creator.end_array()
        creator.end_compound()
        creator.end_compound()

        # levels are left when their values are ended
        creator.begin_array("children")
        creator.begin_compound_element()
        creator.set_value("value", 5)
        _create_recursive_levels(creator, 2)
        creator.end_compound_element()
        creator.end_array()
        obj = creator.end_root()
        self.assertTrue(isinstance(obj, CreatorRecursive))

        self.assertEqual(0, obj.value)
        self.assertEqual(1, obj.nested.value)
        self.assertEqual(2, obj.nested.nested.value)
        self.assertEqual([3, 4], [child.value for child in obj.nested.nested.children])
        self.assertEqual(1, len(obj.children))
        self.assertEqual(2, obj.children[0].nested.nested.value)

    def test_create_recursive_object_default_max_depth(self):
        old_recursion_limit = sys.getrecursionlimit()
        sys.setrecursionlimit(max(old_recursion_limit, 10000))
        try:
            # at most 300 levels, so that a runtime without a default depth limit creates no endless chain
            num_levels = min(readlimits.DEFAULT_MAX_DEPTH, 300)
            creator = ZserioTreeCreator(CreatorRecursive.type_info())
            creator.begin_root()
            _create_recursive_levels(creator, num_levels)
            self.assertTrue(isinstance(creator.end_root(), CreatorRecursive))
        finally:
            sys.setrecursionlimit(old_recursion_limit)

    def test_create_recursive_object_unlimited(self):
        read_limits = ReadLimits()
        read_limits.set_max_depth(ReadLimits.UNLIMITED)
        creator = ZserioTreeCreator(CreatorRecursive.type_info(), read_limits=read_limits)
        creator.begin_root()
        # more levels than the shipped default allows
        _create_recursive_levels(creator, 300)
        self.assertTrue(isinstance(creator.end_root(), CreatorRecursive))

    def test_recursive_object_zero_max_depth(self):
        read_limits = ReadLimits()
        read_limits.set_max_depth(0)
        creator = ZserioTreeCreator(CreatorRecursive.type_info(), read_limits=read_limits)
        creator.begin_root()
        creator.set_value("value", 13)
        with self.assertRaises(PythonRuntimeException):
            creator.begin_compound("nested")
        with self.assertRaises(PythonRuntimeException):
            creator.begin_array("children")
        obj = creator.end_root()
        self.assertTrue(isinstance(obj, CreatorRecursive))
        self.assertEqual(13, obj.value)

    def test_recursive_object_max_depth(self):
        read_limits = ReadLimits()
        read_limits.set_max_depth(2)
        creator = ZserioTreeCreator(CreatorRecursive.type_info(), read_limits=read_limits)
        creator.begin_root()
        creator.begin_compound("nested")
        creator.begin_compound("nested")
        with self.assertRaises(PythonRuntimeException) as error:
            creator.begin_compound("nested")
        self.assertEqual(
            "ZserioTreeCreator: Depth limit exceeded while creating a recursive type!", str(error.exception)
        )
        with self.assertRaises(PythonRuntimeException):
            creator.begin_array("children")

        # the creator stays usable below the limit
        creator.end_compound()
        creator.begin_array("children")
        creator.end_array()
        creator.end_compound()
        self.assertTrue(isinstance(creator.end_root(), CreatorRecursive))

    def test_exceptions_before_root(self):
        creator = ZserioTreeCreator(CreatorObject.type_info())

        with self.assertRaises(PythonRuntimeException):
            creator.end_root()
        with self.assertRaises(PythonRuntimeException):
            creator.begin_array("nestedArray")
        with self.assertRaises(PythonRuntimeException):
            creator.end_array()
        with self.assertRaises(PythonRuntimeException):
            creator.begin_compound("nested")
        with self.assertRaises(PythonRuntimeException):
            creator.end_compound()
        with self.assertRaises(PythonRuntimeException):
            creator.set_value("value", 13)
        with self.assertRaises(PythonRuntimeException):
            creator.begin_compound_element()
        with self.assertRaises(PythonRuntimeException):
            creator.end_compound_element()
        with self.assertRaises(PythonRuntimeException):
            creator.add_value_element(13)

    def test_exceptions_in_root(self):
        creator = ZserioTreeCreator(CreatorObject.type_info())

        creator.begin_root()

        with self.assertRaises(PythonRuntimeException):
            creator.begin_root()
        with self.assertRaises(PythonRuntimeException):
            creator.begin_array("nonexistent")
        with self.assertRaises(PythonRuntimeException):
            creator.begin_array("nested")  # not an array
        with self.assertRaises(PythonRuntimeException):
            creator.end_array()
        with self.assertRaises(PythonRuntimeException):
            creator.begin_compound("nonexistent")
        with self.assertRaises(PythonRuntimeException):
            creator.begin_compound("nestedArray")  # is array
        with self.assertRaises(PythonRuntimeException):
            creator.end_compound()
        with self.assertRaises(PythonRuntimeException):
            creator.set_value("nonexistent", 13)
        with self.assertRaises(PythonRuntimeException):
            creator.set_value("nestedArray", 13)  # is array
        with self.assertRaises(PythonRuntimeException):
            creator.begin_compound_element()
        with self.assertRaises(PythonRuntimeException):
            creator.end_compound_element()
        with self.assertRaises(PythonRuntimeException):
            creator.add_value_element(13)

    def test_exceptions_in_compound(self):
        creator = ZserioTreeCreator(CreatorObject.type_info())

        creator.begin_root()
        creator.begin_compound("nested")

        with self.assertRaises(PythonRuntimeException):
            creator.begin_root()
        with self.assertRaises(PythonRuntimeException):
            creator.end_root()
        with self.assertRaises(PythonRuntimeException):
            creator.begin_array("nonexistent")
        with self.assertRaises(PythonRuntimeException):
            creator.begin_array("value")  # not an array
        with self.assertRaises(PythonRuntimeException):
            creator.end_array()
        with self.assertRaises(PythonRuntimeException):
            creator.begin_compound("nonexistent")
        with self.assertRaises(PythonRuntimeException):
            creator.begin_compound("text")  # not a compound
        with self.assertRaises(PythonRuntimeException):
            creator.set_value("nonexistent", "test")
        with self.assertRaises(PythonRuntimeException):
            creator.set_value("value", "test")  # wrong type
        with self.assertRaises(PythonRuntimeException):
            creator.begin_compound_element()
        with self.assertRaises(PythonRuntimeException):
            creator.end_compound_element()
        with self.assertRaises(PythonRuntimeException):
            creator.add_value_element(13)
        with self.assertRaises(PythonRuntimeException):
            creator.get_element_type()

    def test_exceptions_in_compound_array(self):
        creator = ZserioTreeCreator(CreatorObject.type_info())
        creator.begin_root()
        creator.begin_array("nestedArray")

        with self.assertRaises(PythonRuntimeException):
            creator.begin_root()
        with self.assertRaises(PythonRuntimeException):
            creator.end_root()
        with self.assertRaises(PythonRuntimeException):
            creator.begin_array("nonexistent")
        with self.assertRaises(PythonRuntimeException):
            creator.begin_compound("nonexistent")
        with self.assertRaises(PythonRuntimeException):
            creator.end_compound()
        with self.assertRaises(PythonRuntimeException):
            creator.set_value("nonexistent", 13)
        with self.assertRaises(PythonRuntimeException):
            creator.end_compound_element()
        with self.assertRaises(PythonRuntimeException):
            creator.add_value_element(13)
        with self.assertRaises(PythonRuntimeException):
            creator.get_field_type("nonexistent")

    def test_exceptions_in_simple_array(self):
        creator = ZserioTreeCreator(CreatorObject.type_info())
        creator.begin_root()
        creator.begin_array("textArray")

        with self.assertRaises(PythonRuntimeException):
            creator.begin_root()
        with self.assertRaises(PythonRuntimeException):
            creator.end_root()
        with self.assertRaises(PythonRuntimeException):
            creator.begin_array("nonexistent")
        with self.assertRaises(PythonRuntimeException):
            creator.begin_compound("nonexistent")
        with self.assertRaises(PythonRuntimeException):
            creator.end_compound()
        with self.assertRaises(PythonRuntimeException):
            creator.set_value("nonexistent", 13)
        with self.assertRaises(PythonRuntimeException):
            creator.begin_compound_element()  # not a compound array
        with self.assertRaises(PythonRuntimeException):
            creator.end_compound_element()
        with self.assertRaises(PythonRuntimeException):
            creator.add_value_element(13)  # wrong type
        with self.assertRaises(PythonRuntimeException):
            creator.get_field_type("nonexistent")

    def test_exceptions_in_compound_element(self):
        creator = ZserioTreeCreator(CreatorObject.type_info())
        creator.begin_root()
        creator.begin_array("nestedArray")
        creator.begin_compound_element()

        with self.assertRaises(PythonRuntimeException):
            creator.begin_root()
        with self.assertRaises(PythonRuntimeException):
            creator.end_root()
        with self.assertRaises(PythonRuntimeException):
            creator.begin_array("nonexistent")
        with self.assertRaises(PythonRuntimeException):
            creator.end_array()
        with self.assertRaises(PythonRuntimeException):
            creator.begin_compound("nonexistent")
        with self.assertRaises(PythonRuntimeException):
            creator.end_compound()
        with self.assertRaises(PythonRuntimeException):
            creator.set_value("nonexistent", 13)
        with self.assertRaises(PythonRuntimeException):
            creator.begin_compound_element()
        with self.assertRaises(PythonRuntimeException):
            creator.add_value_element(13)
