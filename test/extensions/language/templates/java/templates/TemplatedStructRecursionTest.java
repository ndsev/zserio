package templates;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;

import org.junit.jupiter.api.Test;

import zserio.runtime.ZserioError;
import zserio.runtime.io.BitBuffer;
import zserio.runtime.io.ByteArrayBitStreamReader;
import zserio.runtime.io.ByteArrayBitStreamWriter;
import zserio.runtime.io.ReadLimits;
import zserio.runtime.io.SerializeUtil;

import templates.templated_struct_recursion.RecursiveTemplate_uint32;
import templates.templated_struct_recursion.TemplatedStructRecursion;

public class TemplatedStructRecursionTest
{
    @Test
    public void writeRead() throws IOException
    {
        final TemplatedStructRecursion templatedStructRecursion =
                new TemplatedStructRecursion(new RecursiveTemplate_uint32(new long[] {1, 2, 3},
                        new RecursiveTemplate_uint32(
                                new long[] {2, 3, 4}, new RecursiveTemplate_uint32(new long[] {}, null))));

        final ByteArrayBitStreamWriter writer = new ByteArrayBitStreamWriter();
        templatedStructRecursion.write(writer);
        writer.close();
        final ByteArrayBitStreamReader reader =
                new ByteArrayBitStreamReader(writer.toByteArray(), writer.getBitPosition());

        final TemplatedStructRecursion readTemplatedStructRecursion = new TemplatedStructRecursion(reader);
        reader.close();
        assertTrue(templatedStructRecursion.equals(readTemplatedStructRecursion));
    }

    @Test
    public void readMaxDepth()
    {
        // each nested instance of the template is one level
        final int numNested = 10;
        final TemplatedStructRecursion templatedStructRecursion = createChain(numNested);
        final BitBuffer bitBuffer = SerializeUtil.serialize(templatedStructRecursion);

        final ReadLimits readLimits = new ReadLimits();
        readLimits.setMaxDepth(numNested);
        assertEquals(templatedStructRecursion,
                SerializeUtil.deserialize(TemplatedStructRecursion.class, bitBuffer, readLimits));

        readLimits.setMaxDepth(numNested - 1);
        final ZserioError error = assertThrows(ZserioError.class,
                () -> SerializeUtil.deserialize(TemplatedStructRecursion.class, bitBuffer, readLimits));
        assertEquals("ByteArrayBitStreamReader: Depth limit exceeded while reading a recursive type!",
                error.getCause().getCause().getMessage());
    }

    // a chain of instances of the template, each one holding the next one while its data is not empty
    private static TemplatedStructRecursion createChain(int numNested)
    {
        RecursiveTemplate_uint32 recursiveTemplate = new RecursiveTemplate_uint32(new long[] {}, null);
        for (int i = 0; i < numNested; ++i)
            recursiveTemplate = new RecursiveTemplate_uint32(new long[] {i}, recursiveTemplate);

        return new TemplatedStructRecursion(recursiveTemplate);
    }
}
