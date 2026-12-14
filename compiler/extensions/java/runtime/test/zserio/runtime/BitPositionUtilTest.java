package zserio.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

public class BitPositionUtilTest
{
    @Test
    public void alignTo()
    {
        final long bitPosition = 5;
        assertEquals(5, BitPositionUtil.alignTo(0, bitPosition));
        assertEquals(5, BitPositionUtil.alignTo(1, bitPosition));
        assertEquals(6, BitPositionUtil.alignTo(2, bitPosition));
        assertEquals(6, BitPositionUtil.alignTo(3, bitPosition));
        assertEquals(8, BitPositionUtil.alignTo(4, bitPosition));
        assertEquals(5, BitPositionUtil.alignTo(5, bitPosition));
        assertEquals(6, BitPositionUtil.alignTo(6, bitPosition));
        assertEquals(7, BitPositionUtil.alignTo(7, bitPosition));
        assertEquals(8, BitPositionUtil.alignTo(8, bitPosition));
    }

    @Test
    public void bitsToBytes()
    {
        assertEquals(1, BitPositionUtil.bitsToBytes(8L));
        assertEquals(3, BitPositionUtil.bitsToBytes(24L));

        assertThrows(ZserioError.class, () -> BitPositionUtil.bitsToBytes(4L));
        assertThrows(ZserioError.class, () -> BitPositionUtil.bitsToBytes(9L));
    }

    @Test
    public void bytesToBits()
    {
        assertEquals(0, BitPositionUtil.bytesToBits(0L));
        assertEquals(8, BitPositionUtil.bytesToBits(1L));
        assertEquals(16, BitPositionUtil.bytesToBits(2L));
    }

    @Test
    public void bitSizeToByteSize()
    {
        assertEquals(0, BitPositionUtil.bitSizeToByteSize(0L));
        assertEquals(1, BitPositionUtil.bitSizeToByteSize(1L));
        assertEquals(1, BitPositionUtil.bitSizeToByteSize(7L));
        assertEquals(1, BitPositionUtil.bitSizeToByteSize(8L));
        assertEquals(2, BitPositionUtil.bitSizeToByteSize(9L));
        assertEquals(2, BitPositionUtil.bitSizeToByteSize(16L));
        assertEquals(3, BitPositionUtil.bitSizeToByteSize(17L));

        // the conversion is exact up to the largest bit size
        assertEquals(Long.MAX_VALUE / 8, BitPositionUtil.bitSizeToByteSize(Long.MAX_VALUE - 7));
        assertEquals(Long.MAX_VALUE / 8 + 1, BitPositionUtil.bitSizeToByteSize(Long.MAX_VALUE - 6));
        assertEquals(Long.MAX_VALUE / 8 + 1, BitPositionUtil.bitSizeToByteSize(Long.MAX_VALUE));
    }
}
