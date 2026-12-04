package expressions;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigInteger;

import org.junit.jupiter.api.Test;

import zserio.runtime.io.BitBuffer;
import zserio.runtime.io.SerializeUtil;

import expressions.checked_division.CheckedDivision;
import expressions.checked_division.Quotient;
import expressions.checked_division.SelectedByConstant;
import expressions.checked_division.UNITS_LEFT;
import expressions.checked_division.UNITS_PER_ITEM;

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
