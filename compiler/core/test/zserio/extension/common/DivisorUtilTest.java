package zserio.extension.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.tree.ParseTree;
import org.apache.commons.cli.ParseException;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import zserio.antlr.ZserioLexer;
import zserio.antlr.ZserioParser;
import zserio.ast.ArrayInstantiation;
import zserio.ast.Expression;
import zserio.ast.Field;
import zserio.ast.Function;
import zserio.ast.ParameterizedTypeInstantiation;
import zserio.ast.Root;
import zserio.ast.TypeInstantiation;
import zserio.ast.ZserioAstBuilder;
import zserio.ast.ZserioAstChecker;
import zserio.ast.ZserioAstEvaluator;
import zserio.ast.ZserioAstImporter;
import zserio.ast.ZserioAstScopeSetter;
import zserio.ast.ZserioAstSymbolResolver;
import zserio.ast.ZserioAstTemplator;
import zserio.ast.ZserioAstTypeResolver;
import zserio.ast.ZserioAstWalker;
import zserio.ast.ZserioParseTreeChecker;
import zserio.tools.InputFileManager;
import zserio.tools.TestInputFiles;
import zserio.tools.WarningsConfig;

public class DivisorUtilTest
{
    @BeforeAll
    public static void parseSchema() throws IOException, ParseException
    {
        // the parse tree checker reads the source file again
        final Path schemaDirectory = Files.createTempDirectory("divisor_util_test");
        final Path schemaFile = schemaDirectory.resolve("divisions.zs");
        Files.write(schemaFile, SCHEMA.getBytes(StandardCharsets.UTF_8));

        final WarningsConfig warningsConfig = new WarningsConfig();
        final ZserioLexer lexer = new ZserioLexer(CharStreams.fromPath(schemaFile, StandardCharsets.UTF_8));
        final CommonTokenStream tokenStream = new CommonTokenStream(lexer);
        final ZserioParser parser = new ZserioParser(tokenStream);
        final ParseTree tree = parser.packageDeclaration();
        new ZserioParseTreeChecker(warningsConfig, false).visit(tree);

        final InputFileManager inputFileManager =
                TestInputFiles.createInputFileManager(schemaDirectory.toString(), "divisions.zs");
        final ZserioAstBuilder astBuilder =
                new ZserioAstBuilder(new ArrayList<String>(), "divisions.zs", inputFileManager, warningsConfig);
        astBuilder.visit(tree, tokenStream);
        final Root root = astBuilder.getAst();

        root.accept(new ZserioAstImporter(warningsConfig));
        final ZserioAstTypeResolver typeResolver = new ZserioAstTypeResolver();
        root.accept(typeResolver);
        root.accept(new ZserioAstTemplator(typeResolver, warningsConfig));
        root.accept(new ZserioAstScopeSetter());
        root.accept(new ZserioAstSymbolResolver(warningsConfig));
        root.accept(new ZserioAstEvaluator());
        root.accept(new ZserioAstChecker(warningsConfig, false));

        Files.delete(schemaFile);
        Files.delete(schemaDirectory);

        root.accept(new ZserioAstWalker() {
            @Override
            public void visitFunction(Function function)
            {
                FUNCTIONS.put(function.getName(), function.getResultExpression());
            }

            @Override
            public void visitField(Field field)
            {
                final TypeInstantiation fieldTypeInstantiation = field.getTypeInstantiation();
                final TypeInstantiation typeInstantiation =
                        (fieldTypeInstantiation instanceof ArrayInstantiation)
                        ? ((ArrayInstantiation)fieldTypeInstantiation).getElementTypeInstantiation()
                        : fieldTypeInstantiation;
                if (typeInstantiation instanceof ParameterizedTypeInstantiation)
                {
                    final ParameterizedTypeInstantiation instantiation =
                            (ParameterizedTypeInstantiation)typeInstantiation;
                    FUNCTIONS.put(field.getName(), instantiation.getTypeArguments().get(0));
                }
            }
        });
    }

    @Test
    public void literal()
    {
        assertPlain("byLiteral");
        assertPlain("byHexadecimalLiteral");
    }

    @Test
    public void constant()
    {
        assertPlain("byConstant");
        assertPlain("byQualifiedConstant");
    }

    @Test
    public void parenthesizedLiteral()
    {
        assertChecked("byParenthesizedLiteral");
        assertChecked("byParenthesizedConstant");
    }

    @Test
    public void enumItemAndBitmaskValue()
    {
        assertPlain("byEnumItem");
        assertPlain("byBitmaskValue");
    }

    @Test
    public void minusOne()
    {
        // minus one is a negation of a literal, so its constant is not defined by a single literal
        assertChecked("byMinusOneConstant");

        // an enumeration item of minus one keeps the plain operator only where minus one needs no check
        final Expression division = getDivision("byMinusOneEnumItem");
        assertFalse(DivisorUtil.keepsPlainOperator(division, true));
        assertTrue(DivisorUtil.keepsPlainOperator(division, false));
    }

    @Test
    public void constantDefinedByConstant()
    {
        assertPlain("byAliasConstant");
        assertPlain("byAliasOfAliasConstant");
    }

    @Test
    public void constantDefinedByCompositeExpression()
    {
        assertNotNull(getDivision("byCompositeConstant").op2().getIntegerValue());
        assertChecked("byCompositeConstant");
        assertChecked("byAliasOfCompositeConstant");
    }

    @Test
    public void constantNotFolded()
    {
        assertNull(getDivision("byUnfoldedConstant").op2().getIntegerValue());
        assertChecked("byUnfoldedConstant");
    }

    @Test
    public void constantOfSubtype()
    {
        assertPlain("bySubtypeConstant");
    }

    @Test
    public void explicitSqlIdentifier()
    {
        final Expression explicitArgument = FUNCTIONS.get("explicitElement");
        assertNotNull(explicitArgument);
        assertEquals(ZserioParser.ID, explicitArgument.getType());
        assertTrue(DivisorUtil.readsData(explicitArgument));
    }

    @Test
    public void zero()
    {
        assertChecked("byZeroConstant");
    }

    @Test
    public void negated()
    {
        assertChecked("byNegatedLiteral");
        assertChecked("byNegatedConstant");
    }

    @Test
    public void shifted()
    {
        assertChecked("byShiftedConstant");
    }

    @Test
    public void conditionalBetweenConstants()
    {
        assertChecked("byConstantConditional");
    }

    @Test
    public void conditionalWithFieldCondition()
    {
        assertChecked("byFieldConditional");
    }

    @Test
    public void field()
    {
        assertChecked("byField");
        assertChecked("moduloByField");
    }

    @Test
    public void parameter()
    {
        assertChecked("byParameter");
    }

    @Test
    public void functionCall()
    {
        assertChecked("byFunctionCall");
    }

    @Test
    public void lengthof()
    {
        // the length of a fixed array is known, but it reads a field
        assertNotNull(getDivision("byLengthof").op2().getIntegerValue());
        assertChecked("byLengthof");
    }

    @Test
    public void numbits()
    {
        // the value is known and reads no data, but the divisor is no single literal or name
        assertNotNull(getDivision("byNumbits").op2().getIntegerValue());
        assertChecked("byNumbits");
    }

    @Test
    public void arrayIndex()
    {
        assertChecked("elements");
    }

    @Test
    public void noOperandReadsData()
    {
        assertPlain("constantByConstantConditional");
        assertPlain("constantByMinusOne");
        assertPlain("constantByShiftedConstant");
    }

    @Test
    public void readsData()
    {
        assertFalse(DivisorUtil.readsData(getDivision("byConstantConditional").op2()));
        assertFalse(DivisorUtil.readsData(getDivision("byNumbits").op2()));
        assertTrue(DivisorUtil.readsData(getDivision("byFieldConditional").op2()));
        assertTrue(DivisorUtil.readsData(getDivision("byLengthof").op2()));
        assertTrue(DivisorUtil.readsData(getDivision("byFunctionCall").op2()));
        assertTrue(DivisorUtil.readsData(getDivision("byParameter").op2()));
        assertTrue(DivisorUtil.readsData(getDivision("elements").op2()));
    }

    private static Expression getDivision(String name)
    {
        final Expression division = FUNCTIONS.get(name);
        assertNotNull(division, name);
        assertTrue(
                division.getType() == ZserioParser.DIVIDE || division.getType() == ZserioParser.MODULO, name);

        return division;
    }

    private static void assertPlain(String name)
    {
        final Expression division = getDivision(name);
        assertEquals(true, DivisorUtil.keepsPlainOperator(division, true), name);
        assertEquals(true, DivisorUtil.keepsPlainOperator(division, false), name);
    }

    private static void assertChecked(String name)
    {
        final Expression division = getDivision(name);
        assertEquals(false, DivisorUtil.keepsPlainOperator(division, true), name);
        assertEquals(false, DivisorUtil.keepsPlainOperator(division, false), name);
    }

    private static final Map<String, Expression> FUNCTIONS = new HashMap<String, Expression>();

    private static final String SCHEMA = "package divisions;\n"
            + "const int32 DIVISOR = 4;\n"
            + "const int32 MINUS_ONE = -1;\n"
            + "const int32 ZERO = 0;\n"
            + "const bool FLAG = true;\n"
            + "const int32 ALIAS_DIVISOR = DIVISOR;\n"
            + "const int32 ALIAS_OF_ALIAS_DIVISOR = ALIAS_DIVISOR;\n"
            + "const int32 COMPOSITE_DIVISOR = DIVISOR * 2;\n"
            + "const int32 ALIAS_OF_COMPOSITE_DIVISOR = COMPOSITE_DIVISOR;\n"
            + "const int32 UNFOLDED_DIVISOR = FLAG ? 2 : 4;\n"
            + "const int32 PARENTHESIZED_DIVISOR = (4);\n"
            + "enum int8 Sign { MINUS = -1, PLUS = 1 };\n"

            + "subtype int32 DivisorType;\n"
            + "const DivisorType SUBTYPE_DIVISOR = 4;\n"
            + "enum uint8 Kind { SMALL = 2, LARGE = 5 };\n"
            + "bitmask uint8 Flags { LOW, HIGH };\n"
            + "struct Element(int32 quotient) { int32 value; };\n"
            + "sql_table ExplicitTable { int32 quotient; Element(explicit quotient) explicitElement; };\n"
            + "struct Divisions(int32 parameter)\n"
            + "{\n"
            + "    int32 value;\n"
            + "    int32 divisor;\n"
            + "    int32 items[4];\n"
            + "    Element(100 / (@index + 1)) elements[2];\n"
            + "    function int32 byLiteral() { return value / 2; }\n"
            + "    function int32 byHexadecimalLiteral() { return value / 0x10; }\n"
            + "    function int32 byConstant() { return value / DIVISOR; }\n"
            + "    function int32 byQualifiedConstant() { return value / divisions.DIVISOR; }\n"
            + "    function int32 byParenthesizedLiteral() { return value / (2); }\n"
            + "    function int32 byParenthesizedConstant() { return value / PARENTHESIZED_DIVISOR; }\n"
            + "    function int32 byMinusOneEnumItem() { return value / valueof(Sign.MINUS); }\n"
            + "    function int32 byEnumItem() { return value / valueof(Kind.LARGE); }\n"
            + "    function int32 byBitmaskValue() { return value / valueof(Flags.HIGH); }\n"
            + "    function int32 byMinusOneConstant() { return value / MINUS_ONE; }\n"
            + "    function int32 byZeroConstant() { return value / ZERO; }\n"
            + "    function int32 byAliasConstant() { return value / ALIAS_DIVISOR; }\n"
            + "    function int32 byAliasOfAliasConstant() { return value / ALIAS_OF_ALIAS_DIVISOR; }\n"
            + "    function int32 byCompositeConstant() { return value / COMPOSITE_DIVISOR; }\n"
            + "    function int32 byAliasOfCompositeConstant() { return value / ALIAS_OF_COMPOSITE_DIVISOR; }\n"
            + "    function int32 byUnfoldedConstant() { return value / UNFOLDED_DIVISOR; }\n"
            + "    function int32 bySubtypeConstant() { return value / SUBTYPE_DIVISOR; }\n"
            + "    function int32 byNegatedLiteral() { return value / -2; }\n"
            + "    function int32 byNegatedConstant() { return value / -DIVISOR; }\n"
            + "    function int32 byShiftedConstant() { return value / (DIVISOR << 1); }\n"
            + "    function int32 byConstantConditional() { return value / (FLAG ? 2 : 4); }\n"
            + "    function int32 byFieldConditional() { return 100 / (value > 0 ? 2 : 4); }\n"
            + "    function int32 byField() { return value / divisor; }\n"
            + "    function int32 moduloByField() { return value % divisor; }\n"
            + "    function int32 byParameter() { return value / parameter; }\n"
            + "    function int32 byFunctionCall() { return value / byLiteral(); }\n"
            + "    function int32 byLengthof() { return value / lengthof(items); }\n"
            + "    function int32 byNumbits() { return value / numbits(DIVISOR); }\n"
            + "    function int32 constantByConstantConditional() { return 100 / (FLAG ? 2 : 4); }\n"
            + "    function int32 constantByMinusOne() { return 100 / MINUS_ONE; }\n"
            + "    function int32 constantByShiftedConstant() { return 100 / (DIVISOR << 1); }\n"
            + "};\n";
}
