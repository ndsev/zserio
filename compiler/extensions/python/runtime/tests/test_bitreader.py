import unittest

from zserio.bitbuffer import BitBuffer
from zserio.bitreader import BitStreamReader
from zserio.bitsizeof import INT64_MIN
from zserio.exception import PythonRuntimeException
from zserio import readlimits
from zserio.readlimits import ReadLimits


class BitStreamReaderTest(unittest.TestCase):

    def test_constructor(self):
        reader = BitStreamReader(bytes([0xAE, 0xEA, 0x80]), 17)
        self.assertEqual(0xAE, reader.read_bits(8))
        self.assertEqual(0xEA, reader.read_bits(8))
        self.assertEqual(0x01, reader.read_bits(1))
        with self.assertRaises(PythonRuntimeException):
            reader.read_bits(1)  # no more bits available

    def test_bitsizes_in_last_byte(self):
        buffer = bytes([0xAE, 0xEA, 0x81])
        for bitsize in range(17, 25):
            num_last_bits = bitsize - 16
            last_bits = buffer[2] >> (8 - num_last_bits)

            reader = BitStreamReader(buffer, bitsize)
            self.assertEqual(bitsize, reader.buffer_bitsize)
            self.assertEqual(0xAEEA, reader.read_bits(16))
            self.assertEqual(last_bits, reader.read_bits(num_last_bits))
            with self.assertRaises(PythonRuntimeException):
                reader.read_bits(1)  # no more bits available

            bitbuffer_reader = BitStreamReader.from_bitbuffer(BitBuffer(buffer, bitsize))
            self.assertEqual(bitsize, bitbuffer_reader.buffer_bitsize)
            self.assertEqual(0xAEEA, bitbuffer_reader.read_bits(16))
            self.assertEqual(last_bits, bitbuffer_reader.read_bits(num_last_bits))

    def test_constructor_wrong_bitsize(self):
        with self.assertRaises(PythonRuntimeException):
            BitStreamReader(bytes([0xAE]), 9)

    def test_from_bitbuffer(self):
        bitbuffer = BitBuffer(bytes([0xAE, 0xEA, 0x80]), 17)
        reader = BitStreamReader.from_bitbuffer(bitbuffer)
        self.assertEqual(bitbuffer.bitsize, reader.buffer_bitsize)
        self.assertEqual(0xAEE, reader.read_bits(12))
        self.assertEqual(0x0A, reader.read_bits(4))
        self.assertEqual(0x01, reader.read_bits(1))
        with self.assertRaises(PythonRuntimeException):
            reader.read_bits(1)

    def test_from_bitbuffer_overflow(self):
        bitbuffer = BitBuffer(bytes([0xFF, 0xFF, 0xF0]), 19)
        reader = BitStreamReader.from_bitbuffer(bitbuffer)
        self.assertEqual(bitbuffer.bitsize, reader.buffer_bitsize)
        with self.assertRaises(PythonRuntimeException):
            reader.read_bits(20)

    def test_read_unaligned_data(self):
        # number expected to read at offset
        test_value = 123

        for offset in range(65):
            buffer = bytearray((8 + offset + 7) // 8)

            # write test value at offset to data buffer
            buffer[offset // 8] = test_value >> (offset % 8)
            if offset % 8 != 0:  # don't write behind the buffer
                buffer[offset // 8 + 1] = 0xFF & test_value << (8 - offset % 8)

            bitbuffer = BitBuffer(buffer, 8 + offset)
            reader = BitStreamReader.from_bitbuffer(bitbuffer)

            # read offset bits
            if offset > 0:
                self.assertEqual(0, reader.read_bits(offset))

            # read magic number
            self.assertEqual(test_value, reader.read_bits(8), msg="Offset: " + str(offset))

            # check eof
            with self.assertRaises(PythonRuntimeException):
                reader.read_bits(1)

    def test_read_bits(self):
        data = [0, 1, 255, 128, 127]
        reader = BitStreamReader(bytes(data))
        for byte in data:
            self.assertEqual(byte, reader.read_bits(8))

        for numbits in [-1, 0, 65]:
            with self.assertRaises(PythonRuntimeException, msg=f"numbits={numbits}"):
                reader.read_bits(numbits)

        with self.assertRaises(PythonRuntimeException):
            reader.read_bits(1)  # no more bits available

    def test_read_signed_bits(self):
        data = [0, 0xFF, 1, 127, 0x80]
        reader = BitStreamReader(bytes(data))
        self.assertEqual(0, reader.read_signed_bits(8))
        self.assertEqual(-1, reader.read_signed_bits(8))  # 0xff == -1
        self.assertEqual(1, reader.read_signed_bits(8))
        self.assertEqual(127, reader.read_signed_bits(8))
        self.assertEqual(-128, reader.read_signed_bits(8))  # 0x80 == -128

        for numbits in [-1, 0, 65]:
            with self.assertRaises(PythonRuntimeException, msg=f"numbits={numbits}"):
                reader.read_signed_bits(numbits)

        with self.assertRaises(PythonRuntimeException):
            reader.read_signed_bits(1)  # no more bits available

    def test_read_varint16(self):
        reader = BitStreamReader(bytes(1))
        self.assertEqual(0, reader.read_varint16())
        self.assertEqual(8, reader.bitposition)
        with self.assertRaises(PythonRuntimeException):
            reader.read_varint16()

    def test_read_varint32(self):
        reader = BitStreamReader(bytes(1))
        self.assertEqual(0, reader.read_varint32())
        self.assertEqual(8, reader.bitposition)
        with self.assertRaises(PythonRuntimeException):
            reader.read_varint32()

    def test_read_varint64(self):
        reader = BitStreamReader(bytes(1))
        self.assertEqual(0, reader.read_varint64())
        self.assertEqual(8, reader.bitposition)
        with self.assertRaises(PythonRuntimeException):
            reader.read_varint64()

    def test_read_varint(self):
        reader = BitStreamReader(b"\x00\x80")
        self.assertEqual(0, reader.read_varint())
        self.assertEqual(8, reader.bitposition)
        self.assertEqual(INT64_MIN, reader.read_varint())
        self.assertEqual(16, reader.bitposition)
        with self.assertRaises(PythonRuntimeException):
            reader.read_varint()

    def test_read_varuint16(self):
        reader = BitStreamReader(bytes(1))
        self.assertEqual(0, reader.read_varuint16())
        self.assertEqual(8, reader.bitposition)
        with self.assertRaises(PythonRuntimeException):
            reader.read_varuint16()

    def test_read_varuint32(self):
        reader = BitStreamReader(bytes(1))
        self.assertEqual(0, reader.read_varuint32())
        self.assertEqual(8, reader.bitposition)
        with self.assertRaises(PythonRuntimeException):
            reader.read_varuint32()

    def test_read_varuint64(self):
        reader = BitStreamReader(bytes(1))
        self.assertEqual(0, reader.read_varuint64())
        self.assertEqual(8, reader.bitposition)
        with self.assertRaises(PythonRuntimeException):
            reader.read_varuint64()

    def test_read_varuint(self):
        reader = BitStreamReader(bytes(1))
        self.assertEqual(0, reader.read_varuint())
        self.assertEqual(8, reader.bitposition)
        with self.assertRaises(PythonRuntimeException):
            reader.read_varuint()

    def test_read_varsize(self):
        # overflow, 2^32 - 1 is too much (b'\x83\xFF\xFF\xFF\xFF') is the maximum)
        reader = BitStreamReader(b"\x87\xFF\xFF\xFF\xFF")
        with self.assertRaises(PythonRuntimeException):
            reader.read_varsize()

        # overflow, 2^36 - 1 is too much (b'\x83\xFF\xFF\xFF\xFF') is the maximum)
        reader = BitStreamReader(b"\xFF\xFF\xFF\xFF\xFF")
        with self.assertRaises(PythonRuntimeException):
            reader.read_varsize()

    def test_read_float16(self):
        reader = BitStreamReader(bytes(2))
        self.assertEqual(0.0, reader.read_float16())
        self.assertEqual(16, reader.bitposition)
        with self.assertRaises(PythonRuntimeException):
            reader.read_float16()

    def test_read_float32(self):
        reader = BitStreamReader(bytes(4))
        self.assertEqual(0.0, reader.read_float32())
        self.assertEqual(32, reader.bitposition)
        with self.assertRaises(PythonRuntimeException):
            reader.read_float32()

    def test_read_float64(self):
        reader = BitStreamReader(bytes(8))
        self.assertEqual(0.0, reader.read_float64())
        self.assertEqual(64, reader.bitposition)
        with self.assertRaises(PythonRuntimeException):
            reader.read_float64()

    def test_read_string(self):
        reader = BitStreamReader(bytes(b"\x01\x41"))
        self.assertEqual("A", reader.read_string())
        self.assertEqual(16, reader.bitposition)
        with self.assertRaises(PythonRuntimeException):
            reader.read_string()

    def test_read_bool(self):
        reader = BitStreamReader(bytes(b"\xA8"))
        self.assertEqual(True, reader.read_bool())
        self.assertEqual(False, reader.read_bool())
        self.assertEqual(True, reader.read_bool())
        self.assertEqual(False, reader.read_bool())
        self.assertEqual(True, reader.read_bool())
        self.assertEqual(False, reader.read_bool())
        self.assertEqual(False, reader.read_bool())
        self.assertEqual(False, reader.read_bool())
        with self.assertRaises(PythonRuntimeException):
            reader.read_bool()

    def test_read_bitbuffer(self):
        reader = BitStreamReader(bytes(b"\x0B\xAB\xE1\xE0\x1F\xC0"))
        self.assertEqual(BitBuffer(bytes([0xAB, 0xE0]), 11), reader.read_bitbuffer())
        self.assertEqual(BitBuffer(bytes([0x00, 0xFE]), 15), reader.read_bitbuffer())
        with self.assertRaises(PythonRuntimeException):
            reader.read_bitbuffer()

    def test_bitposition(self):
        reader = BitStreamReader(bytes(1), 7)
        reader.bitposition = 0
        self.assertEqual(0, reader.bitposition)
        reader.bitposition = 7
        self.assertEqual(7, reader.bitposition)

        with self.assertRaises(PythonRuntimeException):
            reader.bitposition = 8
        with self.assertRaises(PythonRuntimeException):
            reader.bitposition = -1

        reader.bitposition = 0
        self.assertEqual(0, reader.bitposition)

    def test_alignto(self):
        reader = BitStreamReader(bytes(1))
        reader.alignto(1)
        self.assertEqual(0, reader.bitposition)
        reader.read_bits(1)
        self.assertEqual(1, reader.bitposition)
        reader.alignto(1)
        self.assertEqual(1, reader.bitposition)
        reader.alignto(4)
        self.assertEqual(4, reader.bitposition)

    def test_invalid_varsize(self):
        reader = BitStreamReader(bytes([0x7F, 0, 0, 0, 0]))  # varSize bigger than buffer size
        with self.assertRaises(PythonRuntimeException):
            reader.read_bytes()
        reader.bitposition = 0
        with self.assertRaises(PythonRuntimeException):
            reader.read_string()
        reader.bitposition = 0
        with self.assertRaises(PythonRuntimeException):
            reader.read_bitbuffer()


class BitStreamReaderReadLimitsTest(unittest.TestCase):

    def test_default_memory_limit(self):
        reader = BitStreamReader(bytes(16))
        self.assertEqual(readlimits.DEFAULT_MEMORY_LIMIT_MIN, reader.memory_limit)
        self.assertEqual(0, reader.memory_used)

        big_buffer_size = readlimits.DEFAULT_MEMORY_LIMIT_MIN // readlimits.DEFAULT_MEMORY_LIMIT_FACTOR + 1
        reader = BitStreamReader(bytes(big_buffer_size))
        self.assertEqual(readlimits.DEFAULT_MEMORY_LIMIT_FACTOR * big_buffer_size, reader.memory_limit)

    def test_constructors_with_read_limits(self):
        read_limits = ReadLimits()
        read_limits.set_memory_limit(1000)
        data = bytes([0xAE, 0xEA, 0x80])

        reader = BitStreamReader(data, read_limits=read_limits)
        self.assertEqual(1000, reader.memory_limit)
        self.assertEqual(0xAEEA80, reader.read_bits(24))

        reader = BitStreamReader(data, 17, read_limits=read_limits)
        self.assertEqual(1000, reader.memory_limit)
        self.assertEqual(17, reader.buffer_bitsize)

        reader = BitStreamReader.from_bitbuffer(BitBuffer(data, 17), read_limits=read_limits)
        self.assertEqual(1000, reader.memory_limit)
        self.assertEqual(17, reader.buffer_bitsize)

        read_limits.set_memory_limit(ReadLimits.UNLIMITED)
        reader = BitStreamReader(data, read_limits=read_limits)
        self.assertEqual(ReadLimits.UNLIMITED, reader.memory_limit)

    def test_from_file_with_read_limits(self):
        read_limits = ReadLimits()
        read_limits.set_memory_limit(1000)
        filename = "BitStreamReaderReadLimitsTest.bin"
        with open(filename, "wb") as file:
            file.write(bytes([0xAE, 0xEA, 0x80]))

        reader = BitStreamReader.from_file(filename, read_limits=read_limits)
        self.assertEqual(1000, reader.memory_limit)
        self.assertEqual(0xAEEA80, reader.read_bits(24))

        reader = BitStreamReader.from_file(filename)
        self.assertEqual(readlimits.DEFAULT_MEMORY_LIMIT_MIN, reader.memory_limit)

    def test_charge_array_memory(self):
        read_limits = ReadLimits()
        read_limits.set_memory_limit(100)
        reader = BitStreamReader(bytes(16), read_limits=read_limits)

        reader.charge_array_memory(10, 4)
        self.assertEqual(40, reader.memory_used)
        reader.charge_array_memory(0, 4)
        self.assertEqual(40, reader.memory_used)
        reader.charge_array_memory(-1, 4)
        self.assertEqual(40, reader.memory_used)
        reader.charge_array_memory(1000, 0)
        self.assertEqual(40, reader.memory_used)
        reader.charge_array_memory(15, 4)
        self.assertEqual(100, reader.memory_used)

        # the charge is not changed by setting the bit position back
        reader.bitposition = 0
        self.assertEqual(100, reader.memory_used)

        with self.assertRaises(PythonRuntimeException) as context:
            reader.charge_array_memory(1, 1)
        self.assertEqual(
            "BitStreamReader: Memory limit exceeded while reading an array!", str(context.exception)
        )
        self.assertEqual(100, reader.memory_used)

    def test_charge_array_memory_unlimited(self):
        read_limits = ReadLimits()
        read_limits.set_memory_limit(ReadLimits.UNLIMITED)
        reader = BitStreamReader(bytes(16), read_limits=read_limits)

        reader.charge_array_memory(2**31 - 1, 2**32)
        self.assertEqual((2**31 - 1) * 2**32, reader.memory_used)

    def test_factories_with_older_subclass(self):
        class OlderReader(BitStreamReader):
            # constructor as written before the read limits existed
            def __init__(self, buffer, bitsize=None):
                super().__init__(buffer, bitsize)

        reader = OlderReader.from_bitbuffer(BitBuffer(bytes([0xAE, 0xEA, 0x80]), 17))
        self.assertEqual(0xAEE, reader.read_bits(12))

        filename = "BitStreamReaderOlderSubclassTest.bin"
        with open(filename, "wb") as file:
            file.write(bytes([0xAE, 0xEA, 0x80]))
        reader = OlderReader.from_file(filename)
        self.assertEqual(0xAEEA80, reader.read_bits(24))

    def test_default_max_depth(self):
        reader = BitStreamReader(bytes(16))
        self.assertEqual(readlimits.DEFAULT_MAX_DEPTH, reader.max_depth)
        self.assertEqual(0, reader.depth)

    def test_constructors_with_max_depth(self):
        read_limits = ReadLimits()
        read_limits.set_max_depth(10)
        data = bytes([0xAE, 0xEA, 0x80])

        self.assertEqual(10, BitStreamReader(data, read_limits=read_limits).max_depth)
        self.assertEqual(10, BitStreamReader(data, 17, read_limits=read_limits).max_depth)
        reader = BitStreamReader.from_bitbuffer(BitBuffer(data, 17), read_limits=read_limits)
        self.assertEqual(10, reader.max_depth)

        read_limits.set_max_depth(ReadLimits.UNLIMITED)
        self.assertEqual(ReadLimits.UNLIMITED, BitStreamReader(data, read_limits=read_limits).max_depth)

    def test_recursive_read_zero_max_depth(self):
        read_limits = ReadLimits()
        read_limits.set_max_depth(0)
        reader = BitStreamReader(bytes(16), read_limits=read_limits)

        self.assertEqual(0, reader.max_depth)
        with self.assertRaises(PythonRuntimeException):
            reader.enter_recursive_read()
        self.assertEqual(0, reader.depth)

    def test_recursive_read(self):
        read_limits = ReadLimits()
        read_limits.set_max_depth(2)
        reader = BitStreamReader(bytes(16), read_limits=read_limits)

        reader.enter_recursive_read()
        self.assertEqual(1, reader.depth)
        reader.enter_recursive_read()
        self.assertEqual(2, reader.depth)

        with self.assertRaises(PythonRuntimeException) as context:
            reader.enter_recursive_read()
        self.assertEqual(
            "BitStreamReader: Depth limit exceeded while reading a recursive type!", str(context.exception)
        )
        self.assertEqual(2, reader.depth)

        reader.leave_recursive_read()
        self.assertEqual(1, reader.depth)
        reader.enter_recursive_read()
        self.assertEqual(2, reader.depth)
        reader.leave_recursive_read()
        reader.leave_recursive_read()
        self.assertEqual(0, reader.depth)

    def test_recursive_read_unlimited(self):
        read_limits = ReadLimits()
        read_limits.set_max_depth(ReadLimits.UNLIMITED)
        reader = BitStreamReader(bytes(16), read_limits=read_limits)

        # more levels than the shipped default allows
        num_levels = 300
        for _ in range(num_levels):
            reader.enter_recursive_read()
        self.assertEqual(num_levels, reader.depth)
        for _ in range(num_levels):
            reader.leave_recursive_read()
        self.assertEqual(0, reader.depth)
