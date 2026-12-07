package array_types;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;

import org.junit.jupiter.api.Test;

import zserio.runtime.ZserioError;
import zserio.runtime.array.RawArray;
import zserio.runtime.io.BitBuffer;
import zserio.runtime.io.ByteArrayBitStreamReader;
import zserio.runtime.io.ReadLimits;
import zserio.runtime.io.SerializeUtil;

import array_types.auto_array_empty_compounds.AutoArray;
import array_types.auto_array_empty_compounds.DisabledFieldsStruct;
import array_types.auto_array_empty_compounds.EmptyCaseChoice;
import array_types.auto_array_empty_compounds.EmptyStruct;

public class AutoArrayEmptyCompoundsTest
{
    @Test
    public void bitSizeOf()
    {
        // only the three array lengths occupy bits
        final AutoArray autoArray = createAutoArray(NUM_ELEMENTS);
        assertEquals(3 * 8, autoArray.bitSizeOf());
    }

    @Test
    public void readWithMemoryLimit() throws IOException
    {
        final AutoArray autoArray = createAutoArray(NUM_ELEMENTS);
        final BitBuffer bitBuffer = SerializeUtil.serialize(autoArray);

        // limit which is exactly enough
        final ReadLimits readLimits = new ReadLimits();
        readLimits.setMemoryLimit(NEEDED_MEMORY);
        try (final ByteArrayBitStreamReader reader = new ByteArrayBitStreamReader(bitBuffer, 1024, readLimits))
        {
            final AutoArray readAutoArray = new AutoArray(reader);
            assertEquals(autoArray, readAutoArray);
            assertEquals(NEEDED_MEMORY, reader.getMemoryUsed());
        }

        // limit which is one byte too small
        readLimits.setMemoryLimit(NEEDED_MEMORY - 1);
        try (final ByteArrayBitStreamReader reader = new ByteArrayBitStreamReader(bitBuffer, 1024, readLimits))
        {
            final IOException exception = assertThrows(IOException.class, () -> new AutoArray(reader));
            assertEquals("ByteArrayBitStreamReader: Memory limit exceeded while reading an array!",
                    exception.getMessage());
        }
    }

    @Test
    public void deserializeWithMemoryLimit()
    {
        final AutoArray autoArray = createAutoArray(NUM_ELEMENTS);
        final BitBuffer bitBuffer = SerializeUtil.serialize(autoArray);

        final ReadLimits readLimits = new ReadLimits();
        readLimits.setMemoryLimit(NEEDED_MEMORY);
        assertEquals(autoArray, SerializeUtil.deserialize(AutoArray.class, bitBuffer, readLimits));

        readLimits.setMemoryLimit(NEEDED_MEMORY - 1);
        assertThrows(
                ZserioError.class, () -> SerializeUtil.deserialize(AutoArray.class, bitBuffer, readLimits));
    }

    private static AutoArray createAutoArray(int numElements)
    {
        final EmptyStruct[] emptyStructArray = new EmptyStruct[numElements];
        final DisabledFieldsStruct[] disabledFieldsStructArray = new DisabledFieldsStruct[numElements];
        final EmptyCaseChoice[] emptyCaseChoiceArray = new EmptyCaseChoice[numElements];
        for (int i = 0; i < numElements; ++i)
        {
            emptyStructArray[i] = new EmptyStruct();
            disabledFieldsStructArray[i] = new DisabledFieldsStruct(false);
            emptyCaseChoiceArray[i] = new EmptyCaseChoice((short)0);
        }

        return new AutoArray(emptyStructArray, disabledFieldsStructArray, emptyCaseChoiceArray);
    }

    private static final int NUM_ELEMENTS = 5;
    private static final long NEEDED_MEMORY = 3L * NUM_ELEMENTS * RawArray.OBJECT_ELEMENT_SIZE;
}
