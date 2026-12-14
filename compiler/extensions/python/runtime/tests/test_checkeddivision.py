import unittest

from zserio.checkeddivision import checked_divide, checked_modulo
from zserio.exception import PythonRuntimeException


class CheckedDivisionTest(unittest.TestCase):

    def test_checked_divide_int(self):
        self.assertEqual(10 / 3, checked_divide(10, 3))
        self.assertEqual(-7 / 2, checked_divide(-7, 2))
        self.assertEqual(7 / -2, checked_divide(7, -2))
        self.assertEqual(int(-7 / 2), int(checked_divide(-7, 2)))
        self.assertEqual(int(-(2**31) / -1), int(checked_divide(-(2**31), -1)))
        self.assertEqual(int(-(2**63) / -1), int(checked_divide(-(2**63), -1)))

    def test_checked_divide_float(self):
        self.assertEqual(10.0 / 4, checked_divide(10.0, 4))
        self.assertEqual(10 / 2.5, checked_divide(10, 2.5))
        self.assertEqual(-1.5 / -0.5, checked_divide(-1.5, -0.5))

    def test_checked_modulo_int(self):
        self.assertEqual(10 % 3, checked_modulo(10, 3))
        self.assertEqual(-7 % 2, checked_modulo(-7, 2))
        self.assertEqual(7 % -2, checked_modulo(7, -2))
        self.assertEqual(-(2**63) % -1, checked_modulo(-(2**63), -1))
        self.assertEqual((2**64 - 1) % 7, checked_modulo(2**64 - 1, 7))

    def test_checked_modulo_float(self):
        self.assertEqual(10.5 % 4, checked_modulo(10.5, 4))

    def test_divisor_zero(self):
        with self.assertRaises(PythonRuntimeException) as error:
            checked_divide(1, 0)
        self.assertEqual("Division by zero in an expression!", str(error.exception))
        with self.assertRaises(PythonRuntimeException):
            checked_divide(1.0, 0.0)

        with self.assertRaises(PythonRuntimeException) as error:
            checked_modulo(1, 0)
        self.assertEqual("Modulo by zero in an expression!", str(error.exception))
        with self.assertRaises(PythonRuntimeException):
            checked_modulo(1.0, 0.0)
