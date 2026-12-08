import zserio

import Templates


class TemplatedStructRecursionTest(Templates.TestCase):
    def testWriteRead(self):
        templatedStructRecursion = self.api.TemplatedStructRecursion(
            self.api.RecursiveTemplate_uint32(
                [1, 2, 3],
                self.api.RecursiveTemplate_uint32(
                    [2, 3, 4],
                    self.api.RecursiveTemplate_uint32([], None),  # lengthof(data) == 0 -> end of recursion
                ),
            )
        )

        writer = zserio.BitStreamWriter()
        templatedStructRecursion.write(writer)
        reader = zserio.BitStreamReader(writer.byte_array, writer.bitposition)
        readTemplatedStructRecursion = self.api.TemplatedStructRecursion.from_reader(reader)
        self.assertEqual(templatedStructRecursion, readTemplatedStructRecursion)

    def testReadMaxDepth(self):
        # each nested instance of the template is one level
        numNested = 10
        templatedStructRecursion = self._createChain(numNested)
        bitBuffer = zserio.serialize(templatedStructRecursion)

        readLimits = zserio.ReadLimits()
        readLimits.set_max_depth(numNested)
        self.assertEqual(
            templatedStructRecursion,
            zserio.deserialize(self.api.TemplatedStructRecursion, bitBuffer, read_limits=readLimits),
        )

        readLimits.set_max_depth(numNested - 1)
        with self.assertRaises(zserio.PythonRuntimeException) as context:
            zserio.deserialize(self.api.TemplatedStructRecursion, bitBuffer, read_limits=readLimits)
        self.assertEqual(
            "BitStreamReader: Depth limit exceeded while reading a recursive type!", str(context.exception)
        )

    def _createChain(self, numNested):
        # a chain of instances of the template, each one holding the next one while its data is not empty
        recursiveTemplate = self.api.RecursiveTemplate_uint32([], None)
        for i in range(numNested):
            recursiveTemplate = self.api.RecursiveTemplate_uint32([i], recursiveTemplate)

        return self.api.TemplatedStructRecursion(recursiveTemplate)
