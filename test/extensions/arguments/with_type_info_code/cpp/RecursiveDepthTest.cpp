#include "gtest/gtest.h"
#include "with_type_info_code/RecursiveChoice.h"
#include "with_type_info_code/RecursiveUnion.h"
#include "zserio/RebindAlloc.h"
#include "zserio/SerializeUtil.h"

namespace with_type_info_code
{

using allocator_type = RecursiveUnion::allocator_type;
template <typename T>
using vector_type = zserio::vector<T, allocator_type>;

namespace
{

// a chain of unions, each one selecting the array which holds the next one, the last one selecting the number
RecursiveUnion createUnionChain(size_t numNested)
{
    RecursiveUnion recursiveUnion;
    recursiveUnion.setFieldU32(13);
    for (size_t i = 0; i < numNested; ++i)
    {
        vector_type<RecursiveUnion> recursive;
        recursive.push_back(std::move(recursiveUnion));
        RecursiveUnion parent;
        parent.setRecursive(std::move(recursive));
        recursiveUnion = std::move(parent);
    }

    return recursiveUnion;
}

// a choice with the arguments (true, true) holds an array of choices (true, false), which hold an array of
// choices (false, false), which hold the number
RecursiveChoice createChoice()
{
    RecursiveChoice leaf;
    leaf.setFieldU32(13);
    vector_type<RecursiveChoice> leaves;
    leaves.push_back(std::move(leaf));

    RecursiveChoice middle;
    middle.setRecursive(std::move(leaves));
    vector_type<RecursiveChoice> middles;
    middles.push_back(std::move(middle));

    RecursiveChoice recursiveChoice;
    recursiveChoice.setRecursive(std::move(middles));
    return recursiveChoice;
}

} // namespace

TEST(RecursiveDepthTest, unionReadMaxDepth)
{
    // the array of each union which selects it is one level
    const size_t numNested = 10;
    RecursiveUnion recursiveUnion = createUnionChain(numNested);
    const auto buffer = zserio::serialize(recursiveUnion);

    zserio::ReadLimits readLimits;
    readLimits.setMaxDepth(numNested);
    ASSERT_EQ(recursiveUnion, zserio::deserialize<RecursiveUnion>(buffer, readLimits));

    readLimits.setMaxDepth(numNested - 1);
    ASSERT_THROW(zserio::deserialize<RecursiveUnion>(buffer, readLimits), zserio::CppRuntimeException);
}

TEST(RecursiveDepthTest, choiceReadMaxDepth)
{
    // the arguments bound the nesting: both arrays are one level each
    RecursiveChoice recursiveChoice = createChoice();
    const auto buffer = zserio::serialize(recursiveChoice, true, true);

    zserio::ReadLimits readLimits;
    readLimits.setMaxDepth(2);
    ASSERT_EQ(recursiveChoice, zserio::deserialize<RecursiveChoice>(buffer, readLimits, true, true));

    readLimits.setMaxDepth(1);
    ASSERT_THROW(
            zserio::deserialize<RecursiveChoice>(buffer, readLimits, true, true), zserio::CppRuntimeException);
}

} // namespace with_type_info_code
