#ifndef ZSERIO_BIT_STREAM_READER_H_INC
#define ZSERIO_BIT_STREAM_READER_H_INC

#include <algorithm>
#include <cstring>
#include <string>

#include "zserio/BitBuffer.h"
#include "zserio/ReadLimits.h"
#include "zserio/RebindAlloc.h"
#include "zserio/Span.h"
#include "zserio/String.h"
#include "zserio/Types.h"
#include "zserio/Vector.h"

namespace zserio
{

/**
 * Wrapper class to specify maximum initial array allocation.
 */
class ArrayPreallocation
{
public:
    static constexpr size_t MAX_INITIAL_ARRAY_ALLOCATION = 128 * 1024;

    /**
     * Default constructor sets default array preallocation.
     */
    ArrayPreallocation() :
            allocation(MAX_INITIAL_ARRAY_ALLOCATION)
    {}
    /**
     * Constructor.
     *
     * \param alloc Sets custom maximum preallocation for arrays.
     */
    explicit ArrayPreallocation(size_t alloc) :
            allocation(alloc)
    {}
    /**
     * Gets the value for maximum array preallocation.
     */
    operator size_t() const
    {
        return allocation;
    }

private:
    size_t allocation;
};

/**
 * Reader class which allows to read various data from the bit stream.
 */
class BitStreamReader
{
public:
    /** Type for bit position. */
    using BitPosType = size_t;

    /**
     * Context of the reader defining its state.
     */
    struct ReaderContext
    {
        /**
         * Constructor.
         *
         * \param readBuffer Span to the buffer to read.
         * \param readBufferBitSize Size of the buffer in bits.
         * \param maxArrayPrealloc Maximum initial array allocation in bytes.
         * \param readLimits Limits which bound the memory created and the depth read while reading.
         */
        explicit ReaderContext(Span<const uint8_t> readBuffer, size_t readBufferBitSize,
                size_t maxArrayPrealloc, const ReadLimits& readLimits = ReadLimits());

        /**
         * Destructor.
         */
        ~ReaderContext() = default;

        /**
         * Copying and moving is disallowed!
         * \{
         */
        ReaderContext(const ReaderContext&) = delete;
        ReaderContext& operator=(const ReaderContext&) = delete;

        ReaderContext(const ReaderContext&&) = delete;
        ReaderContext& operator=(const ReaderContext&&) = delete;
        /**
         * \}
         */

        Span<const uint8_t> buffer; /**< Buffer to read from. */
        const BitPosType bufferBitSize; /**< Size of the buffer in bits. */

        uintptr_t cache; /**< Bit cache to optimize bit reading. */
        uint8_t cacheNumBits; /**< Num bits available in the bit cache. */

        BitPosType bitIndex; /**< Current bit index. */

        const size_t maxArrayPreallocation; /**< Maximum initial array allocation. */

        const uint64_t memoryLimit; /**< Memory limit in bytes for all arrays read by this reader. */
        uint64_t memoryUsed; /**< Memory in bytes charged against the memory limit so far. */

        const uint64_t maxDepth; /**< Maximum nesting depth of recursive types. */
        uint64_t depth; /**< Current nesting depth of recursive types. */
    };

    /**
     * Constructor from raw buffer.
     *
     * \param buffer Pointer to the buffer to read.
     * \param bufferByteSize Size of the buffer in bytes.
     * \param maxArrayPrealloc Maximum preallocation for arrays.
     * \param readLimits Limits which bound the memory created and the depth read while reading.
     */
    explicit BitStreamReader(const uint8_t* buffer, size_t bufferByteSize,
            ArrayPreallocation maxArrayPrealloc = {}, const ReadLimits& readLimits = ReadLimits());

    /**
     * Constructor from buffer passed as a Span.
     *
     * \param buffer Buffer to read.
     * \param maxArrayPrealloc Maximum preallocation for arrays.
     * \param readLimits Limits which bound the memory created and the depth read while reading.
     */
    explicit BitStreamReader(Span<const uint8_t> buffer, ArrayPreallocation maxArrayPrealloc = {},
            const ReadLimits& readLimits = ReadLimits());

    /**
     * Constructor from buffer passed as a Span with exact bit size.
     *
     * \param buffer Buffer to read.
     * \param bufferBitSize Size of the buffer in bits.
     * \param maxArrayPrealloc Maximum preallocation for arrays.
     * \param readLimits Limits which bound the memory created and the depth read while reading.
     */
    explicit BitStreamReader(Span<const uint8_t> buffer, size_t bufferBitSize,
            ArrayPreallocation maxArrayPrealloc = {}, const ReadLimits& readLimits = ReadLimits());

    /**
     * Constructor from raw buffer with exact bit size.
     *
     * \param buffer Pointer to buffer to read.
     * \param bufferBitSize Size of the buffer in bits.
     * \param maxArrayPrealloc Maximum preallocation for arrays.
     * \param readLimits Limits which bound the memory created and the depth read while reading.
     */
    explicit BitStreamReader(const uint8_t* buffer, size_t bufferBitSize, BitsTag,
            ArrayPreallocation maxArrayPrealloc = {}, const ReadLimits& readLimits = ReadLimits());

    /**
     * Constructor from bit buffer.
     *
     * \param bitBuffer Bit buffer to read from.
     * \param maxArrayPrealloc Maximum preallocation for arrays.
     * \param readLimits Limits which bound the memory created and the depth read while reading.
     */
    template <typename ALLOC>
    explicit BitStreamReader(const BasicBitBuffer<ALLOC>& bitBuffer, ArrayPreallocation maxArrayPrealloc = {},
            const ReadLimits& readLimits = ReadLimits()) :
            BitStreamReader(bitBuffer.getData(), bitBuffer.getBitSize(), maxArrayPrealloc, readLimits)
    {}

    /**
     * Destructor.
     */
    ~BitStreamReader() = default;

    /**
     * Reads unsigned bits up to 32-bits.
     *
     * \param numBits Number of bits to read.
     *
     * \return Read bits.
     */
    uint32_t readBits(uint8_t numBits = 32);

    /**
     * Reads unsigned bits up to 64-bits.
     *
     * \param numBits Number of bits to read.
     *
     * \return Read bits.
     */
    uint64_t readBits64(uint8_t numBits = 64);

    /**
     * Reads signed bits up to 32-bits.
     *
     * \param numBits Number of bits to read.
     *
     * \return Read bits.
     */
    int32_t readSignedBits(uint8_t numBits = 32);

    /**
     * Reads signed bits up to 64-bits.
     *
     * \param numBits Number of bits to read.
     *
     * \return Read bits.
     */
    int64_t readSignedBits64(uint8_t numBits = 64);

    /**
     * Reads signed variable integer up to 64 bits.
     *
     * \return Read varint64.
     */
    int64_t readVarInt64();

    /**
     * Reads signed variable integer up to 32 bits.
     *
     * \return Read varint32.
     */
    int32_t readVarInt32();

    /**
     * Reads signed variable integer up to 16 bits.
     *
     * \return Read varint16.
     */
    int16_t readVarInt16();

    /**
     * Read unsigned variable integer up to 64 bits.
     *
     * \return Read varuint64.
     */
    uint64_t readVarUInt64();

    /**
     * Read unsigned variable integer up to 32 bits.
     *
     * \return Read varuint32.
     */
    uint32_t readVarUInt32();

    /**
     * Read unsigned variable integer up to 16 bits.
     *
     * \return Read varuint16.
     */
    uint16_t readVarUInt16();

    /**
     * Reads signed variable integer up to 72 bits.
     *
     * \return Read varint.
     */
    int64_t readVarInt();

    /**
     * Read unsigned variable integer up to 72 bits.
     *
     * \return Read varuint.
     */
    uint64_t readVarUInt();

    /**
     * Read variable size integer up to 40 bits.
     *
     * \return Read varsize.
     */
    uint32_t readVarSize();

    /**
     * Reads 16-bit float.
     *
     * \return Read float16.
     */
    float readFloat16();

    /**
     * Reads 32-bit float.
     *
     * \return Read float32.
     */
    float readFloat32();

    /**
     * Reads 64-bit float double.
     *
     * \return Read float64.
     */
    double readFloat64();

    /**
     * Reads bytes.
     *
     * \param alloc Allocator to use.
     *
     * \return Read bytes as a vector.
     */
    template <typename ALLOC = std::allocator<uint8_t>>
    vector<uint8_t, ALLOC> readBytes(const ALLOC& alloc = ALLOC())
    {
        const size_t len = static_cast<size_t>(readVarSize());
        const BitPosType beginBitPosition = getBitPosition();
        if (beginBitPosition + 8ULL * len > getBufferBitSize())
        {
            throw CppRuntimeException("BitStreamReader: Byte array size exceeds available buffer!");
        }
        if ((beginBitPosition & 0x07U) != 0)
        {
            // we are not aligned to byte
            vector<uint8_t, ALLOC> value{alloc};
            value.reserve(len);
            for (size_t i = 0; i < len; ++i)
            {
                value.push_back(readByte());
            }
            return value;
        }
        else
        {
            // we are aligned to byte
            setBitPosition(beginBitPosition + len * 8);
            Span<const uint8_t>::iterator beginIt = m_context.buffer.begin() + beginBitPosition / 8;
            return vector<uint8_t, ALLOC>(beginIt, beginIt + len, alloc);
        }
    }

    /**
     * Reads an UTF-8 string.
     *
     * \param alloc Allocator to use.
     *
     * \return Read string.
     */
    template <typename ALLOC = std::allocator<char>>
    string<ALLOC> readString(const ALLOC& alloc = ALLOC())
    {
        const size_t len = static_cast<size_t>(readVarSize());
        const BitPosType beginBitPosition = getBitPosition();
        if (beginBitPosition + 8ULL * len > getBufferBitSize())
        {
            throw CppRuntimeException("BitStreamReader: String size exceeds available buffer!");
        }
        if ((beginBitPosition & 0x07U) != 0)
        {
            // we are not aligned to byte
            string<ALLOC> value{alloc};
            value.reserve(len);
            for (size_t i = 0; i < len; ++i)
            {
                using char_traits = std::char_traits<char>;
                const char readCharacter =
                        char_traits::to_char_type(static_cast<char_traits::int_type>(readByte()));
                value.push_back(readCharacter);
            }
            return value;
        }
        else
        {
            // we are aligned to byte
            setBitPosition(beginBitPosition + len * 8);
            Span<const uint8_t>::iterator beginIt = m_context.buffer.begin() + beginBitPosition / 8;
            return string<ALLOC>(beginIt, beginIt + len, alloc);
        }
    }

    /**
     * Reads bool as a single bit.
     *
     * \return Read bool value.
     */
    bool readBool();

    /**
     * Reads a bit buffer.
     *
     * \param alloc Allocator to use.
     *
     * \return Read bit buffer.
     */
    template <typename ALLOC = std::allocator<uint8_t>>
    BasicBitBuffer<RebindAlloc<ALLOC, uint8_t>> readBitBuffer(const ALLOC& allocator = ALLOC())
    {
        const size_t bitSize = static_cast<size_t>(readVarSize());
        const BitPosType beginBitPosition = getBitPosition();
        if (beginBitPosition + static_cast<uint64_t>(bitSize) > getBufferBitSize())
        {
            throw CppRuntimeException("BitStreamReader: Bit buffer size exceeds available buffer!");
        }

        const size_t numBytesToRead = bitSize / 8;
        const uint8_t numRestBits = static_cast<uint8_t>(bitSize - numBytesToRead * 8);
        BasicBitBuffer<RebindAlloc<ALLOC, uint8_t>> bitBuffer(bitSize, allocator);
        Span<uint8_t> buffer = bitBuffer.getData();
        const Span<uint8_t>::iterator itEnd = buffer.begin() + numBytesToRead;
        if ((beginBitPosition & 0x07U) != 0)
        {
            // we are not aligned to byte
            for (Span<uint8_t>::iterator it = buffer.begin(); it != itEnd; ++it)
            {
                *it = static_cast<uint8_t>(readBits(8));
            }
        }
        else
        {
            // we are aligned to byte
            setBitPosition(beginBitPosition + numBytesToRead * 8);
            Span<const uint8_t>::const_iterator sourceIt = m_context.buffer.begin() + beginBitPosition / 8;
            (void)std::copy(sourceIt, sourceIt + numBytesToRead, buffer.begin());
        }

        if (numRestBits > 0)
        {
            *itEnd = static_cast<uint8_t>(readBits(numRestBits) << (8U - numRestBits));
        }

        return bitBuffer;
    }

    /**
     * Gets current bit position.
     *
     * \return Current bit position.
     */
    BitPosType getBitPosition() const
    {
        return m_context.bitIndex;
    }

    /**
     * Sets current bit position. Use with caution!
     *
     * \param position New bit position.
     */
    void setBitPosition(BitPosType position);

    /**
     * Moves current bit position to perform the requested bit alignment.
     *
     * \param alignment Size of the alignment in bits.
     */
    void alignTo(size_t alignment);

    /**
     * Gets size of the underlying buffer in bits.
     *
     * \return Buffer bit size.
     */
    size_t getBufferBitSize() const
    {
        return m_context.bufferBitSize;
    }

    /**
     * Gets the maximum initial array capacity in bytes.
     *
     * \return Maximum array preallocation.
     */
    size_t getMaxArrayPreallocation() const
    {
        return m_context.maxArrayPreallocation;
    }

    /**
     * Gets the memory limit in bytes for all arrays read by this reader.
     *
     * \return Memory limit, ReadLimits::UNLIMITED when the limit is switched off.
     */
    uint64_t getMemoryLimit() const
    {
        return m_context.memoryLimit;
    }

    /**
     * Gets the memory in bytes charged against the memory limit so far.
     *
     * \return Charged memory.
     */
    uint64_t getMemoryUsed() const
    {
        return m_context.memoryUsed;
    }

    /**
     * Charges the memory an array read will create against the memory limit.
     *
     * Called once per array, before its first element is created.
     *
     * \param numElements Number of array elements.
     * \param elementSize Size of one array element in memory in bytes.
     *
     * \throw CppRuntimeException When the charged memory would exceed the memory limit.
     */
    void chargeArrayMemory(size_t numElements, size_t elementSize)
    {
        if (numElements == 0)
        {
            return;
        }

        const uint64_t available = m_context.memoryLimit - m_context.memoryUsed;
        if (elementSize != 0 && static_cast<uint64_t>(numElements) > available / elementSize)
        {
            throw CppRuntimeException("BitStreamReader: Memory limit exceeded while reading an array!");
        }
        m_context.memoryUsed += static_cast<uint64_t>(numElements) * elementSize;
    }

    /**
     * Gets the maximum nesting depth of recursive types.
     *
     * \return Maximum depth, ReadLimits::UNLIMITED when the limit is switched off.
     */
    uint64_t getMaxDepth() const
    {
        return m_context.maxDepth;
    }

    /**
     * Gets the current nesting depth of recursive types.
     *
     * \return Number of nesting levels entered and not yet left.
     */
    uint64_t getDepth() const
    {
        return m_context.depth;
    }

    /**
     * Enters one nesting level of a recursive type.
     *
     * Called when the read of a recursive field starts. Each call must be paired with leaveRecursiveRead()
     * when the read ends, use detail::ReadDepthGuard for that.
     *
     * \throw CppRuntimeException When the nesting depth would exceed the maximum depth.
     */
    void enterRecursiveRead()
    {
        if (m_context.depth >= m_context.maxDepth)
        {
            throwDepthLimitExceeded();
        }
        ++m_context.depth;
    }

    /**
     * Leaves one nesting level of a recursive type.
     */
    void leaveRecursiveRead()
    {
        --m_context.depth;
    }

private:
    [[noreturn]] static void throwDepthLimitExceeded();

    uint8_t readByte();

    ReaderContext m_context;
};

namespace detail
{

/**
 * Guard which enters one nesting level of a recursive type for its lifetime.
 *
 * Generated code creates it as the first statement of the read of a recursive field. The level is left
 * when the guard goes out of scope, also by an exception.
 */
class ReadDepthGuard
{
public:
    /**
     * Constructor enters one nesting level.
     *
     * \param in Reader which counts the nesting depth.
     *
     * \throw CppRuntimeException When the nesting depth would exceed the maximum depth.
     */
    explicit ReadDepthGuard(BitStreamReader& in) :
            m_in(in)
    {
        m_in.enterRecursiveRead();
    }

    /**
     * Destructor leaves the nesting level.
     */
    ~ReadDepthGuard()
    {
        m_in.leaveRecursiveRead();
    }

    /**
     * Copying and moving is disallowed!
     * \{
     */
    ReadDepthGuard(const ReadDepthGuard&) = delete;
    ReadDepthGuard& operator=(const ReadDepthGuard&) = delete;

    ReadDepthGuard(ReadDepthGuard&&) = delete;
    ReadDepthGuard& operator=(ReadDepthGuard&&) = delete;
    /**
     * \}
     */

private:
    BitStreamReader& m_in;
};

} // namespace detail

} // namespace zserio

#endif // ifndef ZSERIO_BIT_STREAM_READER_H_INC
