#ifndef ZSERIO_BITPOSITION_UTIL_H_INC
#define ZSERIO_BITPOSITION_UTIL_H_INC

#include "zserio/Types.h"

namespace zserio
{

/**
 * Aligns the bit size to the given alignment value.
 *
 * \param alignmentValue Value to align.
 * \param bitPosition Current bit position where to apply alignment.
 *
 * \return Aligned bit position.
 */
inline constexpr size_t alignTo(size_t alignmentValue, size_t bitPosition)
{
    return (bitPosition > 0 && alignmentValue != 0)
            ? (((bitPosition - 1) / alignmentValue) + 1) * alignmentValue
            : bitPosition;
}

/**
 * Converts the bit size to the number of bytes which hold it, rounded up.
 *
 * Unlike "(bitSize + 7) / 8", the conversion cannot wrap around, so it is exact for every bit size.
 *
 * \param bitSize Size in bits to convert.
 *
 * \return Size in bytes.
 */
inline constexpr size_t bitSizeToByteSize(size_t bitSize)
{
    return bitSize / 8 + (bitSize % 8 != 0 ? 1 : 0);
}

} // namespace zserio

#endif // ifndef ZSERIO_BITPOSITION_UTIL_H_INC
