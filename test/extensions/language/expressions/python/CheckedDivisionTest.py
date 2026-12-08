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

    def testMinusOneConstants(self):
        self.assertEqual(-100, self.api.NEGATED_UNITS)
        self.assertEqual(0, self.api.NEGATED_UNITS_LEFT)
        self.assertEqual(-50, self.api.NEGATED_HALF_UNITS)

    def testChoiceWithMinusOneCases(self):
        negated = self.api.SelectedBySignedConstant(self.api.NEGATED_UNITS, negated_=0x12)
        self.assertEqual(self.api.SelectedBySignedConstant.CHOICE_NEGATED, negated.choice_tag)
        negatedBitBuffer = zserio.serialize(negated)
        self.assertEqual(
            negated,
            zserio.deserialize(self.api.SelectedBySignedConstant, negatedBitBuffer, self.api.NEGATED_UNITS),
        )

        negatedNext = self.api.SelectedBySignedConstant(-101, negated_next_=0x1234)
        self.assertEqual(self.api.SelectedBySignedConstant.CHOICE_NEGATED_NEXT, negatedNext.choice_tag)
        negatedNextBitBuffer = zserio.serialize(negatedNext)
        self.assertEqual(
            negatedNext, zserio.deserialize(self.api.SelectedBySignedConstant, negatedNextBitBuffer, -101)
        )

        negatedHalf = self.api.SelectedBySignedConstant(self.api.NEGATED_HALF_UNITS, negated_half_=0x12345678)
        self.assertEqual(self.api.SelectedBySignedConstant.CHOICE_NEGATED_HALF, negatedHalf.choice_tag)
        negatedHalfBitBuffer = zserio.serialize(negatedHalf)
        self.assertEqual(
            negatedHalf,
            zserio.deserialize(
                self.api.SelectedBySignedConstant, negatedHalfBitBuffer, self.api.NEGATED_HALF_UNITS
            ),
        )

        other = self.api.SelectedBySignedConstant(100, other_=0x123456789)
        self.assertEqual(self.api.SelectedBySignedConstant.CHOICE_OTHER, other.choice_tag)
        otherBitBuffer = zserio.serialize(other)
        self.assertEqual(other, zserio.deserialize(self.api.SelectedBySignedConstant, otherBitBuffer, 100))

    def testWideOperands(self):
        # the values divide exactly in floating point, as Python integer division is computed
        wideOperands = self.api.WideOperands(
            dividend_varint_=-(2**62 + 3 * 2**11),
            divisor_varint_=2048,
            dividend_varuint_=2**64 - 2**11,
            divisor_varuint_=2048,
            dividend_int32_bits_=-(2**31),
            divisor_int32_bits_=2,
            dividend_u_int32_bits_=2**32 - 1,
            divisor_u_int32_bits_=65536,
            dividend_int64_bits_=-(2**63),
            divisor_int64_bits_=2,
            dividend_u_int64_bits_=2**64 - 2**12,
            divisor_u_int64_bits_=2**32,
        )

        self.assertEqual(-2251799813685251, wideOperands.divide_varint())
        self.assertEqual(0, wideOperands.modulo_varint())
        self.assertEqual(9007199254740991, wideOperands.divide_varuint())
        self.assertEqual(0, wideOperands.modulo_varuint())
        self.assertEqual(-1073741824, wideOperands.divide_int32_bits())
        self.assertEqual(0, wideOperands.modulo_int32_bits())
        self.assertEqual(65535, wideOperands.divide_u_int32_bits())
        self.assertEqual(65535, wideOperands.modulo_u_int32_bits())
        self.assertEqual(-4611686018427387904, wideOperands.divide_int64_bits())
        self.assertEqual(0, wideOperands.modulo_int64_bits())
        self.assertEqual(4294967295, wideOperands.divide_u_int64_bits())
        self.assertEqual(4294963200, wideOperands.modulo_u_int64_bits())

        bitBuffer = zserio.serialize(wideOperands)
        self.assertEqual(wideOperands, zserio.deserialize(self.api.WideOperands, bitBuffer))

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
