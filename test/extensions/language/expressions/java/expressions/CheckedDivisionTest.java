package expressions;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigInteger;

import org.junit.jupiter.api.Test;

import zserio.runtime.io.BitBuffer;
import zserio.runtime.io.SerializeUtil;

import expressions.checked_division.CheckedDivision;
import expressions.checked_division.NEGATED_HALF_UNITS;
import expressions.checked_division.NEGATED_UNITS;
import expressions.checked_division.NEGATED_UNITS_LEFT;
import expressions.checked_division.Quotient;
import expressions.checked_division.SelectedByConstant;
import expressions.checked_division.SelectedBySignedConstant;
import expressions.checked_division.UNITS_LEFT;
import expressions.checked_division.UNITS_PER_ITEM;
import expressions.checked_division.WideOperands;

public class CheckedDivisionTest
{
    @Test
    public void writeRead()
    {
        final CheckedDivision checkedDivision = createCheckedDivision();

        final BitBuffer bitBuffer = SerializeUtil.serialize(checkedDivision);
        final CheckedDivision readCheckedDivision = SerializeUtil.deserialize(CheckedDivision.class, bitBuffer);
        assertEquals(checkedDivision, readCheckedDivision);
        assertEquals(2, readCheckedDivision.getItems().length);
        assertTrue(readCheckedDivision.isRemainderUsed());
        assertEquals(2, readCheckedDivision.getQuotient().getExpected());
        assertEquals(BigInteger.valueOf(5), readCheckedDivision.getRemainderBits());
    }

    @Test
    public void remainderNotUsed()
    {
        final CheckedDivision checkedDivision = createCheckedDivision();
        checkedDivision.setTotal(8);
        checkedDivision.resetRemainder();
        checkedDivision.setBounded(1);
        checkedDivision.setQuotient(new Quotient(2, 2));
        checkedDivision.setRemainderBits(BigInteger.ONE);

        final BitBuffer bitBuffer = SerializeUtil.serialize(checkedDivision);
        final CheckedDivision readCheckedDivision = SerializeUtil.deserialize(CheckedDivision.class, bitBuffer);
        assertEquals(checkedDivision, readCheckedDivision);
        assertFalse(readCheckedDivision.isRemainderUsed());
    }

    @Test
    public void functions()
    {
        final CheckedDivision checkedDivision = createCheckedDivision();
        assertEquals(3, checkedDivision.funcDivide32());
        assertEquals(1, checkedDivision.funcModulo32());
        assertEquals(1285714285L, checkedDivision.funcDivide64());
        assertEquals(5L, checkedDivision.funcModulo64());
        assertEquals(new BigInteger("2305843009213694976"), checkedDivision.funcDivideU64()); // 2^61 + 1024
        assertEquals(BigInteger.valueOf(3), checkedDivision.funcModuloU64());
        assertEquals(2.5, checkedDivision.funcDivideFloat());
    }

    @Test
    public void signedDivision()
    {
        final CheckedDivision checkedDivision = createCheckedDivision();
        checkedDivision.setDividend32(-7);
        checkedDivision.setDivisor32(2);
        checkedDivision.setDividend64(-9000000000L);
        checkedDivision.setDivisor64(7);
        assertEquals(-3, checkedDivision.funcDivide32());
        assertEquals(-1, checkedDivision.funcModulo32());
        assertEquals(-1285714285L, checkedDivision.funcDivide64());
        assertEquals(-5L, checkedDivision.funcModulo64());

        checkedDivision.setDividend32(Integer.MIN_VALUE);
        checkedDivision.setDivisor32(2);
        checkedDivision.setDividend64(Long.MIN_VALUE);
        checkedDivision.setDivisor64(-2);
        assertEquals(Integer.MIN_VALUE / 2, checkedDivision.funcDivide32());
        assertEquals(0, checkedDivision.funcModulo32());
        assertEquals(Long.MIN_VALUE / -2, checkedDivision.funcDivide64());
        assertEquals(0L, checkedDivision.funcModulo64());
    }

    @Test
    public void constants()
    {
        assertEquals(50, UNITS_PER_ITEM.UNITS_PER_ITEM);
        assertEquals(1, UNITS_LEFT.UNITS_LEFT);
    }

    @Test
    public void choiceWithConstantCases()
    {
        final SelectedByConstant small = new SelectedByConstant(UNITS_PER_ITEM.UNITS_PER_ITEM);
        small.setSmall((short)0x12);
        assertEquals(SelectedByConstant.CHOICE_small, small.choiceTag());
        final BitBuffer smallBitBuffer = SerializeUtil.serialize(small);
        assertEquals(small,
                SerializeUtil.deserialize(
                        SelectedByConstant.class, smallBitBuffer, UNITS_PER_ITEM.UNITS_PER_ITEM));

        final SelectedByConstant large = new SelectedByConstant(33);
        large.setLarge(0x1234);
        assertEquals(SelectedByConstant.CHOICE_large, large.choiceTag());
        final BitBuffer largeBitBuffer = SerializeUtil.serialize(large);
        assertEquals(large, SerializeUtil.deserialize(SelectedByConstant.class, largeBitBuffer, 33));

        final SelectedByConstant other = new SelectedByConstant(1);
        other.setOther(0x12345678L);
        assertEquals(SelectedByConstant.CHOICE_other, other.choiceTag());
        final BitBuffer otherBitBuffer = SerializeUtil.serialize(other);
        assertEquals(other, SerializeUtil.deserialize(SelectedByConstant.class, otherBitBuffer, 1));
    }

    @Test
    public void minusOneConstants()
    {
        assertEquals(-100, NEGATED_UNITS.NEGATED_UNITS);
        assertEquals(0, NEGATED_UNITS_LEFT.NEGATED_UNITS_LEFT);
        assertEquals(-50, NEGATED_HALF_UNITS.NEGATED_HALF_UNITS);
    }

    @Test
    public void choiceWithMinusOneCases()
    {
        final SelectedBySignedConstant negated = new SelectedBySignedConstant(NEGATED_UNITS.NEGATED_UNITS);
        negated.setNegated((short)0x12);
        assertEquals(SelectedBySignedConstant.CHOICE_negated, negated.choiceTag());
        final BitBuffer negatedBitBuffer = SerializeUtil.serialize(negated);
        assertEquals(negated,
                SerializeUtil.deserialize(
                        SelectedBySignedConstant.class, negatedBitBuffer, NEGATED_UNITS.NEGATED_UNITS));

        final SelectedBySignedConstant negatedNext = new SelectedBySignedConstant(-101);
        negatedNext.setNegatedNext(0x1234);
        assertEquals(SelectedBySignedConstant.CHOICE_negatedNext, negatedNext.choiceTag());
        final BitBuffer negatedNextBitBuffer = SerializeUtil.serialize(negatedNext);
        assertEquals(negatedNext,
                SerializeUtil.deserialize(SelectedBySignedConstant.class, negatedNextBitBuffer, -101));

        final SelectedBySignedConstant negatedHalf =
                new SelectedBySignedConstant(NEGATED_HALF_UNITS.NEGATED_HALF_UNITS);
        negatedHalf.setNegatedHalf(0x12345678L);
        assertEquals(SelectedBySignedConstant.CHOICE_negatedHalf, negatedHalf.choiceTag());
        final BitBuffer negatedHalfBitBuffer = SerializeUtil.serialize(negatedHalf);
        assertEquals(negatedHalf,
                SerializeUtil.deserialize(SelectedBySignedConstant.class, negatedHalfBitBuffer,
                        NEGATED_HALF_UNITS.NEGATED_HALF_UNITS));

        final SelectedBySignedConstant other = new SelectedBySignedConstant(100);
        other.setOther(BigInteger.valueOf(0x123456789L));
        assertEquals(SelectedBySignedConstant.CHOICE_other, other.choiceTag());
        final BitBuffer otherBitBuffer = SerializeUtil.serialize(other);
        assertEquals(other, SerializeUtil.deserialize(SelectedBySignedConstant.class, otherBitBuffer, 100));
    }

    @Test
    public void wideOperands()
    {
        final WideOperands wideOperands = new WideOperands();
        wideOperands.setDividendVarint(-4611686018427394048L); // -(2^62 + 3 * 2^11)
        wideOperands.setDivisorVarint(2048);
        wideOperands.setDividendVaruint(new BigInteger("18446744073709549568")); // 2^64 - 2^11
        wideOperands.setDivisorVaruint(BigInteger.valueOf(2048));
        wideOperands.setDividendInt32Bits(Integer.MIN_VALUE);
        wideOperands.setDivisorInt32Bits(2);
        wideOperands.setDividendUInt32Bits(4294967295L);
        wideOperands.setDivisorUInt32Bits(65536);
        wideOperands.setDividendInt64Bits(Long.MIN_VALUE);
        wideOperands.setDivisorInt64Bits(2);
        wideOperands.setDividendUInt64Bits(new BigInteger("18446744073709547520")); // 2^64 - 2^12
        wideOperands.setDivisorUInt64Bits(BigInteger.valueOf(4294967296L)); // 2^32

        assertEquals(-2251799813685251L, wideOperands.funcDivideVarint());
        assertEquals(0L, wideOperands.funcModuloVarint());
        assertEquals(BigInteger.valueOf(9007199254740991L), wideOperands.funcDivideVaruint());
        assertEquals(BigInteger.ZERO, wideOperands.funcModuloVaruint());
        assertEquals(-1073741824, wideOperands.funcDivideInt32Bits());
        assertEquals(0, wideOperands.funcModuloInt32Bits());
        assertEquals(65535L, wideOperands.funcDivideUInt32Bits());
        assertEquals(65535L, wideOperands.funcModuloUInt32Bits());
        assertEquals(-4611686018427387904L, wideOperands.funcDivideInt64Bits());
        assertEquals(0L, wideOperands.funcModuloInt64Bits());
        assertEquals(BigInteger.valueOf(4294967295L), wideOperands.funcDivideUInt64Bits());
        assertEquals(BigInteger.valueOf(4294963200L), wideOperands.funcModuloUInt64Bits());

        final BitBuffer bitBuffer = SerializeUtil.serialize(wideOperands);
        assertEquals(wideOperands, SerializeUtil.deserialize(WideOperands.class, bitBuffer));
    }

    private static CheckedDivision createCheckedDivision()
    {
        final CheckedDivision checkedDivision = new CheckedDivision();
        checkedDivision.setDivisor(DIVISOR);
        checkedDivision.setTotal(TOTAL);
        checkedDivision.setItems(new short[] {0x01, 0x02});
        checkedDivision.setRemainder((short)0x07);
        checkedDivision.setBounded(TOTAL / DIVISOR);
        checkedDivision.setQuotient(new Quotient(TOTAL / DIVISOR, TOTAL / DIVISOR));
        checkedDivision.setRemainderBits(BigInteger.valueOf(5));
        checkedDivision.setDividend32(7);
        checkedDivision.setDivisor32(2);
        checkedDivision.setDividend64(9000000000L);
        checkedDivision.setDivisor64(7);
        checkedDivision.setDividendU64(DIVIDEND_U64);

        return checkedDivision;
    }

    private static final short DIVISOR = 4;
    private static final int TOTAL = 10;
    private static final BigInteger DIVIDEND_U64 = new BigInteger("9223372036854779907"); // 2^63 + 4099
}
