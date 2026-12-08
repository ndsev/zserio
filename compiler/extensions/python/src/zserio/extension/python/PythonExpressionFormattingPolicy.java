package zserio.extension.python;

import zserio.antlr.ZserioParser;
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
import zserio.ast.ZserioType;
import zserio.extension.common.DefaultExpressionFormattingPolicy;
import zserio.extension.common.DivisorUtil;
import zserio.extension.common.ExpressionFormattingPolicy;
import zserio.extension.common.StringEscapeConverter;
import zserio.extension.common.ZserioExtensionException;
import zserio.extension.python.symbols.PythonNativeSymbol;
import zserio.extension.python.types.PythonNativeType;

/**
 * Expression formatting policy for Python generator.
 *
 * The class formats expressions for Python generator.
 */
class PythonExpressionFormattingPolicy implements ExpressionFormattingPolicy
{
    public PythonExpressionFormattingPolicy(TemplateDataContext context, ImportCollector importCollector)
    {
        this(context, importCollector, PYTHON_SELF_PREFIX);
    }

    public PythonExpressionFormattingPolicy(
            TemplateDataContext context, ImportCollector importCollector, String accessPrefix)
    {
        this.context = context;
        this.importCollector = importCollector;
        this.accessPrefix = accessPrefix;
    }

    @Override
    public FormattingConfig getConfig()
    {
        return new DefaultExpressionFormattingPolicy.DefaultFormattingConfig();
    }

    // atom expressions formatting

    @Override
    public String getDecimalLiteral(Expression expr, boolean isNegative)
    {
        // decimal literals in Python are the same
        return expr.getText();
    }

    @Override
    public String getBinaryLiteral(Expression expr, boolean isNegative)
    {
        // binary literals in Python are the same (with prefix "0b")
        return PYTHON_BINARY_LITERAL_PREFIX + expr.getText();
    }

    @Override
    public String getHexadecimalLiteral(Expression expr, boolean isNegative)
    {
        // hexadecimal literals in Python are the same (with prefix "0x")
        return PYTHON_HEXADECIMAL_LITERAL_PREFIX + expr.getText();
    }

    @Override
    public String getOctalLiteral(Expression expr, boolean isNegative)
    {
        // octal literals in Python are the same (with prefix "0o")
        return PYTHON_OCTAL_LITERAL_PREFIX + expr.getText();
    }

    @Override
    public String getFloatLiteral(Expression expr, boolean isNegative)
    {
        // Python doesn't have float literals, use double
        return getDoubleLiteral(expr, isNegative);
    }

    @Override
    public String getDoubleLiteral(Expression expr, boolean isNegative)
    {
        // double literals in Python are the same (no suffix)
        return expr.getText();
    }

    @Override
    public String getBoolLiteral(Expression expr)
    {
        final String boolLiteral = expr.getText();
        return PythonLiteralFormatter.formatBooleanLiteral(boolLiteral.equals("true"));
    }

    @Override
    public String getStringLiteral(Expression expr)
    {
        // string literals supports both unicode ('\u0000') and hexadecimal ('\x42') escapes
        // but octal escapes in Python have at most three digits without '0' prefix
        return StringEscapeConverter.convertOctalEscapes(expr.getText());
    }

    @Override
    public String getIndex(Expression expr)
    {
        return "zserio_index";
    }

    @Override
    public String getIdentifier(Expression expr, boolean isLastInDot, boolean isSetter)
            throws ZserioExtensionException
    {
        final StringBuilder result = new StringBuilder();
        final String symbol = expr.getText();
        final Object resolvedSymbol = expr.getExprSymbolObject();
        if (resolvedSymbol instanceof ZserioType)
        {
            // package identifiers are part of this Zserio type
            formatTypeIdentifier(result, (ZserioType)resolvedSymbol);
        }
        else if (!(resolvedSymbol instanceof Package))
        {
            formatSymbolIdentifier(
                    result, symbol, expr.isMostLeftId(), resolvedSymbol, expr.getExprZserioType(), isSetter);
        }

        return result.toString();
    }

    // unary expressions formatting

    @Override
    public UnaryExpressionFormatting getBigIntegerCastingToNative(Expression expr)
    {
        return new UnaryExpressionFormatting("");
    }

    @Override
    public UnaryExpressionFormatting getUnaryPlus(Expression expr)
    {
        return new UnaryExpressionFormatting("+");
    }

    @Override
    public UnaryExpressionFormatting getUnaryMinus(Expression expr)
    {
        return new UnaryExpressionFormatting("-");
    }

    @Override
    public UnaryExpressionFormatting getTilde(Expression expr)
    {
        return new UnaryExpressionFormatting("~");
    }

    @Override
    public UnaryExpressionFormatting getBang(Expression expr)
    {
        return new UnaryExpressionFormatting("not ");
    }

    @Override
    public UnaryExpressionFormatting getLeftParenthesis(Expression expr)
    {
        return new UnaryExpressionFormatting("(", ")");
    }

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
            importCollector.importPackage("zserio");
            return new UnaryExpressionFormatting("zserio.builtin.lengthof_string(", ")");
        }
        else
        {
            return new UnaryExpressionFormatting("len(", ")");
        }
    }

    @Override
    public UnaryExpressionFormatting getValueOf(Expression expr) throws ZserioExtensionException
    {
        if (expr.op1().getExprType() == Expression.ExpressionType.ENUM)
        {
            return new UnaryExpressionFormatting("", ".value");
        }
        else if (expr.op1().getExprType() == Expression.ExpressionType.BITMASK)
        {
            // TODO[Mi-L@]: Use parentheses only when needed (i.e when applied on another expression)
            return new UnaryExpressionFormatting("(", ").value");
        }
        else
        {
            throw new ZserioExtensionException("Unexpected expression in valueof operator!");
        }
    }

    @Override
    public UnaryExpressionFormatting getNumBits(Expression expr)
    {
        importCollector.importPackage("zserio");
        return new UnaryExpressionFormatting("zserio.builtin.numbits(", ")");
    }

    // binary expressions formatting

    @Override
    public BinaryExpressionFormatting getComma(Expression expr)
    {
        return new BinaryExpressionFormatting(", ");
    }

    @Override
    public BinaryExpressionFormatting getLogicalOr(Expression expr)
    {
        return new BinaryExpressionFormatting(" or ");
    }

    @Override
    public BinaryExpressionFormatting getLogicalAnd(Expression expr)
    {
        return new BinaryExpressionFormatting(" and ");
    }

    @Override
    public BinaryExpressionFormatting getOr(Expression expr)
    {
        return new BinaryExpressionFormatting(" | ");
    }

    @Override
    public BinaryExpressionFormatting getXor(Expression expr)
    {
        return new BinaryExpressionFormatting(" ^ ");
    }

    @Override
    public BinaryExpressionFormatting getAnd(Expression expr)
    {
        return new BinaryExpressionFormatting(" & ");
    }

    @Override
    public BinaryExpressionFormatting getEq(Expression expr)
    {
        return new BinaryExpressionFormatting(" == ");
    }

    @Override
    public BinaryExpressionFormatting getNe(Expression expr)
    {
        return new BinaryExpressionFormatting(" != ");
    }

    @Override
    public BinaryExpressionFormatting getLt(Expression expr)
    {
        return new BinaryExpressionFormatting(" < ");
    }

    @Override
    public BinaryExpressionFormatting getLe(Expression expr)
    {
        return new BinaryExpressionFormatting(" <= ");
    }

    @Override
    public BinaryExpressionFormatting getGe(Expression expr)
    {
        return new BinaryExpressionFormatting(" >= ");
    }

    @Override
    public BinaryExpressionFormatting getGt(Expression expr)
    {
        return new BinaryExpressionFormatting(" > ");
    }

    @Override
    public BinaryExpressionFormatting getLeftShift(Expression expr)
    {
        return new BinaryExpressionFormatting(" << ");
    }

    @Override
    public BinaryExpressionFormatting getRightShift(Expression expr)
    {
        return new BinaryExpressionFormatting(" >> ");
    }

    @Override
    public BinaryExpressionFormatting getPlus(Expression expr)
    {
        return new BinaryExpressionFormatting(" + ");
    }

    @Override
    public BinaryExpressionFormatting getMinus(Expression expr)
    {
        return new BinaryExpressionFormatting(" - ");
    }

    @Override
    public BinaryExpressionFormatting getMultiply(Expression expr)
    {
        return new BinaryExpressionFormatting(" * ");
    }

    @Override
    public BinaryExpressionFormatting getDivide(Expression expr)
    {
        // simulate behavior from other languages (#718)
        // don't use // division as it is incompatible with other languages (#152)
        final boolean isInteger = expr.getExprType() == Expression.ExpressionType.INTEGER;
        if (needsCheckedDivision(expr))
        {
            importCollector.importPackage("zserio");
            if (isInteger)
                return new BinaryExpressionFormatting("(int)(" + PYTHON_CHECKED_DIVIDE, ", ", "))");
            else
                return new BinaryExpressionFormatting(PYTHON_CHECKED_DIVIDE, ", ", ")");
        }

        if (isInteger)
            return new BinaryExpressionFormatting("(int)(", " / ", ")");
        else
            return new BinaryExpressionFormatting(" / ");
    }

    @Override
    public BinaryExpressionFormatting getModulo(Expression expr)
    {
        if (needsCheckedDivision(expr))
        {
            importCollector.importPackage("zserio");
            return new BinaryExpressionFormatting(PYTHON_CHECKED_MODULO, ", ", ")");
        }

        return new BinaryExpressionFormatting(" % ");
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

        return new BinaryExpressionFormatting(".");
    }

    @Override
    public BinaryExpressionFormatting getIsSet(Expression expr)
    {
        importCollector.importPackage("zserio");
        return new BinaryExpressionFormatting("zserio.builtin.isset(", ", ", ")");
    }

    // ternary expressions formatting

    @Override
    public TernaryExpressionFormatting getQuestionMark(Expression expr)
    {
        return new TernaryExpressionFormattingPython(expr, "(", ") if (", ") else (", ")");
    }

    protected String getAccessPrefix()
    {
        return accessPrefix;
    }

    protected void formatFieldAccessor(
            StringBuilder result, boolean isMostLeftId, Field field, boolean isSetter)
    {
        if (isMostLeftId)
            result.append(getAccessPrefix());

        if (isSetter)
        {
            result.append(AccessorNameFormatter.getPropertyName(field));
            result.append(PYTHON_PROPERTY_ASSIGNMENT);
        }
        else
        {
            result.append(AccessorNameFormatter.getPropertyName(field));
        }
    }

    protected void formatParameterAccessor(StringBuilder result, boolean isMostLeftId, Parameter param)
    {
        if (isMostLeftId)
            result.append(getAccessPrefix());

        result.append(AccessorNameFormatter.getPropertyName(param));
    }

    private static boolean needsCheckedDivision(Expression expr)
    {
        // integer and floating point division and modulo by zero raise ZeroDivisionError in Python, so only
        // an expression which reads no data, a known divisor or a floating point literal divisor which is not
        // zero keeps the plain operator
        final Expression divisorExpr = expr.op2();
        if (DivisorUtil.keepsPlainOperator(expr, false))
            return false;

        return !isNonZeroFloatLiteral(divisorExpr);
    }

    private static boolean isNonZeroFloatLiteral(Expression expr)
    {
        if (expr.getType() != ZserioParser.FLOAT_LITERAL && expr.getType() != ZserioParser.DOUBLE_LITERAL)
            return false;

        try
        {
            // Java accepts the float suffix of zserio float literals
            return Double.parseDouble(expr.getText()) != 0.0;
        }
        catch (NumberFormatException exception)
        {
            return false;
        }
    }

    private void formatEnumItem(StringBuilder result, boolean isMostLeftId, EnumItem enumItem,
            ZserioType exprType) throws ZserioExtensionException
    {
        // emit whole name if this is the first symbol in dot subtree, otherwise emit only enum short name
        if (isMostLeftId && exprType instanceof EnumType)
        {
            final EnumType enumType = (EnumType)exprType;
            final PythonNativeType nativeEnumType = context.getPythonNativeMapper().getPythonType(enumType);
            importCollector.importType(nativeEnumType);
            result.append(PythonFullNameFormatter.getFullName(nativeEnumType));
            result.append(".");
        }
        result.append(PythonSymbolConverter.enumItemToSymbol(enumItem.getName(), enumItem.isRemoved()));
    }

    private void formatBitmaskValue(StringBuilder result, boolean isMostLeftId, BitmaskValue bitmaskValue,
            ZserioType exprType) throws ZserioExtensionException
    {
        // emit whole name if this is the first symbol in dot subtree, otherwise emit only bitmask name
        if (isMostLeftId && exprType instanceof BitmaskType)
        {
            final BitmaskType bitmaskType = (BitmaskType)exprType;
            final PythonNativeType nativeBitmaskType =
                    context.getPythonNativeMapper().getPythonType(bitmaskType);
            importCollector.importType(nativeBitmaskType);
            result.append(PythonFullNameFormatter.getFullName(nativeBitmaskType));
            result.append(".");
        }
        result.append("Values.");
        result.append(PythonSymbolConverter.bitmaskValueToSymbol(bitmaskValue.getName()));
    }

    private void formatTypeIdentifier(StringBuilder result, ZserioType resolvedType)
            throws ZserioExtensionException
    {
        final PythonNativeType resolvedNativeType = context.getPythonNativeMapper().getPythonType(resolvedType);
        importCollector.importType(resolvedNativeType);
        result.append(PythonFullNameFormatter.getFullName(resolvedNativeType));
    }

    private void formatSymbolIdentifier(StringBuilder result, String symbol, boolean isMostLeftId,
            Object resolvedSymbol, ZserioType exprType, boolean isSetter) throws ZserioExtensionException
    {
        if (resolvedSymbol instanceof Parameter)
        {
            // [Parameter]
            final Parameter param = (Parameter)resolvedSymbol;
            formatParameterAccessor(result, isMostLeftId, param);
        }
        else if (resolvedSymbol instanceof Field)
        {
            // [Field]
            final Field field = (Field)resolvedSymbol;
            formatFieldAccessor(result, isMostLeftId, field, isSetter);
        }
        else if (resolvedSymbol instanceof EnumItem)
        {
            // EnumType.[ENUM_ITEM]
            final EnumItem enumItem = (EnumItem)resolvedSymbol;
            formatEnumItem(result, isMostLeftId, enumItem, exprType);
        }
        else if (resolvedSymbol instanceof BitmaskValue)
        {
            // BitmaskType.[BITMASK_VALUE]
            final BitmaskValue bitmaskValue = (BitmaskValue)resolvedSymbol;
            formatBitmaskValue(result, isMostLeftId, bitmaskValue, exprType);
        }
        else if (resolvedSymbol instanceof Function)
        {
            // [functionCall]()
            final Function function = (Function)resolvedSymbol;
            if (isMostLeftId)
                result.append(getAccessPrefix());
            result.append(AccessorNameFormatter.getFunctionName(function));
        }
        else if (resolvedSymbol instanceof Constant)
        {
            final Constant constant = (Constant)resolvedSymbol;
            formatConstant(result, constant);
        }
        else
        {
            // this could happen for "explicit identifier" expressions
            result.append(PythonSymbolConverter.toLowerSnakeCase(symbol));
        }
    }

    private void formatConstant(StringBuilder result, Constant constant) throws ZserioExtensionException
    {
        final PythonNativeSymbol nativeSymbol = context.getPythonNativeMapper().getPythonSymbol(constant);
        result.append(PythonFullNameFormatter.getFullName(nativeSymbol));
        importCollector.importSymbol(nativeSymbol);
    }

    private static final class TernaryExpressionFormattingPython extends TernaryExpressionFormatting
    {
        public TernaryExpressionFormattingPython(Expression expression, String beforeOperand1,
                String afterOperand1, String afterOperand2, String afterOperand3)
        {
            super(expression, beforeOperand1, afterOperand1, afterOperand2, afterOperand3);
        }

        @Override
        public Expression getOperand1()
        {
            return super.getOperand2();
        }

        @Override
        public Expression getOperand2()
        {
            return super.getOperand1();
        }
    }

    private final TemplateDataContext context;
    private final ImportCollector importCollector;
    private final String accessPrefix;

    private static final String PYTHON_BINARY_LITERAL_PREFIX = "0b";
    private static final String PYTHON_HEXADECIMAL_LITERAL_PREFIX = "0x";
    private static final String PYTHON_OCTAL_LITERAL_PREFIX = "0o";

    private static final String PYTHON_PROPERTY_ASSIGNMENT = " = value";

    private static final String PYTHON_SELF_PREFIX = "self.";

    private static final String PYTHON_CHECKED_DIVIDE = "zserio.checkeddivision.checked_divide(";
    private static final String PYTHON_CHECKED_MODULO = "zserio.checkeddivision.checked_modulo(";
}
