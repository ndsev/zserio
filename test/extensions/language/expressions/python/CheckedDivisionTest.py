import zserio

import Expressions


class CheckedDivisionTest(Expressions.TestCase):
    def testWriteRead(self):
        checkedDivision = self._createCheckedDivision()

        bitBuffer = zserio.serialize(checkedDivision)
        readCheckedDivision = zserio.deserialize(self.api.CheckedDivision, bitBuffer)
        self.assertEqual(checkedDivision, readCheckedDivision)
        self.assertEqual(2, len(readCheckedDivision.items))
        self.assertTrue(readCheckedDivision.is_remainder_used())
        self.assertEqual(2, readCheckedDivision.quotient.expected)
        self.assertEqual(5, readCheckedDivision.remainder_bits)

    def testRemainderNotUsed(self):
        checkedDivision = self._createCheckedDivision()
        checkedDivision.total = 8
        checkedDivision.reset_remainder()
        checkedDivision.bounded = 1
        checkedDivision.quotient = self.api.Quotient(2, 2)
        checkedDivision.remainder_bits = 1

        bitBuffer = zserio.serialize(checkedDivision)
        readCheckedDivision = zserio.deserialize(self.api.CheckedDivision, bitBuffer)
        self.assertEqual(checkedDivision, readCheckedDivision)
        self.assertFalse(readCheckedDivision.is_remainder_used())

    def testFunctions(self):
        checkedDivision = self._createCheckedDivision()
        self.assertEqual(3, checkedDivision.divide32())
        self.assertEqual(1, checkedDivision.modulo32())
        self.assertEqual(1285714285, checkedDivision.divide64())
        self.assertEqual(5, checkedDivision.modulo64())
        self.assertEqual(2305843009213694976, checkedDivision.divide_u64())  # 2^61 + 1024
        self.assertEqual(3, checkedDivision.modulo_u64())
        self.assertEqual(2.5, checkedDivision.divide_float())

    def testSignedDivision(self):
        checkedDivision = self._createCheckedDivision()
        checkedDivision.dividend32 = -7
        checkedDivision.divisor32 = 2
        checkedDivision.dividend64 = -9000000000
        checkedDivision.divisor64 = 7
        self.assertEqual(-3, checkedDivision.divide32())
        self.assertEqual(-7 % 2, checkedDivision.modulo32())  # Python modulo as before
        self.assertEqual(-1285714285, checkedDivision.divide64())
        self.assertEqual(-9000000000 % 7, checkedDivision.modulo64())  # Python modulo as before

        checkedDivision.dividend32 = -(2**31)
        checkedDivision.divisor32 = 2
        checkedDivision.dividend64 = -(2**63)
        checkedDivision.divisor64 = -2
        self.assertEqual(-(2**30), checkedDivision.divide32())
        self.assertEqual(0, checkedDivision.modulo32())
        self.assertEqual(2**62, checkedDivision.divide64())
        self.assertEqual(0, checkedDivision.modulo64())

    def testConstants(self):
        self.assertEqual(50, self.api.UNITS_PER_ITEM)
        self.assertEqual(1, self.api.UNITS_LEFT)

    def testChoiceWithConstantCases(self):
        small = self.api.SelectedByConstant(self.api.UNITS_PER_ITEM, small_=0x12)
        self.assertEqual(self.api.SelectedByConstant.CHOICE_SMALL, small.choice_tag)
        smallBitBuffer = zserio.serialize(small)
        self.assertEqual(
            small, zserio.deserialize(self.api.SelectedByConstant, smallBitBuffer, self.api.UNITS_PER_ITEM)
        )

        large = self.api.SelectedByConstant(33, large_=0x1234)
        self.assertEqual(self.api.SelectedByConstant.CHOICE_LARGE, large.choice_tag)
        largeBitBuffer = zserio.serialize(large)
        self.assertEqual(large, zserio.deserialize(self.api.SelectedByConstant, largeBitBuffer, 33))

        other = self.api.SelectedByConstant(1, other_=0x12345678)
        self.assertEqual(self.api.SelectedByConstant.CHOICE_OTHER, other.choice_tag)
        otherBitBuffer = zserio.serialize(other)
        self.assertEqual(other, zserio.deserialize(self.api.SelectedByConstant, otherBitBuffer, 1))

    def _createCheckedDivision(self):
        return self.api.CheckedDivision(
            divisor_=self.DIVISOR,
            total_=self.TOTAL,
            items_=[0x01, 0x02],
            remainder_=0x07,
            bounded_=self.TOTAL // self.DIVISOR,
            quotient_=self.api.Quotient(self.TOTAL // self.DIVISOR, self.TOTAL // self.DIVISOR),
            remainder_bits_=5,
            dividend32_=7,
            divisor32_=2,
            dividend64_=9000000000,
            divisor64_=7,
            dividend_u64_=self.DIVIDEND_U64,
        )

    DIVISOR = 4
    TOTAL = 10
    DIVIDEND_U64 = 2**63 + 4099
