package zserio.runtime.array;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.math.BigInteger;

import org.junit.jupiter.api.Test;

import zserio.runtime.io.BitBuffer;
import zserio.runtime.io.BitStreamReader;
import zserio.runtime.io.ByteArrayBitStreamReader;
import zserio.runtime.io.ByteArrayBitStreamWriter;
import zserio.runtime.io.ReadLimits;
import zserio.runtime.io.SerializeUtil;

import test_object.CreatorRecursive;

/**
 * Tests the default bodies of the methods which the memory limit and the depth limit added to BitStreamReader
 * and RawArray, as an implementation outside of the runtime gets them.
 */
public class ReadLimitsDefaultMethodsTest
{
    @Test
    public void readerDefaults() throws IOException
    {
        final ReadLimits readLimits = new ReadLimits();
        readLimits.setMemoryLimit(0);
        try (final BitStreamReader reader = new DelegatingBitStreamReader(
                     new ByteArrayBitStreamReader(new byte[16], 16, readLimits)))
        {
            assertEquals(ReadLimits.UNLIMITED, reader.getMemoryLimit());
            assertEquals(0, reader.getMemoryUsed());
            reader.chargeArrayMemory(Integer.MAX_VALUE, Integer.MAX_VALUE);
            assertEquals(0, reader.getMemoryUsed());
        }
    }

    @Test
    public void readerWithoutLimitReadsPackedArray() throws IOException
    {
        final ArrayTraits arrayTraits = new ArrayTraits.SignedBitFieldIntArrayTraits(32);
        final Array array =
                new Array(new RawArray.IntRawArray(new int[] {10, 11, 12, 13}), arrayTraits, ArrayType.AUTO);
        final BitBuffer bitBuffer = writePacked(array);

        // a reader which does not override the charge keeps the behaviour from before the memory limit
        final ReadLimits readLimits = new ReadLimits();
        readLimits.setMemoryLimit(0);
        try (final BitStreamReader reader = new DelegatingBitStreamReader(
                     new ByteArrayBitStreamReader(bitBuffer, 16, readLimits)))
        {
            final Array readArray = new Array(new RawArray.IntRawArray(), arrayTraits, ArrayType.AUTO);
            readArray.readPacked(reader);
            assertEquals(array, readArray);
        }
    }

    @Test
    public void readerDepthDefaults() throws IOException
    {
        final ReadLimits readLimits = new ReadLimits();
        readLimits.setMaxDepth(0);
        try (final BitStreamReader reader = new DelegatingBitStreamReader(
                     new ByteArrayBitStreamReader(new byte[16], 16, readLimits)))
        {
            assertEquals(ReadLimits.UNLIMITED, reader.getMaxDepth());
            assertEquals(0, reader.getDepth());
            reader.enterRecursiveRead();
            reader.enterRecursiveRead();
            assertEquals(0, reader.getDepth());
            reader.leaveRecursiveRead();
            assertEquals(0, reader.getDepth());
        }
    }

    @Test
    public void readerWithoutLimitReadsRecursiveType() throws IOException
    {
        final CreatorRecursive nested = new CreatorRecursive();
        nested.setValue(2);
        nested.setChildren(new CreatorRecursive[0]);
        final CreatorRecursive recursive = new CreatorRecursive();
        recursive.setValue(1);
        recursive.setNested(nested);
        recursive.setChildren(new CreatorRecursive[0]);
        final BitBuffer bitBuffer = SerializeUtil.serialize(recursive);

        // a reader which does not override the depth methods keeps the behaviour from before the depth limit
        final ReadLimits readLimits = new ReadLimits();
        readLimits.setMaxDepth(0);
        try (final BitStreamReader reader = new DelegatingBitStreamReader(
                     new ByteArrayBitStreamReader(bitBuffer, 16, readLimits)))
        {
            assertEquals(recursive, new CreatorRecursive(reader));
            assertEquals(0, reader.getDepth());
        }
    }

    @Test
    public void rawArrayDefaultElementSize() throws IOException
    {
        final ArrayTraits arrayTraits = new ArrayTraits.SignedBitFieldIntArrayTraits(32);
        final Array array = new Array(
                new RawArray.IntRawArray(new int[] {10, 11, 12, 13, 14}), arrayTraits, ArrayType.AUTO);
        final BitBuffer bitBuffer = writePacked(array);

        // a raw array which does not override the element size is charged 1 byte per element
        assertEquals(1, new DelegatingRawArray(new RawArray.IntRawArray()).getElementSize());
        try (final ByteArrayBitStreamReader reader = new ByteArrayBitStreamReader(bitBuffer))
        {
            final RawArray readRawArray = new DelegatingRawArray(new RawArray.IntRawArray());
            final Array readArray = new Array(readRawArray, arrayTraits, ArrayType.AUTO);
            readArray.readPacked(reader);
            assertEquals(5, readArray.size());
            assertEquals(5, reader.getMemoryUsed());
        }
    }

    private static BitBuffer writePacked(Array array) throws IOException
    {
        try (final ByteArrayBitStreamWriter writer = new ByteArrayBitStreamWriter())
        {
            array.writePacked(writer);
            return new BitBuffer(writer.toByteArray(), writer.getBitPosition());
        }
    }

    // a reader outside of the runtime which overrides none of the memory limit and depth limit methods
    private static final class DelegatingBitStreamReader implements BitStreamReader
    {
        DelegatingBitStreamReader(BitStreamReader delegate)
        {
            this.delegate = delegate;
        }

        @Override
        public long readSignedBits(final int numBits) throws IOException
        {
            return delegate.readSignedBits(numBits);
        }

        @Override
        public long readBits(final int numBits) throws IOException
        {
            return delegate.readBits(numBits);
        }

        @Override
        public byte readByte() throws IOException
        {
            return delegate.readByte();
        }

        @Override
        public short readUnsignedByte() throws IOException
        {
            return delegate.readUnsignedByte();
        }

        @Override
        public short readShort() throws IOException
        {
            return delegate.readShort();
        }

        @Override
        public int readUnsignedShort() throws IOException
        {
            return delegate.readUnsignedShort();
        }

        @Override
        public int readInt() throws IOException
        {
            return delegate.readInt();
        }

        @Override
        public long readUnsignedInt() throws IOException
        {
            return delegate.readUnsignedInt();
        }

        @Override
        public long readLong() throws IOException
        {
            return delegate.readLong();
        }

        @Override
        public BigInteger readBigInteger(final int numBits) throws IOException
        {
            return delegate.readBigInteger(numBits);
        }

        @Override
        public BigInteger readSignedBigInteger(final int numBits) throws IOException
        {
            return delegate.readSignedBigInteger(numBits);
        }

        @Override
        public float readFloat16() throws IOException
        {
            return delegate.readFloat16();
        }

        @Override
        public float readFloat32() throws IOException
        {
            return delegate.readFloat32();
        }

        @Override
        public double readFloat64() throws IOException
        {
            return delegate.readFloat64();
        }

        @Override
        public byte[] readBytes() throws IOException
        {
            return delegate.readBytes();
        }

        @Override
        public String readString() throws IOException
        {
            return delegate.readString();
        }

        @Override
        public boolean readBool() throws IOException
        {
            return delegate.readBool();
        }

        @Override
        public short readVarInt16() throws IOException
        {
            return delegate.readVarInt16();
        }

        @Override
        public int readVarInt32() throws IOException
        {
            return delegate.readVarInt32();
        }

        @Override
        public long readVarInt64() throws IOException
        {
            return delegate.readVarInt64();
        }

        @Override
        public short readVarUInt16() throws IOException
        {
            return delegate.readVarUInt16();
        }

        @Override
        public int readVarUInt32() throws IOException
        {
            return delegate.readVarUInt32();
        }

        @Override
        public long readVarUInt64() throws IOException
        {
            return delegate.readVarUInt64();
        }

        @Override
        public long readVarInt() throws IOException
        {
            return delegate.readVarInt();
        }

        @Override
        public BigInteger readVarUInt() throws IOException
        {
            return delegate.readVarUInt();
        }

        @Override
        public int readVarSize() throws IOException
        {
            return delegate.readVarSize();
        }

        @Override
        public BitBuffer readBitBuffer() throws IOException
        {
            return delegate.readBitBuffer();
        }

        @Override
        public long getBitPosition()
        {
            return delegate.getBitPosition();
        }

        @Override
        public int getBytePosition()
        {
            return delegate.getBytePosition();
        }

        @Override
        public void setBitPosition(long position) throws IOException
        {
            delegate.setBitPosition(position);
        }

        @Override
        public void alignTo(final int alignVal) throws IOException
        {
            delegate.alignTo(alignVal);
        }

        @Override
        public long getBufferBitSize()
        {
            return delegate.getBufferBitSize();
        }

        @Override
        public int getMaxPreallocatedArraySize()
        {
            return delegate.getMaxPreallocatedArraySize();
        }

        @Override
        public void close() throws IOException
        {
            delegate.close();
        }

        private final BitStreamReader delegate;
    }

    // a raw array outside of the runtime which does not override the element size
    private static final class DelegatingRawArray implements RawArray
    {
        DelegatingRawArray(RawArray delegate)
        {
            this.delegate = delegate;
        }

        @Override
        public boolean equals(Object other)
        {
            return (other instanceof DelegatingRawArray) &&
                    delegate.equals(((DelegatingRawArray)other).delegate);
        }

        @Override
        public int hashCode()
        {
            return delegate.hashCode();
        }

        @Override
        public int compareTo(RawArray other)
        {
            return delegate.compareTo(
                    (other instanceof DelegatingRawArray) ? ((DelegatingRawArray)other).delegate : other);
        }

        @Override
        public int size()
        {
            return delegate.size();
        }

        @Override
        public void reset(int capacity)
        {
            delegate.reset(capacity);
        }

        @Override
        public void resize(int size)
        {
            delegate.resize(size);
        }

        @Override
        public <T> T getRawArray()
        {
            return delegate.getRawArray();
        }

        @Override
        public void setElement(ArrayElement element, int index)
        {
            delegate.setElement(element, index);
        }

        @Override
        public ArrayElement getElement(int index)
        {
            return delegate.getElement(index);
        }

        private final RawArray delegate;
    }
}
