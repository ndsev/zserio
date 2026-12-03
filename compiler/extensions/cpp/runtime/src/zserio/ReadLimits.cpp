#include "zserio/ReadLimits.h"

namespace zserio
{

// definitions are needed for odr-use before C++17, where static constexpr data members are not inline yet
#if __cplusplus < 201703L
constexpr uint64_t ReadLimits::UNLIMITED;
constexpr uint64_t ReadLimits::DEFAULT_MEMORY_LIMIT_MIN;
constexpr uint64_t ReadLimits::DEFAULT_MEMORY_LIMIT_FACTOR;
constexpr uint64_t ReadLimits::DEFAULT_MAX_DEPTH;
#endif

} // namespace zserio
