import zserio

import ArrayTypes

from zserio.readlimits import ARRAY_ELEMENT_SIZE


class AutoArrayEmptyCompoundsTest(ArrayTypes.TestCase):
    def testBitSizeOf(self):
        # only the three array lengths occupy bits
        autoArray = self._createAutoArray()
        self.assertEqual(3 * 8, autoArray.bitsizeof())

    def testReadWithMemoryLimit(self):
        autoArray = self._createAutoArray()
        bitBuffer = zserio.serialize(autoArray)

        # limit which is exactly enough
        readLimits = zserio.ReadLimits()
        readLimits.set_memory_limit(self.NEEDED_MEMORY)
        reader = zserio.BitStreamReader.from_bitbuffer(bitBuffer, read_limits=readLimits)
        self._checkReadAutoArray(bitBuffer, self.api.AutoArray.from_reader(reader))
        self.assertEqual(self.NEEDED_MEMORY, reader.memory_used)

        # limit which is one byte too small
        readLimits.set_memory_limit(self.NEEDED_MEMORY - 1)
        reader = zserio.BitStreamReader.from_bitbuffer(bitBuffer, read_limits=readLimits)
        with self.assertRaises(zserio.PythonRuntimeException) as context:
            self.api.AutoArray.from_reader(reader)
        self.assertEqual(
            "BitStreamReader: Memory limit exceeded while reading an array!", str(context.exception)
        )

    def testDeserializeWithMemoryLimit(self):
        autoArray = self._createAutoArray()
        bitBuffer = zserio.serialize(autoArray)

        readLimits = zserio.ReadLimits()
        readLimits.set_memory_limit(self.NEEDED_MEMORY)
        readAutoArray = zserio.deserialize(self.api.AutoArray, bitBuffer, read_limits=readLimits)
        self._checkReadAutoArray(bitBuffer, readAutoArray)

        readLimits.set_memory_limit(self.NEEDED_MEMORY - 1)
        with self.assertRaises(zserio.PythonRuntimeException):
            zserio.deserialize(self.api.AutoArray, bitBuffer, read_limits=readLimits)

    def _checkReadAutoArray(self, bitBuffer, readAutoArray):
        # a choice read in a case without a field cannot be compared, so the read object is checked by its
        # array lengths and by serializing it again
        self.assertEqual(self.NUM_ELEMENTS, len(readAutoArray.empty_struct_array))
        self.assertEqual(self.NUM_ELEMENTS, len(readAutoArray.disabled_fields_struct_array))
        self.assertEqual(self.NUM_ELEMENTS, len(readAutoArray.empty_case_choice_array))
        self.assertEqual(bitBuffer, zserio.serialize(readAutoArray))

    def _createAutoArray(self):
        return self.api.AutoArray(
            [self.api.EmptyStruct() for _ in range(self.NUM_ELEMENTS)],
            [self.api.DisabledFieldsStruct(False) for _ in range(self.NUM_ELEMENTS)],
            [self.api.EmptyCaseChoice(0) for _ in range(self.NUM_ELEMENTS)],
        )

    NUM_ELEMENTS = 5
    NEEDED_MEMORY = 3 * NUM_ELEMENTS * ARRAY_ELEMENT_SIZE
