#include "zserio/ReadLimits.h"

// The default limits are compiled into the runtime library only, so that a different value in another
// translation unit cannot give the class two definitions. Set them when the runtime library is built.

#ifndef ZSERIO_READ_MEMORY_LIMIT_MIN
    #define ZSERIO_READ_MEMORY_LIMIT_MIN 67108864ULL // 64 MiB
#endif

#ifndef ZSERIO_READ_MEMORY_LIMIT_FACTOR
    #define ZSERIO_READ_MEMORY_LIMIT_FACTOR 1024ULL
#endif

// the maximum number of levels, 0 included, or -1 for no limit; any other value gives the built-in default
#ifndef ZSERIO_READ_MAX_DEPTH
    #define ZSERIO_READ_MAX_DEPTH 256
#endif

namespace zserio
{

namespace
{

// -1 is signed, the definition is converted explicitly so that no sign conversion is left to the compiler; the
// constant is evaluated at compile time, so that the default is set before any static initialization uses it
constexpr uint64_t DEFAULT_MAX_DEPTH_VALUE =
        detail::calcDefaultMaxDepth(static_cast<int64_t>(ZSERIO_READ_MAX_DEPTH), ReadLimits::BUILTIN_MAX_DEPTH);

} // namespace

// definition is needed for odr-use before C++17, where static constexpr data members are not inline yet
#if __cplusplus < 201703L
constexpr uint64_t ReadLimits::UNLIMITED;
constexpr uint64_t ReadLimits::BUILTIN_MAX_DEPTH;
#endif

const uint64_t ReadLimits::DEFAULT_MEMORY_LIMIT_MIN = ZSERIO_READ_MEMORY_LIMIT_MIN;
const uint64_t ReadLimits::DEFAULT_MEMORY_LIMIT_FACTOR = ZSERIO_READ_MEMORY_LIMIT_FACTOR;
const uint64_t ReadLimits::DEFAULT_MAX_DEPTH = DEFAULT_MAX_DEPTH_VALUE;

} // namespace zserio
