#include "gtest/gtest.h"
#include "templates/templated_struct_recursion/TemplatedStructRecursion.h"
#include "zserio/RebindAlloc.h"
#include "zserio/SerializeUtil.h"

namespace templates
{
namespace templated_struct_recursion
{

using allocator_type = TemplatedStructRecursion::allocator_type;
template <typename T>
using vector_type = zserio::vector<T, allocator_type>;

TEST(TemplatedStructRecursionTest, writeRead)
{
    TemplatedStructRecursion templatedStructRecursion;
    templatedStructRecursion.getRecursiveTemplate().setData(vector_type<uint32_t>{{1, 2, 3}});
    templatedStructRecursion.getRecursiveTemplate().setRecursiveTemplate(RecursiveTemplate_uint32{
            vector_type<uint32_t>{2, 3, 4},
            RecursiveTemplate_uint32{vector_type<uint32_t>{}, // lengthof(data) == 0 -> end of recursion
                    zserio::NullOpt}});

    zserio::BitBuffer bitBuffer = zserio::BitBuffer(1024 * 8);
    zserio::BitStreamWriter writer(bitBuffer);
    templatedStructRecursion.write(writer);

    zserio::BitStreamReader reader(writer.getWriteBuffer(), writer.getBitPosition(), zserio::BitsTag());
    TemplatedStructRecursion readTemplatedStructRecursion(reader);

    ASSERT_TRUE(templatedStructRecursion == readTemplatedStructRecursion);
}

namespace
{

// a chain of instances of the template, each one holding the next one while its data is not empty
TemplatedStructRecursion createChain(size_t numNested)
{
    RecursiveTemplate_uint32 recursiveTemplate;
    recursiveTemplate.setData(vector_type<uint32_t>());
    for (size_t i = 0; i < numNested; ++i)
    {
        RecursiveTemplate_uint32 parent;
        parent.setData(vector_type<uint32_t>{static_cast<uint32_t>(i)});
        parent.setRecursiveTemplate(std::move(recursiveTemplate));
        recursiveTemplate = std::move(parent);
    }

    TemplatedStructRecursion templatedStructRecursion;
    templatedStructRecursion.setRecursiveTemplate(std::move(recursiveTemplate));
    return templatedStructRecursion;
}

} // namespace

TEST(TemplatedStructRecursionTest, readMaxDepth)
{
    // each nested instance of the template is one level
    const size_t numNested = 10;
    TemplatedStructRecursion templatedStructRecursion = createChain(numNested);
    const auto buffer = zserio::serialize(templatedStructRecursion);

    zserio::ReadLimits readLimits;
    readLimits.setMaxDepth(numNested);
    ASSERT_EQ(templatedStructRecursion, zserio::deserialize<TemplatedStructRecursion>(buffer, readLimits));

    readLimits.setMaxDepth(numNested - 1);
    ASSERT_THROW(
            zserio::deserialize<TemplatedStructRecursion>(buffer, readLimits), zserio::CppRuntimeException);
}

} // namespace templated_struct_recursion
} // namespace templates
