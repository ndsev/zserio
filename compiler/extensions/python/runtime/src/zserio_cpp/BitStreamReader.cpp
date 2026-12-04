#include "BitStreamReader.h"

#include "zserio/BitPositionUtil.h"

namespace
{

// converts python read limits (zserio.ReadLimits or None) to C++ read limits for a buffer of the given size,
// the python limits are used for the defaults as well, so that both implementations honor the same settings
zserio::ReadLimits toCppReadLimits(const py::object& optionalReadLimits, size_t bufferByteSize)
{
    const py::object pythonReadLimits = optionalReadLimits.is(py::none())
            ? py::module_::import("zserio.readlimits").attr("ReadLimits")()
            : optionalReadLimits;
    const uint64_t memoryLimit = pythonReadLimits.attr("get_memory_limit")(bufferByteSize).cast<uint64_t>();

    // a limit of 0 bytes (only the factor is set and the buffer is empty) must not switch the C++ limit off,
    // 1 byte refuses every charge as 0 bytes does, because python charges at least 24 bytes per element
    zserio::ReadLimits readLimits;
    readLimits.setMemoryLimit(memoryLimit == 0 ? 1 : memoryLimit);
    // the python maximum depth is never 0, UNLIMITED is the maximum value of uint64_t in both implementations
    readLimits.setMaxDepth(pythonReadLimits.attr("get_max_depth")().cast<uint64_t>());

    return readLimits;
}

std::unique_ptr<zserio::BitStreamReader> bitStreamReaderInit(const py::buffer_info& bufferInfo,
            py::object optionalBitSize, const py::object& optionalReadLimits)
{
    const uint8_t* buffer = static_cast<const uint8_t*>(bufferInfo.ptr);
    const size_t bufferByteSize = static_cast<size_t>(bufferInfo.size);
    const zserio::ReadLimits readLimits = toCppReadLimits(optionalReadLimits, bufferByteSize);
    if (!optionalBitSize.is(py::none()))
    {
        const size_t bitSize = optionalBitSize.cast<size_t>();
        if (zserio::bitSizeToByteSize(bitSize) > bufferByteSize)
            throw zserio::CppRuntimeException("BitStreamReader: Bit size out of range for given buffer!");

        return std::make_unique<zserio::BitStreamReader>(
                buffer, bitSize, zserio::BitsTag(), zserio::ArrayPreallocation(), readLimits);
    }
    else
    {
        return std::make_unique<zserio::BitStreamReader>(
                buffer, bufferByteSize, zserio::ArrayPreallocation(), readLimits);
    }
}

} // namespace

namespace zserio_cpp
{

void pybindBitStreamReader(py::module_ module)
{
    py::class_<zserio::BitStreamReader>(module, "BitStreamReader")
            .def(py::init([](const py::object& buffer, py::object bitsize, const py::object& readLimits) {
                return bitStreamReaderInit(py::buffer(buffer).request(), bitsize, readLimits);
            }), py::arg("buffer"), py::arg("bitsize") = py::none(), py::kw_only(),
                    py::arg("read_limits") = py::none(), py::keep_alive<1, 2>())
            .def_static("from_bitbuffer", [](const zserio::BitBuffer& bitBuffer, const py::object& readLimits){
                return std::make_unique<zserio::BitStreamReader>(bitBuffer, zserio::ArrayPreallocation(),
                        toCppReadLimits(readLimits, bitBuffer.getByteSize()));
            }, py::arg("bitbuffer"), py::kw_only(), py::arg("read_limits") = py::none(), py::keep_alive<0, 1>())
            .def("read_bits", [](zserio::BitStreamReader& self, py::int_ numbits){
                return self.readBits64(numbits.cast<uint8_t>());
            })
            .def("read_signed_bits", [](zserio::BitStreamReader& self, py::int_ numbits){
                return self.readSignedBits64(numbits.cast<uint8_t>());
            })
            .def("read_bits_unchecked", [](zserio::BitStreamReader& self, py::int_ numbits){
                return self.readBits64(numbits.cast<uint8_t>());
            })
            .def("read_signed_bits_unchecked", [](zserio::BitStreamReader& self, py::int_ numbits){
                return self.readSignedBits64(numbits.cast<uint8_t>());
            })
            .def("read_varint16", &zserio::BitStreamReader::readVarInt16)
            .def("read_varint32", &zserio::BitStreamReader::readVarInt32)
            .def("read_varint64", &zserio::BitStreamReader::readVarInt64)
            .def("read_varint", &zserio::BitStreamReader::readVarInt)
            .def("read_varuint16", &zserio::BitStreamReader::readVarUInt16)
            .def("read_varuint32", &zserio::BitStreamReader::readVarUInt32)
            .def("read_varuint64", &zserio::BitStreamReader::readVarUInt64)
            .def("read_varuint", &zserio::BitStreamReader::readVarUInt)
            .def("read_varsize", &zserio::BitStreamReader::readVarSize)
            .def("read_float16", &zserio::BitStreamReader::readFloat16)
            .def("read_float32", &zserio::BitStreamReader::readFloat32)
            .def("read_float64", &zserio::BitStreamReader::readFloat64)
            .def("read_bytes", [](zserio::BitStreamReader& self){
                auto bytes = self.readBytes();
                return py::bytearray(reinterpret_cast<char*>(bytes.data()), bytes.size());
            })
            .def("read_string", [](zserio::BitStreamReader& self){
                return self.readString();
            })
            .def("read_bool", &zserio::BitStreamReader::readBool)
            .def("read_bitbuffer", [](zserio::BitStreamReader& self) {
                return self.readBitBuffer();
            })
            .def("alignto", [](zserio::BitStreamReader& self, py::int_ alignment) {
                self.alignTo(alignment.cast<size_t>());
            })
            .def_property("bitposition",
                    &zserio::BitStreamReader::getBitPosition,
                    [](zserio::BitStreamReader& self, py::int_ bitposition) {
                        self.setBitPosition(bitposition.cast<zserio::BitStreamReader::BitPosType>());
                    })
            .def_property_readonly("buffer_bitsize",
                    &zserio::BitStreamReader::getBufferBitSize)
            .def_property_readonly("memory_limit",
                    &zserio::BitStreamReader::getMemoryLimit)
            .def_property_readonly("memory_used",
                    &zserio::BitStreamReader::getMemoryUsed)
            .def("charge_array_memory", [](zserio::BitStreamReader& self, py::int_ numElements,
                    py::int_ elementSize) {
                // negative counts are not charged, as in the python implementation
                if (numElements.cast<int64_t>() <= 0 || elementSize.cast<int64_t>() <= 0)
                    return;
                self.chargeArrayMemory(numElements.cast<size_t>(), elementSize.cast<size_t>());
            })
            .def_property_readonly("max_depth",
                    &zserio::BitStreamReader::getMaxDepth)
            .def_property_readonly("depth",
                    &zserio::BitStreamReader::getDepth)
            .def("enter_recursive_read", &zserio::BitStreamReader::enterRecursiveRead)
            .def("leave_recursive_read", &zserio::BitStreamReader::leaveRecursiveRead)
            ;
}

} // namespace zserio_cpp
