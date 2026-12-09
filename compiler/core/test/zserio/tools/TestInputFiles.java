package zserio.tools;

import org.apache.commons.cli.ParseException;

/**
 * Creates the input file manager for tests which parse a schema file of a named package.
 */
public final class TestInputFiles
{
    /**
     * Creates the input file manager as the zserio tool does for the given source path and input file.
     *
     * @param srcPathName   Source path of the schema files.
     * @param inputFileName Input file name relative to the source path.
     *
     * @return Input file manager.
     *
     * @throws ParseException When the arguments cannot be parsed.
     */
    public static InputFileManager createInputFileManager(String srcPathName, String inputFileName)
            throws ParseException
    {
        final CommandLineArguments commandLineArguments =
                new CommandLineArguments(ZserioTool.Executor.JAVA_MAIN);
        commandLineArguments.parse(new String[] {"-src", srcPathName, inputFileName});
        final InputFileManager inputFileManager = new InputFileManager(commandLineArguments);

        // remembers the extension of the schema files, which the package name check needs
        inputFileManager.getFileFullName(inputFileName);

        return inputFileManager;
    }

    private TestInputFiles()
    {}
}
