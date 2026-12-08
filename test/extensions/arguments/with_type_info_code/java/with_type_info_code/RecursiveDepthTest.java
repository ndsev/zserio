package with_type_info_code;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import zserio.runtime.ZserioError;
import zserio.runtime.io.BitBuffer;
import zserio.runtime.io.ReadLimits;
import zserio.runtime.io.SerializeUtil;

public class RecursiveDepthTest
{
    @Test
    public void unionReadMaxDepth()
    {
        // the array of each union which selects it is one level
        final int numNested = 10;
        final RecursiveUnion recursiveUnion = createUnionChain(numNested);
        final BitBuffer bitBuffer = SerializeUtil.serialize(recursiveUnion);

        final ReadLimits readLimits = new ReadLimits();
        readLimits.setMaxDepth(numNested);
        assertEquals(recursiveUnion, SerializeUtil.deserialize(RecursiveUnion.class, bitBuffer, readLimits));

        readLimits.setMaxDepth(numNested - 1);
        final ZserioError error = assertThrows(ZserioError.class,
                () -> SerializeUtil.deserialize(RecursiveUnion.class, bitBuffer, readLimits));
        assertEquals(DEPTH_LIMIT_MESSAGE, error.getCause().getCause().getMessage());
    }

    @Test
    public void choiceReadMaxDepth()
    {
        // the arguments bound the nesting: both arrays are one level each
        final RecursiveChoice recursiveChoice = createChoice();
        final BitBuffer bitBuffer = SerializeUtil.serialize(recursiveChoice);

        final ReadLimits readLimits = new ReadLimits();
        readLimits.setMaxDepth(2);
        assertEquals(recursiveChoice,
                SerializeUtil.deserialize(RecursiveChoice.class, bitBuffer, readLimits, true, true));

        readLimits.setMaxDepth(1);
        final ZserioError error = assertThrows(ZserioError.class,
                () -> SerializeUtil.deserialize(RecursiveChoice.class, bitBuffer, readLimits, true, true));
        assertEquals(DEPTH_LIMIT_MESSAGE, error.getCause().getCause().getMessage());
    }

    // a chain of unions, each one selecting the array which holds the next one, the last one selecting the
    // number
    private static RecursiveUnion createUnionChain(int numNested)
    {
        RecursiveUnion recursiveUnion = new RecursiveUnion();
        recursiveUnion.setFieldU32(13);
        for (int i = 0; i < numNested; ++i)
        {
            final RecursiveUnion parent = new RecursiveUnion();
            parent.setRecursive(new RecursiveUnion[] {recursiveUnion});
            recursiveUnion = parent;
        }

        return recursiveUnion;
    }

    // a choice with the arguments (true, true) holds an array of choices (true, false), which hold an array of
    // choices (false, false), which hold the number
    private static RecursiveChoice createChoice()
    {
        final RecursiveChoice leaf = new RecursiveChoice(false, false);
        leaf.setFieldU32(13);
        final RecursiveChoice middle = new RecursiveChoice(true, false);
        middle.setRecursive(new RecursiveChoice[] {leaf});
        final RecursiveChoice recursiveChoice = new RecursiveChoice(true, true);
        recursiveChoice.setRecursive(new RecursiveChoice[] {middle});

        return recursiveChoice;
    }

    private static final String DEPTH_LIMIT_MESSAGE =
            "ByteArrayBitStreamReader: Depth limit exceeded while reading a recursive type!";
}
