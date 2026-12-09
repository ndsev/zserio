package zserio.extension.python;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import zserio.tools.ZserioTool;

/**
 * Checks which operator the Python generator emits for a division or modulo.
 */
public class PythonDivisionFormattingTest
{
    @BeforeAll
    public static void generate() throws IOException
    {
        workDirectory = Files.createTempDirectory("python_division_formatting_test");
        Files.write(workDirectory.resolve(PACKAGE_NAME + ".zs"), SCHEMA.getBytes(StandardCharsets.UTF_8));
        final Path outputDirectory = workDirectory.resolve("gen");
        assertTrue(ZserioTool.runTool(
                new String[] {"-src", workDirectory.toString(), PACKAGE_NAME + ".zs", "-python",
                        outputDirectory.toString()},
                ZserioTool.Executor.JAVA_MAIN));

        final Path packageDirectory = outputDirectory.resolve(PACKAGE_NAME);
        divisions = readFile(packageDirectory.resolve("divisions.py"));
        explicitTable = readFile(packageDirectory.resolve("explicit_table.py"));
        constantByMinusOne = readFile(packageDirectory.resolve("constant_by_minus_one.py"));
        constantByConditional = readFile(packageDirectory.resolve("constant_by_conditional.py"));
    }

    @AfterAll
    public static void deleteWorkDirectory() throws IOException
    {
        final List<Path> paths;
        try (final Stream<Path> walkedPaths = Files.walk(workDirectory))
        {
            paths = walkedPaths.sorted(Comparator.reverseOrder()).collect(Collectors.toList());
        }
        for (Path path : paths)
            Files.delete(path);
    }

    @Test
    public void knownDivisorKeepsPlainOperator()
    {
        assertReturns("by_literal", "(int)(self._value_ / 2)");
        assertReturns("by_constant", "(int)(self._value_ / division_formatting.divisor.DIVISOR)");
        assertReturns("by_qualified_constant", "(int)(self._value_ / division_formatting.divisor.DIVISOR)");
        assertReturns(
                "by_alias_constant", "(int)(self._value_ / division_formatting.alias_divisor.ALIAS_DIVISOR)");
        assertReturns("by_subtype_constant",
                "(int)(self._value_ / division_formatting.subtype_divisor.SUBTYPE_DIVISOR)");
        assertReturns("by_float_literal", "self._value_ / 2.5");
        assertReturns(
                "by_minus_one_enum_item", "(int)(self._value_ / division_formatting.sign.Sign.MINUS.value)");
    }

    @Test
    public void parenthesizedLiteralIsChecked()
    {
        assertReturns("by_parenthesized_literal", "(int)(" + CHECKED_DIVIDE + "self._value_, (2)))");
        assertReturns("by_parenthesized_constant",
                "(int)(" + CHECKED_DIVIDE +
                        "self._value_, division_formatting.parenthesized_divisor.PARENTHESIZED_DIVISOR))");
    }

    @Test
    public void explicitSqlIdentifierReachesCheckedDivision()
    {
        // an explicit identifier is a whole type argument, it reaches a division only as a parameter
        assertContains(explicitTable, "self._parameter_provider.parameter(row)");
        assertReturns("by_parameter", "(int)(" + CHECKED_DIVIDE + "self._value_, self._parameter_))");
    }

    @Test
    public void constantDefinedByCompositeExpressionIsChecked()
    {
        assertReturns("by_composite_constant",
                "(int)(" + CHECKED_DIVIDE +
                        "self._value_, division_formatting.composite_divisor.COMPOSITE_DIVISOR))");
        assertReturns("by_unfolded_constant",
                "(int)(" + CHECKED_DIVIDE +
                        "self._value_, division_formatting.unfolded_divisor.UNFOLDED_DIVISOR))");
        assertReturns("by_minus_one_constant",
                "(int)(" + CHECKED_DIVIDE + "self._value_, division_formatting.minus_one.MINUS_ONE))");
    }

    @Test
    public void composedDivisorIsChecked()
    {
        assertReturns("by_negated_literal", "(int)(" + CHECKED_DIVIDE + "self._value_, -2))");
        assertReturns("by_constant_conditional",
                "(int)(" + CHECKED_DIVIDE +
                        "self._value_, ((2) if (division_formatting.flag.FLAG) else (4))))");
    }

    @Test
    public void divisorWhichReadsDataIsChecked()
    {
        assertReturns("by_field", "(int)(" + CHECKED_DIVIDE + "self._value_, self._divisor_))");
        assertReturns("modulo_by_field", "zserio.checkeddivision.checked_modulo(self._value_, self._divisor_)");
        assertReturns("by_parameter", "(int)(" + CHECKED_DIVIDE + "self._value_, self._parameter_))");
        assertReturns("by_float_field", CHECKED_DIVIDE + "self._value_, (self._divisor_ + 0.0))");
    }

    @Test
    public void expressionWhichReadsNoDataKeepsPlainOperator()
    {
        assertReturns("constant_by_minus_one", "(int)(100 / division_formatting.minus_one.MINUS_ONE)");
        assertContains(constantByMinusOne, "CONSTANT_BY_MINUS_ONE = (int)(100 / ");
        assertContains(constantByConditional, "CONSTANT_BY_CONDITIONAL = (int)(100 / ");
    }

    private static void assertReturns(String functionName, String expectedExpression)
    {
        final String signature = "def " + functionName + "(self)";
        final int start = divisions.indexOf(signature);
        assertTrue(start >= 0, signature);
        final int end = divisions.indexOf("\n\n", start) + 1;
        assertContains(divisions.substring(start, end), "return " + expectedExpression + "\n");
    }

    private static void assertContains(String text, String expected)
    {
        assertTrue(text.contains(expected), "'" + expected + "' not found in:\n" + text);
    }

    private static String readFile(Path path) throws IOException
    {
        // the generated text has the line endings of the templates, which a checkout on Windows can change
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8).replace("\r\n", "\n");
    }

    private static final String CHECKED_DIVIDE = "zserio.checkeddivision.checked_divide(";
    private static final String PACKAGE_NAME = "division_formatting";
    private static final String SCHEMA = "package division_formatting;\n"
            + "const int32 DIVISOR = 4;\n"
            + "const int32 MINUS_ONE = -1;\n"
            + "const bool FLAG = true;\n"
            + "const int32 ALIAS_DIVISOR = DIVISOR;\n"
            + "const int32 COMPOSITE_DIVISOR = DIVISOR * 2;\n"
            + "const int32 UNFOLDED_DIVISOR = FLAG ? 2 : 4;\n"
            + "subtype int32 DivisorType;\n"
            + "const DivisorType SUBTYPE_DIVISOR = 4;\n"
            + "const int32 PARENTHESIZED_DIVISOR = (4);\n"
            + "enum int8 Sign { MINUS = -1, PLUS = 1 };\n"
            + "const int32 CONSTANT_BY_MINUS_ONE = 100 / MINUS_ONE;\n"
            + "const int32 CONSTANT_BY_CONDITIONAL = 100 / (FLAG ? 3 : 5);\n"
            + "struct Divisions(int32 parameter)\n"
            + "{\n"
            + "    int32 value;\n"
            + "    int32 divisor;\n"
            + "    function int32 byLiteral() { return value / 2; }\n"
            + "    function int32 byConstant() { return value / DIVISOR; }\n"
            + "    function int32 byQualifiedConstant() { return value / division_formatting.DIVISOR; }\n"
            + "    function int32 byAliasConstant() { return value / ALIAS_DIVISOR; }\n"
            + "    function int32 bySubtypeConstant() { return value / SUBTYPE_DIVISOR; }\n"
            + "    function int32 byCompositeConstant() { return value / COMPOSITE_DIVISOR; }\n"
            + "    function int32 byUnfoldedConstant() { return value / UNFOLDED_DIVISOR; }\n"
            + "    function int32 byParenthesizedLiteral() { return value / (2); }\n"
            + "    function int32 byParenthesizedConstant() { return value / PARENTHESIZED_DIVISOR; }\n"
            + "    function int32 byMinusOneEnumItem() { return value / valueof(Sign.MINUS); }\n"
            + "    function int32 byMinusOneConstant() { return value / MINUS_ONE; }\n"
            + "    function float64 byFloatLiteral() { return value / 2.5; }\n"
            + "    function int32 byNegatedLiteral() { return value / -2; }\n"
            + "    function int32 byConstantConditional() { return value / (FLAG ? 2 : 4); }\n"
            + "    function int32 byField() { return value / divisor; }\n"
            + "    function int32 moduloByField() { return value % divisor; }\n"
            + "    function int32 byParameter() { return value / parameter; }\n"
            + "    function float64 byFloatField() { return value / (divisor + 0.0); }\n"
            + "    function int32 constantByMinusOne() { return 100 / MINUS_ONE; }\n"
            + "};\n"
            + "sql_table ExplicitTable\n"
            + "{\n"
            + "    int32 id sql \"PRIMARY KEY NOT NULL\";\n"
            + "    Divisions(explicit parameter) divisions;\n"
            + "};\n";

    private static Path workDirectory;
    private static String divisions;
    private static String explicitTable;
    private static String constantByMinusOne;
    private static String constantByConditional;
}
