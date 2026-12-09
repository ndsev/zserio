package array_types;

import static org.junit.jupiter.api.Assertions.*;

import java.io.File;
import java.io.IOException;

import org.junit.jupiter.api.Test;

import zserio.runtime.ZserioError;
import zserio.runtime.io.BitBuffer;
import zserio.runtime.io.ByteArrayBitStreamReader;
import zserio.runtime.io.ByteArrayBitStreamWriter;
import zserio.runtime.io.ReadLimits;
import zserio.runtime.io.SerializeUtil;

import array_types.auto_array_struct_recursion.AutoArrayRecursion;

public class AutoArrayStructRecursionTest
{
    @Test
    public void bitSizeOfLength1() throws IOException, ZserioError
    {
        checkBitSizeOf(AUTO_ARRAY_LENGTH1);
    }

    @Test
    public void bitSizeOfLength2() throws IOException, ZserioError
    {
        checkBitSizeOf(AUTO_ARRAY_LENGTH2);
    }

    @Test
    public void initializeOffsetsLength1() throws IOException, ZserioError
    {
        checkInitializeOffsets(AUTO_ARRAY_LENGTH1);
    }

    @Test
    public void initializeOffsetsLength2() throws IOException, ZserioError
    {
        checkInitializeOffsets(AUTO_ARRAY_LENGTH2);
    }

    @Test
    public void readLength1() throws IOException, ZserioError
    {
        checkRead(AUTO_ARRAY_LENGTH1);
    }

    @Test
    public void readLength2() throws IOException, ZserioError
    {
        checkRead(AUTO_ARRAY_LENGTH2);
    }

    @Test
    public void writeReadLength1() throws IOException, ZserioError
    {
        checkWriteRead(AUTO_ARRAY_LENGTH1);
    }

    @Test
    public void writeReadLength2() throws IOException, ZserioError
    {
        checkWriteRead(AUTO_ARRAY_LENGTH2);
    }

    private void checkBitSizeOf(short numElements) throws IOException, ZserioError
    {
        final AutoArrayRecursion autoArrayRecursion = createAutoArrayRecursion(numElements);
        final int bitPosition = 2;
        final int autoArrayRecursionBitSize = 8 + 8 + numElements * (8 + 8);
        assertEquals(autoArrayRecursionBitSize, autoArrayRecursion.bitSizeOf(bitPosition));
    }

    private void checkInitializeOffsets(short numElements) throws IOException, ZserioError
    {
        final AutoArrayRecursion autoArrayRecursion = createAutoArrayRecursion(numElements);
        final int bitPosition = 2;
        final int expectedEndBitPosition = bitPosition + 8 + 8 + numElements * (8 + 8);
        assertEquals(expectedEndBitPosition, autoArrayRecursion.initializeOffsets(bitPosition));
    }

    private void checkRead(short numElements) throws IOException, ZserioError
    {
        final BitBuffer buffer = writeAutoArrayRecursionToBitBuffer(numElements);
        final AutoArrayRecursion autoArrayRecursion =
                SerializeUtil.deserialize(AutoArrayRecursion.class, buffer);
        checkAutoArrayRecursion(autoArrayRecursion, numElements);
    }

    private void checkWriteRead(short numElements) throws IOException, ZserioError
    {
        final AutoArrayRecursion autoArrayRecursion = createAutoArrayRecursion(numElements);
        final File file = new File(BLOB_NAME_BASE + numElements + ".blob");
        SerializeUtil.serializeToFile(autoArrayRecursion, file);

        final AutoArrayRecursion readAutoArrayRecursion =
                SerializeUtil.deserializeFromFile(AutoArrayRecursion.class, file);
        checkAutoArrayRecursion(readAutoArrayRecursion, numElements);
    }

    private AutoArrayRecursion createAutoArrayRecursion(short numElements)
    {
        final AutoArrayRecursion[] autoArray = new AutoArrayRecursion[numElements];
        for (short i = 1; i <= numElements; ++i)
        {
            final AutoArrayRecursion element = new AutoArrayRecursion(i, new AutoArrayRecursion[0]);
            autoArray[i - 1] = element;
        }

        return new AutoArrayRecursion((short)0, autoArray);
    }

    private void checkAutoArrayRecursion(AutoArrayRecursion autoArrayRecursion, short numElements)
    {
        assertEquals(0, autoArrayRecursion.getId());
        final AutoArrayRecursion[] autoArray = autoArrayRecursion.getAutoArrayRecursion();
        assertEquals(numElements, autoArray.length);
        for (short i = 1; i <= numElements; ++i)
        {
            final AutoArrayRecursion element = autoArray[i - 1];
            assertEquals(i, element.getId());
            assertEquals(0, element.getAutoArrayRecursion().length);
        }
    }

    private BitBuffer writeAutoArrayRecursionToBitBuffer(short numElements) throws IOException
    {
        try (final ByteArrayBitStreamWriter writer = new ByteArrayBitStreamWriter())
        {
            writer.writeUnsignedByte((short)0);
            writer.writeVarSize(numElements);
            for (short i = 1; i <= numElements; ++i)
            {
                writer.writeUnsignedByte(i);
                writer.writeVarSize(0);
            }

            return new BitBuffer(writer.toByteArray(), writer.getBitPosition());
        }
    }

    private static final String BLOB_NAME_BASE = "auto_array_struct_recursion_";
    private static final short AUTO_ARRAY_LENGTH1 = 5;
    private static final short AUTO_ARRAY_LENGTH2 = 10;

    @Test
    public void readMaxDepth()
    {
        // the array of each object is one level, also the empty array of the last one
        final int numNestedObjects = 10;
        final AutoArrayRecursion autoArrayRecursion = createChain(numNestedObjects);
        final BitBuffer bitBuffer = SerializeUtil.serialize(autoArrayRecursion);

        final ReadLimits readLimits = new ReadLimits();
        readLimits.setMaxDepth(numNestedObjects + 1);
        assertEquals(
                autoArrayRecursion, SerializeUtil.deserialize(AutoArrayRecursion.class, bitBuffer, readLimits));

        readLimits.setMaxDepth(numNestedObjects);
        final ZserioError error = assertThrows(ZserioError.class,
                () -> SerializeUtil.deserialize(AutoArrayRecursion.class, bitBuffer, readLimits));
        assertEquals("ByteArrayBitStreamReader: Depth limit exceeded while reading a recursive type!",
                error.getCause().getCause().getMessage());
    }

    @Test
    public void readDefaultMaxDepth()
    {
        // at most 300 levels, so that a runtime without a default depth limit does not build an endless chain
        final int numLevels = (int)Math.min(ReadLimits.DEFAULT_MAX_DEPTH, 300);
        if (numLevels == 0)
        {
            // a default of 0 levels allows no array of the type, not even an empty one
            final BitBuffer bitBuffer = SerializeUtil.serialize(createChain(0));
            assertThrows(
                    ZserioError.class, () -> SerializeUtil.deserialize(AutoArrayRecursion.class, bitBuffer));
            return;
        }

        // the empty array of the last object is a level as well
        final AutoArrayRecursion autoArrayRecursion = createChain(numLevels - 1);
        final BitBuffer bitBuffer = SerializeUtil.serialize(autoArrayRecursion);
        assertEquals(autoArrayRecursion, SerializeUtil.deserialize(AutoArrayRecursion.class, bitBuffer));
    }

    @Test
    public void depthAfterFailedRead() throws IOException
    {
        final int numNestedObjects = 10;
        final BitBuffer bitBuffer = SerializeUtil.serialize(createChain(numNestedObjects));

        // one level below what the data need, the read fails inside the generated read of a level
        final ReadLimits readLimits = new ReadLimits();
        readLimits.setMaxDepth(numNestedObjects);
        try (final ByteArrayBitStreamReader reader = new ByteArrayBitStreamReader(bitBuffer, 16, readLimits))
        {
            assertThrows(IOException.class, () -> new AutoArrayRecursion(reader));
            assertEquals(0, reader.getDepth());
        }
    }

    // a chain of objects, each one the only element of the array of its parent, the last one with an empty
    // array
    private static AutoArrayRecursion createChain(int numNestedObjects)
    {
        AutoArrayRecursion object = new AutoArrayRecursion((short)0, new AutoArrayRecursion[0]);
        for (int i = 0; i < numNestedObjects; ++i)
        {
            object = new AutoArrayRecursion((short)((i + 1) & 0xFF), new AutoArrayRecursion[] {object});
        }

        return object;
    }
}
