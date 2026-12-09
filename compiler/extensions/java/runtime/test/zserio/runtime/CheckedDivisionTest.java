package zserio.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigInteger;

import org.junit.jupiter.api.Test;

public class CheckedDivisionTest
{
    @Test
    public void checkedDivideInt()
    {
        assertEquals(10 / 3, CheckedDivision.checkedDivide(10, 3));
        assertEquals(-7 / 2, CheckedDivision.checkedDivide(-7, 2));
        assertEquals(7 / -2, CheckedDivision.checkedDivide(7, -2));
        assertEquals(-7 / -2, CheckedDivision.checkedDivide(-7, -2));
        assertEquals(Integer.MIN_VALUE / -1, CheckedDivision.checkedDivide(Integer.MIN_VALUE, -1));

        final short shortDividend = 255;
        final byte byteDivisor = -3;
        assertEquals(shortDividend / byteDivisor, CheckedDivision.checkedDivide(shortDividend, byteDivisor));
    }

    @Test
    public void checkedDivideLong()
    {
        assertEquals(10L / 3L, CheckedDivision.checkedDivide(10L, 3L));
        assertEquals(-9L / 4L, CheckedDivision.checkedDivide(-9L, 4L));
        assertEquals(4294967295L / -7, CheckedDivision.checkedDivide(4294967295L, -7));
        assertEquals(Long.MIN_VALUE / -1L, CheckedDivision.checkedDivide(Long.MIN_VALUE, -1L));
    }

    @Test
    public void checkedDivideBigInteger()
    {
        final BigInteger dividend = new BigInteger("18446744073709551615");
        assertEquals(dividend.divide(BigInteger.valueOf(7)),
                CheckedDivision.checkedDivide(dividend, BigInteger.valueOf(7)));
        assertEquals(dividend.divide(BigInteger.valueOf(-7)),
                CheckedDivision.checkedDivide(dividend, BigInteger.valueOf(-7)));
        assertEquals(BigInteger.valueOf(-7).divide(BigInteger.valueOf(2)),
                CheckedDivision.checkedDivide(BigInteger.valueOf(-7), BigInteger.valueOf(2)));
    }

    @Test
    public void checkedModuloInt()
    {
        assertEquals(10 % 3, CheckedDivision.checkedModulo(10, 3));
        assertEquals(-7 % 2, CheckedDivision.checkedModulo(-7, 2));
        assertEquals(7 % -2, CheckedDivision.checkedModulo(7, -2));
        assertEquals(Integer.MIN_VALUE % -1, CheckedDivision.checkedModulo(Integer.MIN_VALUE, -1));
    }

    @Test
    public void checkedModuloLong()
    {
        assertEquals(10L % 3L, CheckedDivision.checkedModulo(10L, 3L));
        assertEquals(-9L % 4L, CheckedDivision.checkedModulo(-9L, 4L));
        assertEquals(Long.MIN_VALUE % -1L, CheckedDivision.checkedModulo(Long.MIN_VALUE, -1L));
    }

    @Test
    public void checkedModuloBigInteger()
    {
        final BigInteger dividend = new BigInteger("18446744073709551615");
        assertEquals(dividend.mod(BigInteger.valueOf(7)),
                CheckedDivision.checkedModulo(dividend, BigInteger.valueOf(7)));
        assertEquals(BigInteger.valueOf(-7).mod(BigInteger.valueOf(4)),
                CheckedDivision.checkedModulo(BigInteger.valueOf(-7), BigInteger.valueOf(4)));
    }

    @Test
    public void divisorZero()
    {
        final ZserioError divideIntError =
                assertThrows(ZserioError.class, () -> CheckedDivision.checkedDivide(1, 0));
        assertEquals("Division by zero in an expression!", divideIntError.getMessage());
        assertThrows(ZserioError.class, () -> CheckedDivision.checkedDivide(1L, 0L));
        assertThrows(ZserioError.class, () -> CheckedDivision.checkedDivide(BigInteger.ONE, BigInteger.ZERO));

        final ZserioError moduloIntError =
                assertThrows(ZserioError.class, () -> CheckedDivision.checkedModulo(1, 0));
        assertEquals("Modulo by zero in an expression!", moduloIntError.getMessage());
        assertThrows(ZserioError.class, () -> CheckedDivision.checkedModulo(1L, 0L));
        assertThrows(ZserioError.class, () -> CheckedDivision.checkedModulo(BigInteger.ONE, BigInteger.ZERO));
    }

    @Test
    public void bigIntegerModuloByNegative()
    {
        final ZserioError error = assertThrows(
                ZserioError.class, () -> CheckedDivision.checkedModulo(BigInteger.ONE, BigInteger.valueOf(-1)));
        assertEquals("Modulo by a negative value in an expression!", error.getMessage());
    }
}
