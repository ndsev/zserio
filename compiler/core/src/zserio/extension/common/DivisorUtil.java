package zserio.extension.common;

import java.math.BigInteger;
import java.util.HashSet;
import java.util.Set;

import zserio.antlr.ZserioParser;
import zserio.ast.AstNode;
import zserio.ast.BitmaskValue;
import zserio.ast.Constant;
import zserio.ast.EnumItem;
import zserio.ast.Expression;
import zserio.ast.Package;
import zserio.ast.ZserioType;

/**
 * Decides whether a division or modulo keeps the plain operator, for the generators which check the divisors
 * read from the data.
 *
 * The decision uses no bounds which the compiler calculates for expressions, because these are calculated
 * without the wrap around of the native types and are not exact for every operator.
 *
 * This is currently used for C++, Java and Python extensions.
 */
public final class DivisorUtil
{
    /**
     * Checks whether a division or modulo keeps the plain operator.
     *
     * It keeps the plain operator when
     * <ul>
     * <li>neither operand reads data, so the whole expression stays a constant expression, or</li>
     * <li>the divisor is a single literal, a single constant whose definition is a single literal or such
     *     a constant, or valueof of a single enumeration item or bitmask value, and its value is neither zero
     *     nor, optionally, minus one.</li>
     * </ul>
     * A constant defined by any other expression does not count, because the generated code evaluates its
     * definition in the arithmetic of the target language, which can differ from the value of the compiler.
     * Every other division or modulo needs the checked call. An operand reads data when it contains a field,
     * a parameter, a function call or the array index.
     *
     * @param expr                 Division or modulo expression.
     * @param minusOneNeedsCheck   True when a divisor of minus one needs the checked call.
     *
     * @return True when the division or modulo keeps the plain operator.
     */
    public static boolean keepsPlainOperator(Expression expr, boolean minusOneNeedsCheck)
    {
        final Expression dividend = expr.op1();
        final Expression divisor = expr.op2();
        if (!readsData(dividend) && !readsData(divisor))
            return true;

        if (!isLiteral(divisor) && !isNamedValue(divisor))
            return false;

        final BigInteger value = divisor.getIntegerValue();

        return value != null && value.signum() != 0 && !(minusOneNeedsCheck && value.equals(MINUS_ONE));
    }

    /**
     * Checks whether an expression reads data, so it contains a field, a parameter, a function call or the
     * array index. Known values of the expression are not used.
     *
     * @param expr Expression to check.
     *
     * @return True when the expression reads data.
     */
    public static boolean readsData(Expression expr)
    {
        if (expr.op1() == null)
        {
            if (expr.getType() == ZserioParser.INDEX)
                return true;

            if (expr.getType() != ZserioParser.ID)
                return false; // literal

            final AstNode symbol = expr.getExprSymbolObject();

            return !(symbol instanceof Constant || symbol instanceof EnumItem ||
                    symbol instanceof BitmaskValue || symbol instanceof ZserioType ||
                    symbol instanceof Package);
        }

        return readsData(expr.op1()) || (expr.op2() != null && readsData(expr.op2())) ||
                (expr.op3() != null && readsData(expr.op3()));
    }

    private static boolean isLiteral(Expression expr)
    {
        switch (expr.getType())
        {
        case ZserioParser.DECIMAL_LITERAL:
        case ZserioParser.HEXADECIMAL_LITERAL:
        case ZserioParser.BINARY_LITERAL:
        case ZserioParser.OCTAL_LITERAL:
            return true;

        default:
            return false;
        }
    }

    private static boolean isNamedValue(Expression expr)
    {
        // an enumeration item or a bitmask value is an integer only through valueof
        final Expression named = (expr.getType() == ZserioParser.VALUEOF) ? expr.op1() : expr;
        final AstNode symbol = getNamedSymbol(named);
        if (expr.getType() == ZserioParser.VALUEOF)
            return symbol instanceof EnumItem || symbol instanceof BitmaskValue;

        return symbol instanceof Constant && isDefinedByLiteral((Constant)symbol);
    }

    private static boolean isDefinedByLiteral(Constant constant)
    {
        // a constant whose definition is a single literal, directly or through other such constants
        final Set<Constant> visitedConstants = new HashSet<Constant>();
        Constant currentConstant = constant;
        while (visitedConstants.add(currentConstant))
        {
            final Expression valueExpression = currentConstant.getValueExpression();
            if (isLiteral(valueExpression))
                return true;

            final AstNode symbol = getNamedSymbol(valueExpression);
            if (!(symbol instanceof Constant))
                return false;

            currentConstant = (Constant)symbol;
        }

        return false;
    }

    private static AstNode getNamedSymbol(Expression expr)
    {
        // a name is an identifier, or a dot expression whose left part is a package or a type
        if (expr.getType() == ZserioParser.ID)
            return expr.getExprSymbolObject();

        if (expr.getType() == ZserioParser.DOT && !readsData(expr.op1()) &&
                expr.op2().getType() == ZserioParser.ID)
            return expr.op2().getExprSymbolObject();

        return null;
    }

    private DivisorUtil()
    {}

    private static final BigInteger MINUS_ONE = BigInteger.ONE.negate();
}
