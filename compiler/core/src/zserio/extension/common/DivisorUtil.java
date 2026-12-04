package zserio.extension.common;

import java.math.BigInteger;

import zserio.antlr.ZserioParser;
import zserio.ast.AstNode;
import zserio.ast.BitmaskValue;
import zserio.ast.Constant;
import zserio.ast.EnumItem;
import zserio.ast.Expression;
import zserio.ast.Package;
import zserio.ast.ZserioType;

/**
 * Decides whether a divisor of a division or modulo is a constant, for the generators which check the divisors
 * read from the data.
 *
 * This is currently used for C++, Java and Python extensions.
 */
public final class DivisorUtil
{
    /**
     * Checks whether the divisor is an integer constant which is neither zero nor, optionally, minus one.
     *
     * A divisor is a constant when its value is known at compile time, or when it reads nothing from the data,
     * so it consists only of literals, constants, enumeration items and bitmask values, and its bounds are
     * known. Bounds of a divisor which reads a field are never used, because they are calculated without
     * the wrap around of the native types.
     *
     * @param divisor          Divisor expression.
     * @param excludeMinusOne  True when minus one does not count as a constant divisor.
     *
     * @return True when the divisor is a constant which is neither zero nor, optionally, minus one.
     */
    public static boolean isNonZeroConstant(Expression divisor, boolean excludeMinusOne)
    {
        final BigInteger value = divisor.getIntegerValue();
        if (value != null)
            return value.signum() != 0 && !(excludeMinusOne && value.equals(MINUS_ONE));

        if (!readsNoData(divisor))
            return false;

        final BigInteger lowerBound = divisor.getIntegerLowerBound();
        final BigInteger upperBound = divisor.getIntegerUpperBound();
        if (lowerBound == null || upperBound == null)
            return false;

        final BigInteger upperExcluded = excludeMinusOne ? MINUS_ONE : BigInteger.ZERO;

        return lowerBound.signum() > 0 || upperBound.compareTo(upperExcluded) < 0;
    }

    private static boolean readsNoData(Expression expr)
    {
        if (expr.op1() == null)
        {
            if (expr.getType() == ZserioParser.INDEX)
                return false;

            if (expr.getType() != ZserioParser.ID)
                return true; // literal

            final AstNode symbol = expr.getExprSymbolObject();

            return symbol instanceof Constant || symbol instanceof EnumItem || symbol instanceof BitmaskValue ||
                    symbol instanceof ZserioType || symbol instanceof Package;
        }

        return readsNoData(expr.op1()) && (expr.op2() == null || readsNoData(expr.op2())) &&
                (expr.op3() == null || readsNoData(expr.op3()));
    }

    private DivisorUtil()
    {}

    private static final BigInteger MINUS_ONE = BigInteger.ONE.negate();
}
