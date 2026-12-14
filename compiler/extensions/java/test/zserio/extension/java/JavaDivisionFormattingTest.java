package zserio.extension.java;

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
 * Checks which operator the Java generator emits for a division or modulo.
 */
public class JavaDivisionFormattingTest
{
    @BeforeAll
    public static void generate() throws IOException
    {
        workDirectory = Files.createTempDirectory("java_division_formatting_test");
        Files.write(workDirectory.resolve(PACKAGE_NAME + ".zs"), SCHEMA.getBytes(StandardCharsets.UTF_8));
        final Path outputDirectory = workDirectory.resolve("gen");
        assertTrue(ZserioTool.runTool(
                new String[] {"-src", workDirectory.toString(), PACKAGE_NAME + ".zs", "-java",
                        outputDirectory.toString()},
                ZserioTool.Executor.JAVA_MAIN));

        final Path packageDirectory = outputDirectory.resolve(PACKAGE_NAME);
        divisions = readFile(packageDirectory.resolve("Divisions.java"));
        explicitTable = readFile(packageDirectory.resolve("ExplicitTable.java"));
        constantByMinusOne = readFile(packageDirectory.resolve("CONSTANT_BY_MINUS_ONE.java"));
        constantByConditional = readFile(packageDirectory.resolve("CONSTANT_BY_CONDITIONAL.java"));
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
        assertReturns("ByLiteral", "getValue() / 2");
        assertReturns("ByConstant", "getValue() / division_formatting.DIVISOR.DIVISOR");
        assertReturns("ByQualifiedConstant", "getValue() / division_formatting.DIVISOR.DIVISOR");
        assertReturns("ByAliasConstant", "getValue() / division_formatting.ALIAS_DIVISOR.ALIAS_DIVISOR");
        assertReturns("BySubtypeConstant", "getValue() / division_formatting.SUBTYPE_DIVISOR.SUBTYPE_DIVISOR");
        assertReturns("ByMinusOneEnumItem", "getValue() / division_formatting.Sign.MINUS.getValue()");
    }

    @Test
    public void parenthesizedLiteralIsChecked()
    {
        assertReturns("ByParenthesizedLiteral", CHECKED_DIVISION + "checkedDivide(getValue(), (2))");
        final String divisor = "division_formatting.PARENTHESIZED_DIVISOR.PARENTHESIZED_DIVISOR";
        assertReturns(
                "ByParenthesizedConstant", CHECKED_DIVISION + "checkedDivide(getValue(), " + divisor + ")");
    }

    @Test
    public void explicitSqlIdentifierReachesCheckedDivision()
    {
        // an explicit identifier is a whole type argument, it reaches a division only as a parameter
        assertContains(explicitTable, "parameterProvider.getParameter(resultSet)");
        assertReturns("ByParameter", CHECKED_DIVISION + "checkedDivide(getValue(), getParameter())");
    }

    @Test
    public void constantDefinedByCompositeExpressionIsChecked()
    {
        assertReturns("ByCompositeConstant",
                CHECKED_DIVISION +
                        "checkedDivide(getValue(), division_formatting.COMPOSITE_DIVISOR.COMPOSITE_DIVISOR)");
        assertReturns("ByUnfoldedConstant",
                CHECKED_DIVISION +
                        "checkedDivide(getValue(), division_formatting.UNFOLDED_DIVISOR.UNFOLDED_DIVISOR)");
        assertReturns("ByMinusOneConstant",
                CHECKED_DIVISION + "checkedDivide(getValue(), division_formatting.MINUS_ONE.MINUS_ONE)");
    }

    @Test
    public void composedDivisorIsChecked()
    {
        assertReturns("ByNegatedLiteral", CHECKED_DIVISION + "checkedDivide(getValue(), -2)");
        assertReturns("ByConstantConditional",
                CHECKED_DIVISION + "checkedDivide(getValue(), ((division_formatting.FLAG.FLAG) ? 2 : 4))");
    }

    @Test
    public void divisorWhichReadsDataIsChecked()
    {
        assertReturns("ByField", CHECKED_DIVISION + "checkedDivide(getValue(), getDivisor())");
        assertReturns("ModuloByField", CHECKED_DIVISION + "checkedModulo(getValue(), getDivisor())");
        assertReturns("ByParameter", CHECKED_DIVISION + "checkedDivide(getValue(), getParameter())");
    }

    @Test
    public void expressionWhichReadsNoDataKeepsPlainOperator()
    {
        assertReturns("ConstantByMinusOne", "100 / division_formatting.MINUS_ONE.MINUS_ONE");
        assertContains(constantByMinusOne, "CONSTANT_BY_MINUS_ONE = 100 / ");
        assertContains(constantByConditional, "CONSTANT_BY_CONDITIONAL = 100 / ");
    }

    private static void assertReturns(String functionName, String expectedExpression)
    {
        final String signature = "public int func" + functionName + "()";
        final int start = divisions.indexOf(signature);
        assertTrue(start >= 0, signature);
        final int end = divisions.indexOf("\n    }", start);
        assertContains(divisions.substring(start, end), "return (int)(" + expectedExpression + ");");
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

    private static final String CHECKED_DIVISION = "zserio.runtime.CheckedDivision.";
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
            + "    function int32 byNegatedLiteral() { return value / -2; }\n"
            + "    function int32 byConstantConditional() { return value / (FLAG ? 2 : 4); }\n"
            + "    function int32 byField() { return value / divisor; }\n"
            + "    function int32 moduloByField() { return value % divisor; }\n"
            + "    function int32 byParameter() { return value / parameter; }\n"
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
