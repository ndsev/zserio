#include <array>
#include <cstring>
#include <limits>
#include <vector>

#include "gtest/gtest.h"
#include "zserio/BitBuffer.h"
#include "zserio/BitStreamReader.h"
#include "zserio/CppRuntimeException.h"

namespace zserio
{

class BitStreamReaderTest : public ::testing::Test
{
public:
    BitStreamReaderTest() :
            m_byteBuffer(),
            m_reader(m_byteBuffer.data(), m_byteBuffer.size())
    {
        m_byteBuffer.fill(0);
    }

protected:
    std::array<uint8_t, 16> m_byteBuffer;
    BitStreamReader m_reader;
};

TEST_F(BitStreamReaderTest, spanConstructor)
{
    const std::array<const uint8_t, 3> data = {0xAE, 0xEA, 0x80};
    const Span<const uint8_t> span(data);
    BitStreamReader reader(span);

    ASSERT_EQ(span.size() * 8, reader.getBufferBitSize());
    ASSERT_EQ(0xAEE, reader.readBits(12));
    ASSERT_EQ(0xA, reader.readBits(4));
    ASSERT_EQ(0x80, reader.readBits(8));

    ASSERT_THROW(reader.readBits(1), CppRuntimeException);
}

TEST_F(BitStreamReaderTest, spanConstructorWithBitSize)
{
    const std::array<const uint8_t, 3> data = {0xAE, 0xEA, 0x80};
    const Span<const uint8_t> span(data);
    BitStreamReader reader(span, 23);
    ASSERT_THROW(BitStreamReader wrongReader(span, 25), CppRuntimeException);

    ASSERT_EQ(23, reader.getBufferBitSize());
    ASSERT_EQ(0xAEE, reader.readBits(12));
    ASSERT_EQ(0xA, reader.readBits(4));
    ASSERT_EQ(0x40, reader.readBits(7));

    ASSERT_THROW(reader.readBits(1), CppRuntimeException);
}

TEST_F(BitStreamReaderTest, bitSizesInLastByte)
{
    const std::array<const uint8_t, 3> data = {0xAE, 0xEA, 0x81};
    for (size_t bitSize = 17; bitSize <= 24; ++bitSize)
    {
        const uint8_t numLastBits = static_cast<uint8_t>(bitSize - 16);
        const uint32_t lastBits = static_cast<uint32_t>(data[2]) >> (8U - numLastBits);

        BitStreamReader spanReader(Span<const uint8_t>(data), bitSize);
        ASSERT_EQ(bitSize, spanReader.getBufferBitSize()) << "bitSize " << bitSize;
        ASSERT_EQ(0xAEEA, spanReader.readBits(16)) << "bitSize " << bitSize;
        ASSERT_EQ(lastBits, spanReader.readBits(numLastBits)) << "bitSize " << bitSize;
        ASSERT_THROW(spanReader.readBits(1), CppRuntimeException) << "bitSize " << bitSize;

        BitStreamReader bitsTagReader(data.data(), bitSize, BitsTag());
        ASSERT_EQ(bitSize, bitsTagReader.getBufferBitSize()) << "bitSize " << bitSize;
        ASSERT_EQ(0xAEEA, bitsTagReader.readBits(16)) << "bitSize " << bitSize;
        ASSERT_EQ(lastBits, bitsTagReader.readBits(numLastBits)) << "bitSize " << bitSize;
        ASSERT_THROW(bitsTagReader.readBits(1), CppRuntimeException) << "bitSize " << bitSize;
    }
}

TEST_F(BitStreamReaderTest, bitBufferConstructor)
{
    const std::vector<uint8_t> data = {0xAE, 0xEA, 0x80};
    BitBuffer bitBuffer(data, 17);
    BitStreamReader reader(bitBuffer);

    ASSERT_EQ(bitBuffer.getBitSize(), reader.getBufferBitSize());
    ASSERT_EQ(0xAEE, reader.readBits(12));
    ASSERT_EQ(0xA, reader.readBits(4));
    ASSERT_EQ(1, reader.readBits(1));

    ASSERT_THROW(reader.readBits(1), CppRuntimeException);

    ASSERT_THROW(BitStreamReader(nullptr, std::numeric_limits<size_t>::max() / 8), CppRuntimeException);
}

TEST_F(BitStreamReaderTest, bitBufferConstructorOverflow)
{
    const std::vector<uint8_t> data = {0xFF, 0xFF, 0xF0};
    BitBuffer bitBuffer(data, 19);
    BitStreamReader reader(bitBuffer);

    ASSERT_EQ(bitBuffer.getBitSize(), reader.getBufferBitSize());
    ASSERT_THROW(reader.readBits(20), CppRuntimeException);
}

TEST_F(BitStreamReaderTest, readUnalignedData)
{
    // number expected to read at offset
    const uint8_t testValue = 123;

    for (uint8_t offset = 0; offset <= 64; ++offset)
    {
        BitBuffer buffer(8U + offset);

        // write test value at offset to data buffer
        buffer.getData()[offset / 8U] = static_cast<uint8_t>(
                buffer.getData()[offset / 8U] | static_cast<uint8_t>(testValue >> (offset % 8U)));
        if (offset % 8 != 0) // don't write behind the buffer
        {
            buffer.getData()[offset / 8U + 1] = static_cast<uint8_t>(buffer.getData()[offset / 8U + 1] |
                    static_cast<uint8_t>(testValue << (8U - (offset % 8U))));
        }

        BitStreamReader reader(buffer);

        // read offset bits
        if (offset > 0)
        {
            ASSERT_EQ(0, reader.readBits64(offset));
        }

        // read magic number
        ASSERT_EQ(testValue, reader.readBits(8)) << "Offset: " << offset;

        // check eof
        ASSERT_THROW(reader.readBits(1), CppRuntimeException) << "Offset: " << offset;
    }
}

TEST_F(BitStreamReaderTest, readBits)
{
    // check invalid bitlength acceptance
    ASSERT_THROW(m_reader.readBits(255), CppRuntimeException);
    ASSERT_THROW(m_reader.readBits(0), CppRuntimeException);
    ASSERT_THROW(m_reader.readBits(33), CppRuntimeException);
}

TEST_F(BitStreamReaderTest, readBits64)
{
    // check invalid bit length acceptance
    ASSERT_THROW(m_reader.readBits64(255), CppRuntimeException);
    ASSERT_THROW(m_reader.readBits64(0), CppRuntimeException);
    ASSERT_THROW(m_reader.readBits64(65), CppRuntimeException);
}

TEST_F(BitStreamReaderTest, readSignedBits)
{
    // check invalid bit length acceptance
    ASSERT_THROW(m_reader.readSignedBits(255), CppRuntimeException);
    ASSERT_THROW(m_reader.readSignedBits(0), CppRuntimeException);
    ASSERT_THROW(m_reader.readSignedBits(33), CppRuntimeException);
}

TEST_F(BitStreamReaderTest, readSignedBits64)
{
    // check invalid bit length acceptance
    ASSERT_THROW(m_reader.readSignedBits64(255), CppRuntimeException);
    ASSERT_THROW(m_reader.readSignedBits64(0), CppRuntimeException);
    ASSERT_THROW(m_reader.readSignedBits64(65), CppRuntimeException);
}

TEST_F(BitStreamReaderTest, readVarSize)
{
    {
        // overflow, 2^32 - 1 is too much ({ 0x83, 0xFF, 0xFF, 0xFF, 0xFF } is the maximum)
        const std::array<uint8_t, 5> buffer = {0x87, 0xFF, 0xFF, 0xFF, 0xFF};
        zserio::BitStreamReader reader(buffer.data(), buffer.size());
        ASSERT_THROW(reader.readVarSize(), CppRuntimeException);
    }

    {
        // overflow, 2^36 - 1 is too much ({ 0x83, 0xFF, 0xFF, 0xFF, 0xFF } is the maximum)
        const std::array<uint8_t, 5> buffer = {0xFF, 0xFF, 0xFF, 0xFF, 0xFF};
        zserio::BitStreamReader reader(buffer.data(), buffer.size());
        ASSERT_THROW(reader.readVarSize(), CppRuntimeException);
    }
}

TEST_F(BitStreamReaderTest, getBitPosition)
{
    ASSERT_EQ(0, m_reader.getBitPosition());
    m_reader.readBits(10);
    ASSERT_EQ(10, m_reader.getBitPosition());
}

TEST_F(BitStreamReaderTest, getBufferBitSize)
{
    ASSERT_EQ(m_byteBuffer.size() * 8, m_reader.getBufferBitSize());
}

TEST_F(BitStreamReaderTest, invalidVarSize)
{
    const std::array<uint8_t, 5> buffer{
            127, // varSize bigger than buffer size
    };
    zserio::BitStreamReader reader(buffer.data(), buffer.size());
    ASSERT_THROW(reader.readBytes(), CppRuntimeException);
    reader.setBitPosition(0);
    ASSERT_THROW(reader.readString(), CppRuntimeException);
    reader.setBitPosition(0);
    ASSERT_THROW(reader.readBitBuffer(), CppRuntimeException);
}

TEST_F(BitStreamReaderTest, defaultMemoryLimit)
{
    ASSERT_EQ(ReadLimits().getMemoryLimit(m_byteBuffer.size()), m_reader.getMemoryLimit());
    ASSERT_EQ(ReadLimits::DEFAULT_MEMORY_LIMIT_MIN, m_reader.getMemoryLimit());
    ASSERT_EQ(0, m_reader.getMemoryUsed());

    const size_t bigBufferSize = static_cast<size_t>(
            ReadLimits::DEFAULT_MEMORY_LIMIT_MIN / ReadLimits::DEFAULT_MEMORY_LIMIT_FACTOR + 1);
    const std::vector<uint8_t> bigBuffer(bigBufferSize);
    BitStreamReader reader(bigBuffer.data(), bigBuffer.size());
    ASSERT_EQ(ReadLimits::DEFAULT_MEMORY_LIMIT_FACTOR * bigBufferSize, reader.getMemoryLimit());
}

TEST_F(BitStreamReaderTest, constructorsWithReadLimits)
{
    ReadLimits readLimits;
    readLimits.setMemoryLimit(1000);
    const std::array<uint8_t, 3> data = {0xAE, 0xEA, 0x80};

    {
        BitStreamReader reader(data.data(), data.size(), ArrayPreallocation(), readLimits);
        ASSERT_EQ(1000, reader.getMemoryLimit());
        ASSERT_EQ(0xAEEA80, reader.readBits(24));
    }
    {
        BitStreamReader reader(Span<const uint8_t>(data), ArrayPreallocation(), readLimits);
        ASSERT_EQ(1000, reader.getMemoryLimit());
        ASSERT_EQ(0xAEEA80, reader.readBits(24));
    }
    {
        BitStreamReader reader(Span<const uint8_t>(data), 17, ArrayPreallocation(), readLimits);
        ASSERT_EQ(1000, reader.getMemoryLimit());
        ASSERT_EQ(17, reader.getBufferBitSize());
    }
    {
        BitStreamReader reader(data.data(), 17, BitsTag(), ArrayPreallocation(), readLimits);
        ASSERT_EQ(1000, reader.getMemoryLimit());
        ASSERT_EQ(17, reader.getBufferBitSize());
    }
    {
        const BitBuffer bitBuffer(data.data(), 17);
        BitStreamReader reader(bitBuffer, ArrayPreallocation(1024), readLimits);
        ASSERT_EQ(1000, reader.getMemoryLimit());
        ASSERT_EQ(1024, reader.getMaxArrayPreallocation());
        ASSERT_EQ(17, reader.getBufferBitSize());
    }

    readLimits.setMemoryLimit(ReadLimits::UNLIMITED);
    BitStreamReader reader(data.data(), data.size(), ArrayPreallocation(), readLimits);
    ASSERT_EQ(ReadLimits::UNLIMITED, reader.getMemoryLimit());
}

TEST_F(BitStreamReaderTest, chargeArrayMemory)
{
    ReadLimits readLimits;
    readLimits.setMemoryLimit(100);
    BitStreamReader reader(m_byteBuffer.data(), m_byteBuffer.size(), ArrayPreallocation(), readLimits);

    reader.chargeArrayMemory(10, 4);
    ASSERT_EQ(40, reader.getMemoryUsed());
    reader.chargeArrayMemory(0, 4);
    ASSERT_EQ(40, reader.getMemoryUsed());
    reader.chargeArrayMemory(1000, 0);
    ASSERT_EQ(40, reader.getMemoryUsed());
    reader.chargeArrayMemory(15, 4);
    ASSERT_EQ(100, reader.getMemoryUsed());

    // the charge is not changed by setting the bit position back
    reader.setBitPosition(0);
    ASSERT_EQ(100, reader.getMemoryUsed());

    try
    {
        reader.chargeArrayMemory(1, 1);
        FAIL() << "Expected CppRuntimeException!";
    }
    catch (const CppRuntimeException& exception)
    {
        ASSERT_STREQ("BitStreamReader: Memory limit exceeded while reading an array!", exception.what());
    }
    ASSERT_EQ(100, reader.getMemoryUsed());
}

TEST_F(BitStreamReaderTest, chargeArrayMemoryUnlimited)
{
    ReadLimits readLimits;
    readLimits.setMemoryLimit(ReadLimits::UNLIMITED);
    BitStreamReader reader(m_byteBuffer.data(), m_byteBuffer.size(), ArrayPreallocation(), readLimits);

    const size_t maxSize = std::numeric_limits<size_t>::max();
    reader.chargeArrayMemory(maxSize, 1);
    ASSERT_EQ(static_cast<uint64_t>(maxSize), reader.getMemoryUsed());
}

TEST_F(BitStreamReaderTest, defaultMaxDepth)
{
    ASSERT_EQ(ReadLimits::DEFAULT_MAX_DEPTH, m_reader.getMaxDepth());
    ASSERT_EQ(0, m_reader.getDepth());
}

TEST_F(BitStreamReaderTest, constructorsWithMaxDepth)
{
    ReadLimits readLimits;
    readLimits.setMaxDepth(10);
    const std::array<uint8_t, 3> data = {0xAE, 0xEA, 0x80};

    {
        BitStreamReader reader(data.data(), data.size(), ArrayPreallocation(), readLimits);
        ASSERT_EQ(10, reader.getMaxDepth());
    }
    {
        BitStreamReader reader(Span<const uint8_t>(data), ArrayPreallocation(), readLimits);
        ASSERT_EQ(10, reader.getMaxDepth());
    }
    {
        BitStreamReader reader(Span<const uint8_t>(data), 17, ArrayPreallocation(), readLimits);
        ASSERT_EQ(10, reader.getMaxDepth());
    }
    {
        BitStreamReader reader(data.data(), 17, BitsTag(), ArrayPreallocation(), readLimits);
        ASSERT_EQ(10, reader.getMaxDepth());
    }
    {
        const BitBuffer bitBuffer(data.data(), 17);
        BitStreamReader reader(bitBuffer, ArrayPreallocation(), readLimits);
        ASSERT_EQ(10, reader.getMaxDepth());
    }

    readLimits.setMaxDepth(ReadLimits::UNLIMITED);
    BitStreamReader reader(data.data(), data.size(), ArrayPreallocation(), readLimits);
    ASSERT_EQ(ReadLimits::UNLIMITED, reader.getMaxDepth());
}

TEST_F(BitStreamReaderTest, recursiveReadZeroMaxDepth)
{
    ReadLimits readLimits;
    readLimits.setMaxDepth(0);
    BitStreamReader reader(m_byteBuffer.data(), m_byteBuffer.size(), ArrayPreallocation(), readLimits);

    ASSERT_EQ(0, reader.getMaxDepth());
    ASSERT_THROW(reader.enterRecursiveRead(), CppRuntimeException);
    ASSERT_EQ(0, reader.getDepth());
}

TEST_F(BitStreamReaderTest, recursiveRead)
{
    ReadLimits readLimits;
    readLimits.setMaxDepth(2);
    BitStreamReader reader(m_byteBuffer.data(), m_byteBuffer.size(), ArrayPreallocation(), readLimits);

    reader.enterRecursiveRead();
    ASSERT_EQ(1, reader.getDepth());
    reader.enterRecursiveRead();
    ASSERT_EQ(2, reader.getDepth());

    try
    {
        reader.enterRecursiveRead();
        FAIL() << "Expected CppRuntimeException!";
    }
    catch (const CppRuntimeException& exception)
    {
        ASSERT_STREQ("BitStreamReader: Depth limit exceeded while reading a recursive type!", exception.what());
    }
    ASSERT_EQ(2, reader.getDepth());

    reader.leaveRecursiveRead();
    ASSERT_EQ(1, reader.getDepth());
    reader.enterRecursiveRead();
    ASSERT_EQ(2, reader.getDepth());
    reader.leaveRecursiveRead();
    reader.leaveRecursiveRead();
    ASSERT_EQ(0, reader.getDepth());
}

TEST_F(BitStreamReaderTest, recursiveReadUnlimited)
{
    ReadLimits readLimits;
    readLimits.setMaxDepth(ReadLimits::UNLIMITED);
    BitStreamReader reader(m_byteBuffer.data(), m_byteBuffer.size(), ArrayPreallocation(), readLimits);

    // more levels than the shipped default allows
    const size_t numLevels = 300;
    for (size_t i = 0; i < numLevels; ++i)
    {
        reader.enterRecursiveRead();
    }
    ASSERT_EQ(numLevels, reader.getDepth());
    for (size_t i = 0; i < numLevels; ++i)
    {
        reader.leaveRecursiveRead();
    }
    ASSERT_EQ(0, reader.getDepth());
}

TEST_F(BitStreamReaderTest, readDepthGuard)
{
    ReadLimits readLimits;
    readLimits.setMaxDepth(1);
    BitStreamReader reader(m_byteBuffer.data(), m_byteBuffer.size(), ArrayPreallocation(), readLimits);

    {
        detail::ReadDepthGuard guard(reader);
        ASSERT_EQ(1, reader.getDepth());
        ASSERT_THROW(detail::ReadDepthGuard innerGuard(reader), CppRuntimeException);
        ASSERT_EQ(1, reader.getDepth());
    }
    ASSERT_EQ(0, reader.getDepth());

    // the level is left also when the read ends by an exception
    try
    {
        detail::ReadDepthGuard guard(reader);
        reader.setBitPosition(m_byteBuffer.size() * 8 - 8);
        reader.readBits(32);
        FAIL() << "Expected CppRuntimeException!";
    }
    catch (const CppRuntimeException&)
    {}
    ASSERT_EQ(0, reader.getDepth());
}

} // namespace zserio
