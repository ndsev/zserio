#include "zserio/ReadLimits.h"

// The default limits are compiled into the runtime library only, so that a different value in another
// translation unit cannot give the class two definitions. Set them when the runtime library is built.

// the value of the part, 0 included, or -1 for no limit; any other value gives the built-in default
#ifndef ZSERIO_READ_MEMORY_LIMIT_MIN
    #define ZSERIO_READ_MEMORY_LIMIT_MIN 67108864 // 64 MiB
#endif

#ifndef ZSERIO_READ_MEMORY_LIMIT_FACTOR
    #define ZSERIO_READ_MEMORY_LIMIT_FACTOR 1024
#endif

namespace zserio
{

// definition is needed for odr-use before C++17, where static constexpr data members are not inline yet
#if __cplusplus < 201703L
constexpr uint64_t ReadLimits::UNLIMITED;
constexpr uint64_t ReadLimits::BUILTIN_MEMORY_LIMIT_MIN;
constexpr uint64_t ReadLimits::BUILTIN_MEMORY_LIMIT_FACTOR;
#endif

// -1 is signed, the definitions are converted explicitly so that no sign conversion is left to the compiler
const uint64_t ReadLimits::DEFAULT_MEMORY_LIMIT_MIN = detail::calcDefaultMemoryLimitPart(
        static_cast<int64_t>(ZSERIO_READ_MEMORY_LIMIT_MIN), ReadLimits::BUILTIN_MEMORY_LIMIT_MIN);
const uint64_t ReadLimits::DEFAULT_MEMORY_LIMIT_FACTOR = detail::calcDefaultMemoryLimitPart(
        static_cast<int64_t>(ZSERIO_READ_MEMORY_LIMIT_FACTOR), ReadLimits::BUILTIN_MEMORY_LIMIT_FACTOR);

} // namespace zserio
