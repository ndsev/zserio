package zserio.extension.java;

import java.math.BigInteger;

import zserio.ast.AstNode;
import zserio.ast.BitmaskType;
import zserio.ast.BitmaskValue;
import zserio.ast.Constant;
import zserio.ast.EnumItem;
import zserio.ast.EnumType;
import zserio.ast.Expression;
import zserio.ast.Expression.ExpressionType;
import zserio.ast.Field;
import zserio.ast.Function;
import zserio.ast.Package;
import zserio.ast.Parameter;
import zserio.ast.Subtype;
import zserio.ast.ZserioType;
import zserio.extension.common.DefaultExpressionFormattingPolicy;
import zserio.extension.common.DivisorUtil;
import zserio.extension.common.StringEscapeConverter;
import zserio.extension.common.ZserioExtensionException;
import zserio.extension.java.symbols.JavaNativeSymbol;
import zserio.extension.java.types.JavaNativeType;

/**
 * Default expressions formatting policy for Java expressions.
 *
 * TODO Please note that literal formatters are duplicitly implemented by native types as well. The correct
 * solution would be to pass formatted type to Expression Formatter to be able to call literal formatters from
 * native types.
 */
public abstract class JavaDefaultExpressionFormattingPolicy extends DefaultExpressionFormattingPolicy
{
    public JavaDefaultExpressionFormattingPolicy(JavaNativeMapper javaNativeMapper)
    {
        this.javaNativeMapper = javaNativeMapper;
    }

    // atom expressions formatting

    @Override
    public String getDecimalLiteral(Expression expr, boolean isNegative)
    {
        String decLiteral = expr.getText();
        // special work around for INT64_MIN, this value is not mapped to BigInteger
        if (expr.needsBigInteger() && (!isNegative || !decLiteral.equals(DECIMAL_LITERAL_ABS_INT64_MIN)))
        {
            // special handling for uint64 type
            decLiteral = getBigIntegerLiteral(decLiteral);
        }
        else
        {
            // decimal literals in Java are the same but append "L" for long values
            decLiteral += getIntegerLiteralSuffix(new BigInteger(decLiteral), isNegative);
        }

        return decLiteral;
    }

    @Override
    public String getBinaryLiteral(Expression expr, boolean isNegative)
    {
        String binaryLiteral = expr.getText();
        if (!binaryLiteral.isEmpty())
        {
            if (expr.needsBigInteger())
            {
                // special handling for uint64 type
                binaryLiteral = getBigIntegerLiteral(binaryLiteral, 2);
            }
            else
            {
                // binary literals are in Java only from version 1.7 => use hexadecimal instead of it
                final BigInteger binaryInBigInteger = new BigInteger(binaryLiteral, 2);
                binaryLiteral = JAVA_HEXADECIMAL_LITERAL_PREFIX + binaryInBigInteger.toString(16);
            }
        }

        return binaryLiteral;
    }

    @Override
    public String getHexadecimalLiteral(Expression expr, boolean isNegative)
    {
        // hexadecimal literals in Java are the same (with prefix "0x") but append "L" for long values
        if (expr.needsBigInteger())
        {
            // special handling for uint64 type
            return getBigIntegerLiteral(expr.getText(), 16);
        }

        String hexLiteral = expr.getText();
        final BigInteger hexInBigInteger = new BigInteger(hexLiteral, 16);
        hexLiteral = JAVA_HEXADECIMAL_LITERAL_PREFIX + hexLiteral +
                getIntegerLiteralSuffix(hexInBigInteger, isNegative);

        return hexLiteral;
    }

    @Override
    public String getOctalLiteral(Expression expr, boolean isNegative)
    {
        // octal literals in Java are the same (with prefix '0')
        if (expr.needsBigInteger())
        {
            // special handling for uint64 type
            return getBigIntegerLiteral(expr.getText(), 8);
        }

        return JAVA_OCTAL_LITERAL_PREFIX + expr.getText();
    }

    @Override
    public String getFloatLiteral(Expression expr, boolean isNegative)
    {
        // float literals in Java are the same (with postfix "f")
        return expr.getText() + JAVA_FLOAT_LITERAL_SUFFIX;
    }

    @Override
    public String getDoubleLiteral(Expression expr, boolean isNegative)
    {
        // double literals in Java are the same (without postfix)
        return expr.getText();
    }

    @Override
    public String getBoolLiteral(Expression expr)
    {
        // bool literals in Java are the same
        return expr.getText();
    }

    @Override
    public String getStringLiteral(Expression expr)
    {
        // string literals in Java does not support hexadecimal escapes
        // and octal escapes in Java have at most three digits without '0' prefix
        return StringEscapeConverter.convertOctalEscapes(
                StringEscapeConverter.convertHexToUnicodeToEscapes(expr.getText()));
    }

    @Override
    public String getIndex(Expression expr)
    {
        return "index";
    }

    @Override
    public String getIdentifier(Expression expr, boolean isLastInDot, boolean isSetter)
            throws ZserioExtensionException
    {
        // check if casting to BigInteger is necessary
        final String symbol = expr.getText();
        final boolean isMostLeftId = expr.isMostLeftId();
        final StringBuilder result = new StringBuilder();
        final BigInteger exprUpperBound = expr.getIntegerUpperBound();
        final boolean isMappedToBigInteger =
                (exprUpperBound != null && exprUpperBound.compareTo(BigInteger.valueOf(Long.MAX_VALUE)) > 0);
        final boolean needsCastingToBigInteger = (!isMappedToBigInteger && expr.needsBigInteger());
        if (isMostLeftId && needsCastingToBigInteger)
            result.append(BIG_INTEGER + ".valueOf(");

        // ignore package identifiers, they will be a part of the following Zserio type
        final AstNode resolvedSymbol = expr.getExprSymbolObject();
        if (resolvedSymbol instanceof ZserioType)
        {
            formatTypeIdentifier(result, (ZserioType)resolvedSymbol);
        }
        else
        {
            if (!(resolvedSymbol instanceof Package))
                formatSymbolIdentifier(result, symbol, isMostLeftId, resolvedSymbol, expr.getExprZserioType(),
                        expr.getExprOwner(), isSetter);
        }

        // finish casting to BigInteger
        if (isLastInDot && needsCastingToBigInteger)
            result.append(")");

        return result.toString();
    }

    // unary expressions formatting

    @Override
    public UnaryExpressionFormatting getBigIntegerCastingToNative(Expression expr)
    {
        if (!expr.needsBigInteger())
            return super.getBigIntegerCastingToNative(expr);

        return new UnaryExpressionFormatting("(", ").longValue()");
    }

    @Override
    public UnaryExpressionFormatting getUnaryPlus(Expression expr)
    {
        if (!expr.needsBigInteger())
            return super.getUnaryPlus(expr);

        return new UnaryExpressionFormatting("");
    }

    @Override
    public UnaryExpressionFormatting getUnaryMinus(Expression expr)
    {
        if (!expr.needsBigInteger())
            return super.getUnaryMinus(expr);

        return new UnaryExpressionFormatting("", ".negate()");
    }

    @Override
    public UnaryExpressionFormatting getTilde(Expression expr)
    {
        if (!expr.needsBigInteger() && expr.getExprType() != Expression.ExpressionType.BITMASK)
            return super.getTilde(expr);

        return new UnaryExpressionFormatting("", ".not()");
    }

    // getBang() is ok from the base class

    // getLeftParenthesis() is ok from the base class

    @Override
    public UnaryExpressionFormatting getFunctionCall(Expression expr)
    {
        return new UnaryExpressionFormatting("", "()");
    }

    @Override
    public UnaryExpressionFormatting getLengthOf(Expression expr)
    {
        if (expr.op1().getExprType() == ExpressionType.STRING)
        {
            return new UnaryExpressionFormatting("zserio.runtime.BuiltInOperators.lengthOf(", ")");
        }
        else
        {
            return new UnaryExpressionFormatting("", ".length");
        }
    }

    @Override
    public UnaryExpressionFormatting getValueOf(Expression expr)
    {
        return new UnaryExpressionFormatting("", ".getValue()");
    }

    @Override
    public UnaryExpressionFormatting getNumBits(Expression expr)
    {
        return new UnaryExpressionFormatting("zserio.runtime.BuiltInOperators.numBits(", ")");
    }

    // binary expressions formatting

    // getComma() is ok from the base class

    // getLogicalOr() is ok from the base class

    // getLogicalAnd() is ok from the base class

    @Override
    public BinaryExpressionFormatting getOr(Expression expr)
    {
        if (!expr.needsBigInteger() && expr.getExprType() != Expression.ExpressionType.BITMASK)
            return super.getOr(expr);

        return new BinaryExpressionFormatting("", ".or(", ")");
    }

    @Override
    public BinaryExpressionFormatting getXor(Expression expr)
    {
        if (!expr.needsBigInteger() && expr.getExprType() != Expression.ExpressionType.BITMASK)
            return super.getXor(expr);

        return new BinaryExpressionFormatting("", ".xor(", ")");
    }

    @Override
    public BinaryExpressionFormatting getAnd(Expression expr)
    {
        if (!expr.needsBigInteger() && expr.getExprType() != Expression.ExpressionType.BITMASK)
            return super.getAnd(expr);

        return new BinaryExpressionFormatting("", ".and(", ")");
    }

    @Override
    public BinaryExpressionFormatting getEq(Expression expr)
    {
        if (expr.op1().getExprType() == Expression.ExpressionType.BITMASK)
            return new BinaryExpressionFormatting("", ".equals(", ")");

        if (!expr.needsBigInteger())
            return super.getEq(expr);

        return new BinaryExpressionFormatting("", ".compareTo(", ") == 0");
    }

    @Override
    public BinaryExpressionFormatting getNe(Expression expr)
    {
        if (expr.op1().getExprType() == Expression.ExpressionType.BITMASK)
            return new BinaryExpressionFormatting("!", ".equals(", ")");

        if (!expr.needsBigInteger())
            return super.getNe(expr);

        return new BinaryExpressionFormatting("", ".compareTo(", ") != 0");
    }

    @Override
    public BinaryExpressionFormatting getLt(Expression expr)
    {
        if (!expr.needsBigInteger())
            return super.getLt(expr);

        return new BinaryExpressionFormatting("", ".compareTo(", ") < 0");
    }

    @Override
    public BinaryExpressionFormatting getLe(Expression expr)
    {
        if (!expr.needsBigInteger())
            return super.getLe(expr);

        return new BinaryExpressionFormatting("", ".compareTo(", ") <= 0");
    }

    @Override
    public BinaryExpressionFormatting getGe(Expression expr)
    {
        if (!expr.needsBigInteger())
            return super.getGe(expr);

        return new BinaryExpressionFormatting("", ".compareTo(", ") >= 0");
    }

    @Override
    public BinaryExpressionFormatting getGt(Expression expr)
    {
        if (!expr.needsBigInteger())
            return super.getGt(expr);

        return new BinaryExpressionFormatting("", ".compareTo(", ") > 0");
    }

    @Override
    public BinaryExpressionFormatting getLeftShift(Expression expr)
    {
        if (!expr.needsBigInteger())
            return super.getLeftShift(expr);

        return new BinaryExpressionFormatting("", ".shiftLeft(", ")");
    }

    @Override
    public BinaryExpressionFormatting getRightShift(Expression expr)
    {
        if (!expr.needsBigInteger())
            return super.getRightShift(expr);

        return new BinaryExpressionFormatting("", ".shiftRight(", ")");
    }

    @Override
    public BinaryExpressionFormatting getPlus(Expression expr)
    {
        if (!expr.needsBigInteger())
            return super.getPlus(expr);

        return new BinaryExpressionFormatting("", ".add(", ")");
    }

    @Override
    public BinaryExpressionFormatting getMinus(Expression expr)
    {
        if (!expr.needsBigInteger())
            return super.getMinus(expr);

        return new BinaryExpressionFormatting("", ".subtract(", ")");
    }

    @Override
    public BinaryExpressionFormatting getMultiply(Expression expr)
    {
        if (!expr.needsBigInteger())
            return super.getMultiply(expr);

        return new BinaryExpressionFormatting("", ".multiply(", ")");
    }

    @Override
    public BinaryExpressionFormatting getDivide(Expression expr)
    {
        if (needsCheckedDivision(expr))
            return new BinaryExpressionFormatting(CHECKED_DIVISION + ".checkedDivide(", ", ", ")");

        if (!expr.needsBigInteger())
            return super.getDivide(expr);

        return new BinaryExpressionFormatting("", ".divide(", ")");
    }

    @Override
    public BinaryExpressionFormatting getModulo(Expression expr)
    {
        if (needsCheckedDivision(expr))
            return new BinaryExpressionFormatting(CHECKED_DIVISION + ".checkedModulo(", ", ", ")");

        if (!expr.needsBigInteger())
            return super.getModulo(expr);

        return new BinaryExpressionFormatting("", ".mod(", ")");
    }

    @Override
    public BinaryExpressionFormatting getArrayElement(Expression expr, boolean isSetter)
    {
        return new BinaryExpressionFormatting("", "[", (isSetter) ? "] = value" : "]");
    }

    @Override
    public BinaryExpressionFormatting getDot(Expression expr)
    {
        // ignore dots between package identifiers
        if (expr.op1().getExprZserioType() == null)
            return new BinaryExpressionFormatting("");

        // do special handling for enumeration items
        if (expr.op2().getExprSymbolObject() instanceof EnumItem)
            return new BinaryExpressionFormatting(getDotSeparatorForEnumItem());

        return new BinaryExpressionFormatting(".");
    }

    @Override
    public BinaryExpressionFormatting getIsSet(Expression expr)
    {
        return new BinaryExpressionFormatting("zserio.runtime.BuiltInOperators.isSet(", ", ", ")");
    }

    // ternary expressions formatting

    // getQuestionMark() is ok from the base class

    protected abstract String getIdentifierForTypeEnum(EnumType resolvedType, JavaNativeMapper javaNativeMapper)
            throws ZserioExtensionException;

    protected String getIdentifierForEnumItem(EnumItem enumItem)
    {
        return AccessorNameFormatter.getEnumeratorName(enumItem);
    }

    protected abstract String getDotSeparatorForEnumItem();
    protected abstract String getAccessPrefixForCompoundType(ZserioType owner);

    private void formatParameterAccessor(
            StringBuilder result, boolean isMostLeftId, Parameter param, ZserioType exprOwner)
    {
        if (isMostLeftId)
            result.append(getAccessPrefix(exprOwner));

        result.append(AccessorNameFormatter.getGetterName(param));
        result.append(JAVA_GETTER_FUNCTION_CALL);
    }

    private void formatFieldAccessor(
            StringBuilder result, boolean isMostLeftId, Field field, boolean isSetter, ZserioType exprOwner)
    {
        if (isMostLeftId)
            result.append(getAccessPrefix(exprOwner));

        if (isSetter)
        {
            result.append(AccessorNameFormatter.getSetterName(field));
            result.append(JAVA_SETTER_FUNCTION_CALL);
        }
        else
        {
            result.append(AccessorNameFormatter.getGetterName(field));
            result.append(JAVA_GETTER_FUNCTION_CALL);
        }
    }

    private void formatFunction(
            StringBuilder result, boolean isMostLeftId, Function function, ZserioType exprOwner)
    {
        if (isMostLeftId)
            result.append(getAccessPrefix(exprOwner));

        result.append(AccessorNameFormatter.getFunctionName(function));
    }

    private void formatTypeIdentifier(StringBuilder result, ZserioType resolvedType)
            throws ZserioExtensionException
    {
        // we need to resolve subtypes because Java does not support them
        final ZserioType baseType = (resolvedType instanceof Subtype)
                ? ((Subtype)resolvedType).getBaseTypeReference().getType()
                : resolvedType;
        if (baseType instanceof EnumType)
        {
            // [EnumType].ENUM_ITEM
            result.append(getIdentifierForTypeEnum((EnumType)baseType, javaNativeMapper));
        }
        else
        {
            final JavaNativeType javaType = javaNativeMapper.getJavaType(baseType);
            result.append(javaType.getFullName());
        }
    }

    private static boolean needsCheckedDivision(Expression expr)
    {
        // integer division and modulo by zero throw ArithmeticException in Java, so only an expression which
        // reads no data or a known divisor which is not zero keeps the plain operator, floating point division
        // is not checked
        if (expr.getExprType() != ExpressionType.INTEGER)
            return false;

        return !DivisorUtil.keepsPlainOperator(expr, false);
    }

    private String getAccessPrefix(ZserioType owner)
    {
        final String accessPrefix = getAccessPrefixForCompoundType(owner);

        return (accessPrefix.isEmpty()) ? accessPrefix : accessPrefix + ".";
    }

    private void formatSymbolIdentifier(StringBuilder result, String symbol, boolean isMostLeftId,
            AstNode resolvedSymbol, ZserioType exprType, ZserioType exprOwner, boolean isSetter)
            throws ZserioExtensionException
    {
        if (resolvedSymbol instanceof Parameter)
        {
            final Parameter param = (Parameter)resolvedSymbol;
            formatParameterAccessor(result, isMostLeftId, param, exprOwner);
        }
        else if (resolvedSymbol instanceof Field)
        {
            final Field field = (Field)resolvedSymbol;
            formatFieldAccessor(result, isMostLeftId, field, isSetter, exprOwner);
        }
        else if (resolvedSymbol instanceof EnumItem)
        {
            final EnumItem enumItem = (EnumItem)resolvedSymbol;
            formatEnumItem(result, isMostLeftId, enumItem, exprType);
        }
        else if (resolvedSymbol instanceof BitmaskValue)
        {
            final BitmaskValue bitmaskValue = (BitmaskValue)resolvedSymbol;
            formatBitmaskValue(result, isMostLeftId, bitmaskValue, exprType);
        }
        else if (resolvedSymbol instanceof Function)
        {
            final Function function = (Function)resolvedSymbol;
            formatFunction(result, isMostLeftId, function, exprOwner);
        }
        else if (resolvedSymbol instanceof Constant)
        {
            final Constant constant = (Constant)resolvedSymbol;
            formatConstant(result, constant);
        }
        else
        {
            // this could happen for "explicit identifier" expressions
            result.append(symbol);
        }
    }

    private void formatEnumItem(StringBuilder result, boolean isMostLeftId, EnumItem enumItem,
            ZserioType exprType) throws ZserioExtensionException
    {
        // emit whole name if this is the first symbol in dot subtree, otherwise emit only enum item name
        if (isMostLeftId && exprType instanceof EnumType)
        {
            final String identifier = getIdentifierForTypeEnum((EnumType)exprType, javaNativeMapper);
            if (!identifier.isEmpty())
            {
                result.append(identifier);
                result.append(".");
            }
        }

        result.append(getIdentifierForEnumItem(enumItem));
    }

    private void formatBitmaskValue(StringBuilder result, boolean isMostLeftId, BitmaskValue bitmaskValue,
            ZserioType exprType) throws ZserioExtensionException
    {
        // emit whole name if this is the first symbol in dot subtree, otherwise emit only bitmask name
        if (isMostLeftId && exprType instanceof BitmaskType)
        {
            final JavaNativeType nativeBitmaskType = javaNativeMapper.getJavaType((BitmaskType)exprType);
            result.append(nativeBitmaskType.getFullName());
            result.append(".");
        }

        result.append("Values.");
        result.append(bitmaskValue.getName());
    }

    private void formatConstant(StringBuilder result, Constant constant) throws ZserioExtensionException
    {
        JavaNativeSymbol nativeSymbol = javaNativeMapper.getJavaSymbol(constant);
        result.append(nativeSymbol.getFullName());
    }

    private String getIntegerLiteralSuffix(BigInteger literalValue, boolean isNegative)
    {
        final long maxAbsIntValue = (isNegative) ? -(long)Integer.MIN_VALUE : (long)Integer.MAX_VALUE;

        return (literalValue.compareTo(BigInteger.valueOf(maxAbsIntValue)) > 0) ? JAVA_LONG_LITERAL_SUFFIX : "";
    }

    private String getBigIntegerLiteral(String value)
    {
        return getPreformattedBigIntegerValue(value) + ")";
    }

    private String getBigIntegerLiteral(String value, int radix)
    {
        return getPreformattedBigIntegerValue(value) + ", " + radix + ")";
    }

    private String getPreformattedBigIntegerValue(String value)
    {
        return "new " + BIG_INTEGER + "(\"" + value + "\"";
    }

    private final static String JAVA_GETTER_FUNCTION_CALL = "()";
    private final static String JAVA_SETTER_FUNCTION_CALL = "(value)";

    private final static String JAVA_LONG_LITERAL_SUFFIX = "L";
    private final static String JAVA_HEXADECIMAL_LITERAL_PREFIX = "0x";
    private final static String JAVA_OCTAL_LITERAL_PREFIX = "0";
    private final static String JAVA_FLOAT_LITERAL_SUFFIX = "f";

    private final static String DECIMAL_LITERAL_ABS_INT64_MIN = "9223372036854775808";
    private final static String BIG_INTEGER = "java.math.BigInteger";
    private final static String CHECKED_DIVISION = "zserio.runtime.CheckedDivision";

    private final JavaNativeMapper javaNativeMapper;
}
