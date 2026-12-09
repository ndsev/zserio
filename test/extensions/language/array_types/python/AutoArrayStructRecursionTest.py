import os
import zserio

import ArrayTypes

from testutils import getApiDir, raisedRecursionLimit


class AutoArrayStructRecursionTest(ArrayTypes.TestCase):
    def testBitSizeOfLength1(self):
        self._checkBitSizeOf(self.AUTO_ARRAY_LENGTH1)

    def testBitSizeOfLength2(self):
        self._checkBitSizeOf(self.AUTO_ARRAY_LENGTH2)

    def testInitializeOffsetsLength1(self):
        self._checkInitializeOffsets(self.AUTO_ARRAY_LENGTH1)

    def testInitializeOffsetsLength2(self):
        self._checkInitializeOffsets(self.AUTO_ARRAY_LENGTH2)

    def testReadLength1(self):
        self._checkRead(self.AUTO_ARRAY_LENGTH1)

    def testReadLength2(self):
        self._checkRead(self.AUTO_ARRAY_LENGTH2)

    def testWriteReadLength1(self):
        self._checkWriteRead(self.AUTO_ARRAY_LENGTH1)

    def testWriteReadLength2(self):
        self._checkWriteRead(self.AUTO_ARRAY_LENGTH2)

    def testWriteReadFileLength1(self):
        self._checkWriteReadFile(self.AUTO_ARRAY_LENGTH1)

    def testWriteReadFileLength2(self):
        self._checkWriteReadFile(self.AUTO_ARRAY_LENGTH2)

    def testReadMaxDepth(self):
        # the array of each object is one level, also the empty array of the last one
        numNestedObjects = 10
        obj = self._createChain(numNestedObjects)
        bitBuffer = zserio.serialize(obj)

        readLimits = zserio.ReadLimits()
        readLimits.set_max_depth(numNestedObjects + 1)
        self.assertEqual(
            obj, zserio.deserialize(self.api.AutoArrayRecursion, bitBuffer, read_limits=readLimits)
        )

        readLimits.set_max_depth(numNestedObjects)
        with self.assertRaises(zserio.PythonRuntimeException) as context:
            zserio.deserialize(self.api.AutoArrayRecursion, bitBuffer, read_limits=readLimits)
        self.assertEqual(
            "BitStreamReader: Depth limit exceeded while reading a recursive type!", str(context.exception)
        )

    def testReadDefaultMaxDepth(self):
        # at most 300 levels, so that a runtime without a default depth limit builds no endless chain
        numLevels = min(zserio.readlimits.DEFAULT_MAX_DEPTH, 300)
        if numLevels == 0:
            # a default of 0 levels allows no array of the type, not even an empty one
            bitBuffer = zserio.serialize(self._createChain(0))
            with self.assertRaises(zserio.PythonRuntimeException):
                zserio.deserialize(self.api.AutoArrayRecursion, bitBuffer)
            return

        # the empty array of the last object is a level as well
        obj = self._createChain(numLevels - 1)
        with raisedRecursionLimit():
            bitBuffer = zserio.serialize(obj)
            self.assertEqual(obj, zserio.deserialize(self.api.AutoArrayRecursion, bitBuffer))

    def _checkBitSizeOf(self, numElements):
        autoArrayRecursion = self._createAutoArrayRecursion(numElements)
        bitPosition = 2
        autoArrayRecursionBitSize = 8 + 8 + numElements * (8 + 8)
        self.assertEqual(autoArrayRecursionBitSize, autoArrayRecursion.bitsizeof(bitPosition))

    def _checkInitializeOffsets(self, numElements):
        autoArrayRecursion = self._createAutoArrayRecursion(numElements)
        bitPosition = 2
        expectedEndBitPosition = bitPosition + 8 + 8 + numElements * (8 + 8)
        self.assertEqual(expectedEndBitPosition, autoArrayRecursion.initialize_offsets(bitPosition))

    def _checkRead(self, numElements):
        writer = zserio.BitStreamWriter()
        AutoArrayStructRecursionTest._writeAutoArrayRecursionToStream(writer, numElements)

        reader = zserio.BitStreamReader(writer.byte_array, writer.bitposition)
        autoArrayRecursion = self.api.AutoArrayRecursion.from_reader(reader)
        self._checkAutoArrayRecursion(autoArrayRecursion, numElements)

    def _checkWriteRead(self, numElements):
        autoArrayRecursion = self._createAutoArrayRecursion(numElements)
        bitBuffer = zserio.serialize(autoArrayRecursion)

        self.assertEqual(autoArrayRecursion.bitsizeof(), bitBuffer.bitsize)
        self.assertEqual(autoArrayRecursion.initialize_offsets(), bitBuffer.bitsize)

        readAutoArrayRecursion = zserio.deserialize(self.api.AutoArrayRecursion, bitBuffer)
        self._checkAutoArrayRecursion(readAutoArrayRecursion, numElements)

    def _checkWriteReadFile(self, numElements):
        autoArrayRecursion = self._createAutoArrayRecursion(numElements)

        filename = self.BLOB_NAME_BASE + str(numElements) + ".blob"
        zserio.serialize_to_file(autoArrayRecursion, filename)

        readAutoArrayRecursion = zserio.deserialize_from_file(self.api.AutoArrayRecursion, filename)
        self._checkAutoArrayRecursion(readAutoArrayRecursion, numElements)

    def _createAutoArrayRecursion(self, numElements):
        autoArray = []
        for i in range(1, numElements + 1):
            element = self.api.AutoArrayRecursion(i, [])
            autoArray.append(element)

        return self.api.AutoArrayRecursion(0, autoArray)

    def _checkAutoArrayRecursion(self, autoArrayRecursion, numElements):
        self.assertEqual(0, autoArrayRecursion.id)
        autoArray = autoArrayRecursion.auto_array_recursion
        self.assertEqual(numElements, len(autoArray))
        for i in range(1, numElements + 1):
            element = autoArray[i - 1]
            self.assertEqual(i, element.id)
            self.assertEqual(0, len(element.auto_array_recursion))

    @staticmethod
    def _writeAutoArrayRecursionToStream(writer, numElements):
        writer.write_bits(0, 8)
        writer.write_varsize(numElements)
        for i in range(1, numElements + 1):
            writer.write_bits(i, 8)
            writer.write_varsize(0)

    BLOB_NAME_BASE = os.path.join(getApiDir(os.path.dirname(__file__)), "auto_array_struct_recursion_")
    AUTO_ARRAY_LENGTH1 = 5
    AUTO_ARRAY_LENGTH2 = 10

    def _createChain(self, numNestedObjects):
        # a chain of objects, each one the only element of the array of its parent, the last one with an empty
        # array
        obj = self.api.AutoArrayRecursion(0, [])
        for i in range(numNestedObjects):
            obj = self.api.AutoArrayRecursion((i + 1) % 256, [obj])

        return obj
