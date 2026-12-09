# Python Generator for Zserio

Zserio extension generates Python [serialization API](#serialization-api) from the Zserio schema together
with [additional API](#additional-api).

The generated code must be always used with
[Python Runtime Library](https://zserio.org/doc/runtime/latest/python) which provides functionality common for
all generated code.

For a **quick start** see the [Python Tutorial](https://github.com/ndsev/zserio-tutorial-python#zserio-python-quick-start-tutorial).

## Content

[Supported Python Versions](#supported-python-versions)

[Serialization API](#serialization-api)

&nbsp; &nbsp; &nbsp; &nbsp; [Ordering Rules](#ordering-rules)

&nbsp; &nbsp; &nbsp; &nbsp; [Auto-generated API helper](#auto-generated-api-helper)

&nbsp; &nbsp; &nbsp; &nbsp; [PEP-8 compliant API](#pep-8-compliant-api)

&nbsp; &nbsp; &nbsp; &nbsp; &nbsp; &nbsp; &nbsp; &nbsp; [Possible clashing](#possible-clashing)

[Additional API](#additional-api)

&nbsp; &nbsp; &nbsp; &nbsp; [Range Check](#range-check)

&nbsp; &nbsp; &nbsp; &nbsp; [Code Comments](#code-comments)

&nbsp; &nbsp; &nbsp; &nbsp; [Type Information](#type-information)

&nbsp; &nbsp; &nbsp; &nbsp; [JSON Debug String](#json-debug-string)

[Compatibility Check](#compatibility-check)

[Optimizations](#optimizations)

[Read Limits](#read-limits)

[Division in Expressions](#division-in-expressions)

## Supported Python Versions

Zserio Python generator supports the Python 3.8, 3.9, 3.10, 3.11 and 3.12.

Although newer Python versions are not tested, they should work as well as long as they are backward compatible.

## Serialization API

The serialization API provides the following features for all Zserio structures, choices and unions:

- Serialization of all Zserio objects to the bit stream
  (method [`zserio.serialization.serialize()`](https://zserio.org/doc/runtime/latest/python/zserio.serialization.html#module-zserio.serialization)).
- Deserialization of all Zserio objects from the bit stream
  (method [`zserio.serialization.deserialize()`](https://zserio.org/doc/runtime/latest/python/zserio.serialization.html#module-zserio.serialization)).
- Properties for all fields to get and set values
- Method `bitsizeof()` which calculates a number of bits needed for serialization of the Zserio object.
- Method `__eq__()` which compares two Zserio objects field by field.
- Method `__lt__()` which compares two Zserio objects field by field using the
  [Ordering Rules](#ordering-rules).
- Method `__hash__()` which calculates a hash code of the Zserio object.

### Ordering Rules

Generated structures, choices, unions, bitmasks and enumerations provide `__lt__()` (in addition to
`__eq__()`). Thus it's possible to easily sort generated objects by `sorted()` or to use `min()` and `max()`.
The order is the same as the order given by `operator<` in the [C++ generator](../cpp/README.md#ordering-rules).

Only `__lt__()` is provided, the same as in C++. Operator `>` works because Python reflects it to `__lt__()`,
operators `<=` and `>=` are not supported. Comparison with an object of another type returns `NotImplemented`,
thus Python raises `TypeError`.

In general, all compound objects are compared lexicographically:

* Parameters are compared first in order of definition.
* Fields are compared:
   * In case of [structures](../../../doc/ZserioLanguageOverview.md#structure-types),
     all fields are compared in order of definition.
   * In case of [unions](../../../doc/ZserioLanguageOverview.md#union-types),
     the choice tag is compared first (an unset union is the lowest) and then the selected field is compared.
   * In case of [choices](../../../doc/ZserioLanguageOverview.md#choice-types),
     only the selected field is compared (if any). If no case matches the selector, the stored objects
     are compared the same way as `__eq__()` does, no exception is raised.

Comparison of [optional fields](../../../doc/ZserioLanguageOverview.md#optional-members)
and [extended fields](../../../doc/ZserioLanguageOverview.md#extended-members):

* When both fields are present, they are compared.
* Otherwise the missing field is less than the other field if and only if the other field is present.
* If both fields are missing, they are equal.

> Note that a field which is not set (`None`) is less than a field which is set.

Comparison of fields of other types:

* Integer, `bool` and float fields are compared by their values. Note that `NaN` has no defined order,
  it is neither less nor greater than any other value.
* [Enumeration](../../../doc/ZserioLanguageOverview.md#enumeration-types) items are compared by their values,
  only items of the same enumeration can be compared.
* [Bitmask](../../../doc/ZserioLanguageOverview.md#bitmask-types) objects are compared by their values.
* [String](../../../doc/ZserioLanguageOverview.md#string-type) fields are compared by Unicode code points,
  which gives the same order as the comparison of UTF-8 encoded strings in C++.
* [Arrays](../../../doc/ZserioLanguageOverview.md#array-types) are compared lexicographically element by
  element, packing is ignored.
* [`bytes` fields](../../../doc/ZserioLanguageOverview.md#bytes-type) are compared lexicographically as
  unsigned bytes.
* [`extern` fields](../../../doc/ZserioLanguageOverview.md#extern-type) (kept in `BitBuffer`) are compared
  byte by byte as unsigned bytes, the last byte is masked to use only the proper number of bits.
  Bit buffers with equal contents are ordered by their bit size. This holds for the pure Python `BitBuffer`
  as well as for the optimized C++ one.

### Auto-generated API helper

Python Generator generates each package symbol in its own Python module (i.e. file). It's necessary in order
to prevent problems with Python symbols dependencies. Zserio allows dependencies which are defined after the
reference and it's not possible in Python. There are also problems with using `__init__.py` due to circular
imports. In order to keep things simple, the Python generator provides its own way how to make imports user
friendly.

The generator provides `api.py` files generated on each level of the generated source tree. The top level `api.py`
recursively imports all underlying `api.py` files and modules defined on particular tree level. Therefore it
provides an easy way how to make accessible all the generated classes by a single import. Moreover, all the
generated classes are accessible via the very same path as they are defined in Zserio.

Consider the following Zserio schema layout:
```
my_package
└───sub_package.zs (contains `struct TestStructure`)
└───other_package.zs (contains `union TestUnion`)
```

All generated classes can be used via the single import:
```
import my_package.api as my_package

testStructure = my_package.sub_package.TestStructure()
testUnion = my_package.other_package.TestUnion()
```

### PEP-8 compliant API

Python generator generates the serialization API according to the
[PEP-8](https://www.python.org/dev/peps/pep-0008/). It means that the generator must rename symbols defined
in the Zserio schema to conform PEP-8 style guide. However such renaming can introduce symbol clashing which
could not be detected by the Zserio core. Therefore the Python generator must do its own checks and can cause
generation failure in case that it detects some clashing.

#### Possible clashing

1. Names of generated files for package symbols (structures, choices, constants, etc.) -
   i.e. Python module names:
   - may clash with names of generated Python packages defined in the Zserio schema which causes problems to
     Python import system which cannot distinguish easily between module and package with the same name
   - may clash with other modules generated for another package symbols (both `SomeStruct` and `Some_Struct`
     are generated like `some_struct.py` module)
   - may clash with auto-generated `api.py`

2. Names of symbols in a scope (field names, enum item names, function names, etc.):
   - may clash between each other (both `some_field` and `someField` are generated like `some_field` Python
     property)
   - may clash with some of the generated API methods - e.g. `read`, `write`, `bitsizeof`, etc.
   - may clash with some private member or reserved symbol - for simplicity, Python generator forbids
     identifiers starting with underscore (`_`)

3. Top level package name
   - top level package name should be carefully chosen since Python import system is not much robust -
     e.g. all the packages and modules which are imported during Python startup are set in `sys.modules` and
     it isn't possible to import another package with the same name, at least not using classic import syntax
   - since it's not clear which packages/modules are imported during Python startup
     (and moreover the list probably isn't fixed across Python versions), the Python Generator doesn't try
     to detect such clashes and it's up to user to choose a safe name
   - in case that the top level package name cannot be change, user can use `-setTopLevelPackage` Zserio option
     which allows to set an additional top level package
   - Python Generator only checks for possible clashes with packages/modules which the generated serialization
     API uses, which is currently only `zserio` and `typing`

## Additional API

The following additional API features which are disabled by default, are available for users:

- [Range Check](#range-check) - Generation of code for the range checking for fields and parameters (integer types only).
- [Code Comments](#code-comments) - Generation of Javadoc comments in code.
- [Type Information](#type-information) - Generation of static information about Zserio objects like schema names, types, etc.
- [JSON Debug String](#json-debug-string) - Supports export/import of all Zserio objects to/from the JSON file.

All of these features can be enabled using command line options which are described in the
[Zserio User Guide](../../../doc/ZserioUserGuide.md#zserio-command-line-interface) document.

### Range Check

Because not all Zserio integer types can be directly mapped to the Python types (e.g. `bit:4` is mapped to
`int`), it can be helpful to explicitly check values stored in Java types for the correct ranges
(e.g to check if `int` value which holds `bit:4`, is from range `<0, 15>`). Such explicit checks allow
throwing exception with the detailed description of the Zserio field with wrong value.

The range check code is generated only in the `write()` method directly before the field is written to the
bit stream.

### Code Comments

The code comments generate Sphinx comments for all generated Zserio objects. Some comments available
in Zserio schema are used as well.

### Type Information

The type information generates static method `type_info()` in all generated Zserio types (except of Zserio
subtypes). This method returns all static information of Zserio type which is available in the Zserio schema
(e.g. schema name, if field is optional, if field is array, etc...).

### JSON Debug String

JSON debug string feature provides export and import to/from JSON string for all Zserio structures,
choices and unions:

- Export to the JSON string
  (method [`zserio.debugstring.to_json_string()`](https://zserio.org/doc/runtime/latest/python/zserio.debugstring.html#module-zserio.debugstring)).
- Import from the JSON string
  (method [`zserio.debugstring.from_json_string()`](https://zserio.org/doc/runtime/latest/python/zserio.debugstring.html#module-zserio.debugstring)).

> Note that this feature is available only if type information is enabled!

## Compatibility check

Python generator honors the `zserio_compatibility_version` specified in the schema. However note that only
the version specified in the root package of the schema is taken into account. The generator checks that
language features used in the schema are still encoded in a binary compatible way with the specified
compatibility version and fires an error when it detects any problem.

> Note: Binary encoding of packed arrays has been changed in version `2.5.0`.

## Optimizations

The Python generator provides the following optimizations of the generated code:

- If any Zserio structure, choice or union type is not used in the packed array, no packing interface methods
  will be generated for them (e.g. `write_packed(self, zserio_context, zserio_writer)`).

Such optimizations can be done because Zserio relays on the fact that the entire schema is known during the
generation. Therefore, splitting schema into two parts and generating them independently cannot guarantee
correct functionality. This can lead to a problem especially for templates, if a template is defined
in one part and instantiated in the other.

## Read Limits

Each reader limits the memory that reading can create and the nesting depth of recursive types that it reads.

Before the first element of any array is read, the reader charges the number of elements multiplied by 24 bytes
(a reference in the list and a minimal object) against its memory limit. A read which would exceed the limit
raises `zserio.PythonRuntimeException` with the message "BitStreamReader: Memory limit exceeded while reading an
array!".

A type is recursive when it contains a field of its own type; such a field is optional or an array. The
generated code reads such data by nested calls, one per level. Each read of a recursive field enters one
nesting level, an optional field when it is present, an array also when it is empty. A read which would exceed
the maximum depth raises `zserio.PythonRuntimeException` with the message
"BitStreamReader: Depth limit exceeded while reading a recursive type!". Schemas without recursive types are not
affected.

A chain of n values nested in one another therefore needs n levels through an optional field and n + 1 levels
through an array, because the innermost, empty array counts as well. Valid data nested deeper than the maximum
depth is refused, also data which earlier versions of zserio read. To read such data, raise the maximum depth by
`set_max_depth()` or, for the whole process, by the environment variable `ZSERIO_READ_MAX_DEPTH` (see below).

Python itself limits the depth of nested calls (`sys.getrecursionlimit()`, 1000 by default). One level of a
recursive type uses 2 nested calls through an optional field and 6 through an array, so with the default
recursion limit a read can stop before the maximum depth is reached, at about 160 levels of arrays. Such a read
raises `zserio.PythonRuntimeException` with the message
"BitStreamReader: Python recursion limit reached while reading a recursive type!"; the JSON reader raises
"JsonReader: Python recursion limit reached while reading a recursive type!". The point where a read stops also
depends on how many calls the application itself has made before the read. Data nested that deep need a higher
recursion limit.

A higher recursion limit is not safe on every Python version and every thread. Where the calls of a read use the
stack of the thread, a high limit on a thread with a small stack can crash the process instead of raising an
exception. In a check with a thread stack of 256 KB and the recursion limit raised to one million, Python 3.13
crashed while reading 700 levels and read 500 levels; Python 3.11, 3.12, 3.14 and 3.15 read 20,000 levels;
Python versions before 3.11 were not checked. With the default recursion limit, all five versions stopped such a
read with `zserio.PythonRuntimeException`. Raise the recursion limit only as far as the stack of the reading
thread allows, or read on a thread with a large stack.

By default, the memory limit is the larger of 64 MiB and 1024 times the size of the read buffer and the maximum
depth is 256 levels. Both can be set by `zserio.ReadLimits`, which is accepted as the keyword argument
`read_limits` by the `zserio.BitStreamReader` constructor, by `from_bitbuffer()` and `from_file()`, and by the
[`zserio.serialization`](https://zserio.org/doc/runtime/latest/python/zserio.serialization.html) deserialize
functions:

```python
read_limits = zserio.ReadLimits()
read_limits.set_memory_limit(256 * 1024 * 1024)  # fixed limit in bytes
# read_limits.set_memory_limit(zserio.ReadLimits.UNLIMITED)  # only UNLIMITED switches the limit off
read_limits.set_max_depth(1024)  # maximum nesting depth of recursive types
# read_limits.set_max_depth(zserio.ReadLimits.UNLIMITED)  # only UNLIMITED switches the limit off

obj = zserio.deserialize(SomeZserioObject, bitbuffer, read_limits=read_limits)
```

The default grows with the size of the input, and the size of the input is chosen by the sender: a sender of
a 1 MiB message can still make a reader charge about 1 GiB, and the Python objects created for that charge
take more memory than is charged. A service which accepts large messages from peers it does not fully trust
should therefore set a fixed limit which fits its own data.

The limit belongs to one reader, and every reader starts with the whole limit. Each row of a SQLite table and
each message of a service or pubsub is read by its own reader, so each of them gets the limit again, and the
memory of all rows or messages which an application keeps adds up. The generated code creates these readers
itself with the default limits; to lower what they may create, set lower defaults by the environment
variables below. An application which knows its data should set a fixed limit for its own reads, for example
derived from the size of the buffer it reads:

```python
# memory_per_input_byte: the most memory per byte of input which the application's own data need
read_limits = zserio.ReadLimits()
read_limits.set_memory_limit(memory_per_input_byte * len(bitbuffer.buffer))
obj = zserio.deserialize(SomeZserioObject, bitbuffer, read_limits=read_limits)
```

The defaults can be set for the whole process by the following environment variables, which are read once
when `zserio` is imported. They apply to readers which the generated code creates itself (SQLite tables,
services and pubsub) as well:

| Environment variable | Default | Meaning |
| -------------------- | ------- | ------- |
| `ZSERIO_READ_MEMORY_LIMIT_MIN` | `67108864` | Minimum memory limit in bytes |
| `ZSERIO_READ_MEMORY_LIMIT_FACTOR` | `1024` | Memory limit as a multiple of the read buffer size |
| `ZSERIO_READ_MAX_DEPTH` | `256` | Maximum nesting depth of recursive types |

The default limit is the larger of the minimum and of the factor times the size of the read buffer, so a value
of 0 makes its part zero and both values 0 give a limit of 0 bytes. A value of -1 in either variable switches
the memory limit off (`zserio.ReadLimits.UNLIMITED`). A value which is not one of them is ignored and the
built-in default applies.

`ZSERIO_READ_MAX_DEPTH` is the maximum number of levels; 0 is a limit of 0 levels, which allows no recursive
field to be read, and -1 switches the depth limit off. Any other value is ignored and the built-in default of
256 levels applies.

The defaults read from the environment are the constants `zserio.readlimits.DEFAULT_MEMORY_LIMIT_MIN`,
`zserio.readlimits.DEFAULT_MEMORY_LIMIT_FACTOR` and `zserio.readlimits.DEFAULT_MAX_DEPTH`.

Please note that the limit bounds how far reading can grow; it is not a budget of the memory really used. For
elements which are objects, the 24 bytes per element are a floor, not a bound: a real Python object, its
attributes and the objects it holds take more, by a factor which depends on the schema. For booleans and small
integers, which Python shares between all their uses, an element takes less than 24 bytes. One reader charges
every array it reads, also when the same data are read again after the bit position was set back.

A reader which only imitates `zserio.BitStreamReader` and has no `charge_array_memory()` method still reads,
but the arrays it reads are not charged, so it is not protected by any memory limit. In the same way, a reader
which lacks one of `enter_recursive_read()`, `leave_recursive_read()` and `depth` still reads recursive types,
but its levels are not counted, so it is not protected by any depth limit.

The JSON reader applies the same maximum depth when it creates the value of a recursive field;
`zserio.json.JsonReader` and `zserio.ZserioTreeCreator` accept `zserio.ReadLimits` as the keyword argument
`read_limits`. A JSON input which is nested deeper raises `zserio.PythonRuntimeException` with the message
"ZserioTreeCreator: Depth limit exceeded while creating a recursive type!". The JSON reader uses only the
maximum depth of the `zserio.ReadLimits` it is given; it does not apply the memory limit.

## Division in Expressions

Expressions of a schema can divide by, or take the modulo by, values which are read from the data, for example
in array lengths, conditions of optional fields, constraints, parameters and lengths of dynamic bit fields.
Where such a division or modulo can divide by a value from the data, the generated code calls
`zserio.checkeddivision.checked_divide()` or `zserio.checkeddivision.checked_modulo()` instead of the plain
operator. A divisor of zero raises `zserio.PythonRuntimeException` with the message "Division by zero in an
expression!" or "Modulo by zero in an expression!" instead of `ZeroDivisionError`, for integer and floating
point values. All other results are the same as the results of the plain operators.

A division or modulo keeps the plain operator when

- neither operand reads data, so it contains no field, parameter, function call or array index, for example
  `TOTAL / (FLAG ? 2 : 4)`,
- the divisor is a single integer literal, a single constant whose definition is a single integer literal or
  such a constant, or `valueof` of a single enumeration item or bitmask value, and its value is not zero, for
  example `value / 4` or `value / ITEM_SIZE` with `const uint32 ITEM_SIZE = 4;`, or
- the divisor is a single floating point literal other than zero, for example `value / 2.5`.

Every other division or modulo is checked, also when its divisor consists only of constants and its dividend
reads data, for example `value / (FLAG ? 2 : 4)`, `value / -2`, or `value / TOTAL_SIZE` with
`const uint32 TOTAL_SIZE = ITEM_SIZE * 2;`.

As before this version, an integer division is computed in floating point and truncated to an integer, so for
large values its result can differ from exact integer division and from C++ and Java, and `%` follows Python's
sign rule, where the result has the sign of the divisor.

The three languages treat the most negative value of a signed type divided by minus one differently: C++ throws
an exception, Java wraps around to the most negative value, and Python computes the exact result.
