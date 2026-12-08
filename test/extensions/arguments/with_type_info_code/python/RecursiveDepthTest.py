import zserio

import WithTypeInfoCode


class RecursiveDepthTest(WithTypeInfoCode.TestCase):
    def testUnionReadMaxDepth(self):
        # the array of each union which selects it is one level
        numNested = 10
        recursiveUnion = self._createUnionChain(numNested)
        bitBuffer = zserio.serialize(recursiveUnion)

        readLimits = zserio.ReadLimits()
        readLimits.set_max_depth(numNested)
        self.assertEqual(
            recursiveUnion, zserio.deserialize(self.api.RecursiveUnion, bitBuffer, read_limits=readLimits)
        )

        readLimits.set_max_depth(numNested - 1)
        with self.assertRaises(zserio.PythonRuntimeException) as context:
            zserio.deserialize(self.api.RecursiveUnion, bitBuffer, read_limits=readLimits)
        self.assertEqual(self.DEPTH_LIMIT_MESSAGE, str(context.exception))

    def testChoiceReadMaxDepth(self):
        # the arguments bound the nesting: both arrays are one level each
        recursiveChoice = self._createChoice()
        bitBuffer = zserio.serialize(recursiveChoice)

        readLimits = zserio.ReadLimits()
        readLimits.set_max_depth(2)
        self.assertEqual(
            recursiveChoice,
            zserio.deserialize(self.api.RecursiveChoice, bitBuffer, True, True, read_limits=readLimits),
        )

        readLimits.set_max_depth(1)
        with self.assertRaises(zserio.PythonRuntimeException) as context:
            zserio.deserialize(self.api.RecursiveChoice, bitBuffer, True, True, read_limits=readLimits)
        self.assertEqual(self.DEPTH_LIMIT_MESSAGE, str(context.exception))

    def _createUnionChain(self, numNested):
        # a chain of unions, each one selecting the array which holds the next one, the last one selecting the
        # number
        recursiveUnion = self.api.RecursiveUnion(field_u32_=13)
        for _ in range(numNested):
            recursiveUnion = self.api.RecursiveUnion(recursive_=[recursiveUnion])

        return recursiveUnion

    def _createChoice(self):
        # a choice with the arguments (True, True) holds an array of choices (True, False), which hold an array
        # of choices (False, False), which hold the number
        leaf = self.api.RecursiveChoice(False, False, field_u32_=13)
        middle = self.api.RecursiveChoice(True, False, recursive_=[leaf])
        return self.api.RecursiveChoice(True, True, recursive_=[middle])

    DEPTH_LIMIT_MESSAGE = "BitStreamReader: Depth limit exceeded while reading a recursive type!"
