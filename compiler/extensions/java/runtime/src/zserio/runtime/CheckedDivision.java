package zserio.runtime;

import java.math.BigInteger;

/**
 * Checked integer division and modulo used by the generated code.
 * <p>
 * Generated expressions which divide by, or take the modulo by, an integer value which is not a constant call
 * these methods instead of the plain operators. A divisor of zero throws ZserioError instead of
 * ArithmeticException. All other results are the same as the results of the plain operators.</p>
 */
public final class CheckedDivision
{
    /**
     * Divides two int values.
     *
     * @param dividend Dividend.
     * @param divisor  Divisor.
     *
     * @return The same result as <code>dividend / divisor</code>.
     *
     * @throws ZserioError When the divisor is zero.
     */
    public static int checkedDivide(int dividend, int divisor)
    {
        if (divisor == 0)
            throw new ZserioError(DIVISION_BY_ZERO_MESSAGE);

        return dividend / divisor;
    }

    /**
     * Divides two long values.
     *
     * @param dividend Dividend.
     * @param divisor  Divisor.
     *
     * @return The same result as <code>dividend / divisor</code>.
     *
     * @throws ZserioError When the divisor is zero.
     */
    public static long checkedDivide(long dividend, long divisor)
    {
        if (divisor == 0)
            throw new ZserioError(DIVISION_BY_ZERO_MESSAGE);

        return dividend / divisor;
    }

    /**
     * Divides two BigInteger values.
     *
     * @param dividend Dividend.
     * @param divisor  Divisor.
     *
     * @return The same result as <code>dividend.divide(divisor)</code>.
     *
     * @throws ZserioError When the divisor is zero.
     */
    public static BigInteger checkedDivide(BigInteger dividend, BigInteger divisor)
    {
        if (divisor.signum() == 0)
            throw new ZserioError(DIVISION_BY_ZERO_MESSAGE);

        return dividend.divide(divisor);
    }

    /**
     * Calculates the modulo of two int values.
     *
     * @param dividend Dividend.
     * @param divisor  Divisor.
     *
     * @return The same result as <code>dividend % divisor</code>.
     *
     * @throws ZserioError When the divisor is zero.
     */
    public static int checkedModulo(int dividend, int divisor)
    {
        if (divisor == 0)
            throw new ZserioError(MODULO_BY_ZERO_MESSAGE);

        return dividend % divisor;
    }

    /**
     * Calculates the modulo of two long values.
     *
     * @param dividend Dividend.
     * @param divisor  Divisor.
     *
     * @return The same result as <code>dividend % divisor</code>.
     *
     * @throws ZserioError When the divisor is zero.
     */
    public static long checkedModulo(long dividend, long divisor)
    {
        if (divisor == 0)
            throw new ZserioError(MODULO_BY_ZERO_MESSAGE);

        return dividend % divisor;
    }

    /**
     * Calculates the modulo of two BigInteger values.
     *
     * @param dividend Dividend.
     * @param divisor  Divisor.
     *
     * @return The same result as <code>dividend.mod(divisor)</code>.
     *
     * @throws ZserioError When the divisor is zero or negative.
     */
    public static BigInteger checkedModulo(BigInteger dividend, BigInteger divisor)
    {
        final int divisorSignum = divisor.signum();
        if (divisorSignum == 0)
            throw new ZserioError(MODULO_BY_ZERO_MESSAGE);
        if (divisorSignum < 0)
            throw new ZserioError(MODULO_BY_NEGATIVE_MESSAGE);

        return dividend.mod(divisor);
    }

    private CheckedDivision()
    {}

    private static final String DIVISION_BY_ZERO_MESSAGE = "Division by zero in an expression!";
    private static final String MODULO_BY_ZERO_MESSAGE = "Modulo by zero in an expression!";
    private static final String MODULO_BY_NEGATIVE_MESSAGE = "Modulo by a negative value in an expression!";
}
