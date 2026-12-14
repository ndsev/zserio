# Java Generator for Zserio

Zserio extension generates Java [serialization API](#serialization-api) from the Zserio schema together
with [additional API](#additional-api).

The generated code must be always used with [Java Runtime Library](https://zserio.org/doc/runtime/latest/java)
which provides functionality common for all generated code.

For a **quick start** see the [Java Tutorial](https://github.com/ndsev/zserio-tutorial-java#zserio-java-quick-start-tutorial).

## Content

[Supported Java Versions](#supported-java-versions)

[Serialization API](#serialization-api)

&nbsp; &nbsp; &nbsp; &nbsp; [Ordering Rules](#ordering-rules)

&nbsp; &nbsp; &nbsp; &nbsp; [Subtypes](#subtypes)

[Additional API](#additional-api)

&nbsp; &nbsp; &nbsp; &nbsp; [Range Check](#range-check)

&nbsp; &nbsp; &nbsp; &nbsp; [Validation](#validation)

&nbsp; &nbsp; &nbsp; &nbsp; [Code Comments](#code-comments)

&nbsp; &nbsp; &nbsp; &nbsp; [Type Information](#type-information)

&nbsp; &nbsp; &nbsp; &nbsp; [JSON Debug String](#json-debug-string)

[Compatibility Check](#compatibility-check)

[Optimizations](#optimizations)

[Out of Memory Allocation Errors](#out-of-memory-allocation-errors)

&nbsp; &nbsp; &nbsp; &nbsp; [Read Limits](#read-limits)

[Division in Expressions](#division-in-expressions)

## Supported Java Versions

Zserio Java generator supports the Java SE 8 (LTS), the Java SE 11 (LTS), the Java SE 17 (LTS) and the Java SE 21 (LTS).

Although newer Java versions are not tested, they should work as well as long as they are backward compatible.

## Serialization API

The serialization API provides the following features for all Zserio structures, choices and unions:

- Serialization of all Zserio objects to the bit stream
  (method [`zserio.runtime.io.SerializeUtil.serialize()`](https://zserio.org/doc/runtime/latest/java/zserio/runtime/io/SerializeUtil.html)).
- Deserialization of all Zserio objects from the bit stream
  (method [`zserio.runtime.io.SerializeUtil.deserialize()`](https://zserio.org/doc/runtime/latest/java/zserio/runtime/io/SerializeUtil.html)).
- Getters and setters for all fields
- Method `bitSizeOf()` which calculates a number of bits needed for serialization of the Zserio object.
- Method `equals()` which compares two Zserio objects field by field.
- Method `compareTo()` which compares two Zserio objects field by field using the
  [Ordering Rules](#ordering-rules).
- Method `hashCode()` which calculates a hash code of the Zserio object.

### Ordering Rules

Generated structures, choices, unions and bitmasks implement `java.lang.Comparable` and provide
`compareTo()` (in addition to `equals()`). Thus it's possible to easily use generated objects in
`java.util.TreeSet` or `java.util.TreeMap`. The order is the same as the order given by `operator<` in the
[C++ generator](../cpp/README.md#ordering-rules).

In general, all compound objects are compared lexicographically:

* Parameters are compared first in order of definition.
* Fields are compared:
   * In case of [structures](../../../doc/ZserioLanguageOverview.md#structure-types),
     all fields are compared in order of definition.
   * In case of [unions](../../../doc/ZserioLanguageOverview.md#union-types),
     the choice tag is compared first (an unset union is the lowest) and then the selected field is compared.
   * In case of [choices](../../../doc/ZserioLanguageOverview.md#choice-types),
     only the selected field is compared (if any). If no case matches the selector, the stored objects
     are compared the same way as `equals()` does, no exception is thrown.

Comparison of [optional fields](../../../doc/ZserioLanguageOverview.md#optional-members)
and [extended fields](../../../doc/ZserioLanguageOverview.md#extended-members):

* When both fields are present, they are compared.
* Otherwise the missing field is less than the other field if and only if the other field is present.
* If both fields are missing, they are equal.

> Note that a compound field which is not set (`null`) is less than a compound field which is set.

Comparison of fields of other types:

* Integer fields are compared by their values, `float` fields using `Float.compare()` and `double` fields
  using `Double.compare()`, which is consistent with `equals()`.
* [Enumeration](../../../doc/ZserioLanguageOverview.md#enumeration-types) fields are compared by their values.
  Note that Java enums compared directly by `Enum.compareTo()` (e.g. when sorting enumeration items) use
  the declaration order.
* [Bitmask](../../../doc/ZserioLanguageOverview.md#bitmask-types) objects are compared by their values.
* [String](../../../doc/ZserioLanguageOverview.md#string-type) fields are compared by Unicode code points,
  which gives the same order as the comparison of UTF-8 encoded strings in C++.
* [Arrays](../../../doc/ZserioLanguageOverview.md#array-types) are compared lexicographically element by
  element, packing is ignored.
* [`bytes` fields](../../../doc/ZserioLanguageOverview.md#bytes-type) are compared lexicographically as
  unsigned bytes.
* [`extern` fields](../../../doc/ZserioLanguageOverview.md#extern-type) (kept in `BitBuffer`) are compared
  byte by byte as unsigned bytes, the last byte is masked to use only the proper number of bits.
  Bit buffers with equal contents are ordered by their bit size.

> Note that the runtime interface `zserio.runtime.array.RawArray` extends `Comparable<RawArray>`. An implementation
  of `RawArray` outside the Java runtime has to provide `compareTo()`. All `RawArray` implementations in the runtime
  are final and generated code implements none.

### Subtypes

Because Java language does not support aliases for types, Zserio subtypes in Java are resolved during
API generation (resolved means that generated Java API uses always original type directly).

However, there are some use cases where it would be beneficial to have a generated Java class for
subtype types of compounds, e.g. to parse compound type which is given by a subtype class name.

Therefore, for each subtype of compound, a Java class is generated which inherits the base type. These generated
subtype classes are not used by generated code and are just meant to support applications.

> Note: Subtypes of primitive types are not reflected in generated code at all. This is because simple types
  are unboxed and other built-in types (e.g. String) are final (i.e. not possible to inherit).

## Additional API

The following additional API features which are disabled by default, are available for users:

- [Range Check](#range-check) - Generation of code for the range checking for fields and parameters (integer types only).
- [Validation](#validation) - Generation of code which is used for SQLite databases validation.
- [Code Comments](#code-comments) - Generation of Javadoc comments in code.
- [Type Information](#type-information) - Generation of static information about Zserio objects like schema names, types, etc.
- [JSON Debug String](#json-debug-string) - Supports export/import of all Zserio objects to/from the JSON file.

All of these features can be enabled using command line options which are described in the
[Zserio User Guide](../../../doc/ZserioUserGuide.md#zserio-command-line-interface) document.

### Range Check

Because not all Zserio integer types can be directly mapped to the Java types (e.g. `bit:4` is mapped to
`byte`), it can be helpful to explicitly check values stored in Java types for the correct ranges
(e.g to check if `byte` value which holds `bit:4`, is from range `<0, 15>`). Such explicit checks allow
throwing exception with the detailed description of the Zserio field with wrong value.

The range check code is generated only in the setters method directly before the field is set.

### Validation

The validation generates method `validate()` in all generated SQL databases. This method validates all
SQL tables which are present in the SQL database. The SQL table validation consists of the following steps:

- The check of the SQL table schema making sure that SQL table has the same schema as defined in Zserio.
- The check of all columns in all rows making sure that values stored in the SQL table columns are valid.

The check of all columns consists of the following steps:

- The check of the column type making sure that SQL column type is the same as defined in Zserio.
- The check of all blobs making sure that the blob is possible to parse successfully.
- The check of all integer types making sure that integer values are in the correct range as defined in Zserio.
- The check of all enumeration types making sure that enumeration values are valid as defined in Zserio.
- The check of all bitmask types making sure that bitmask values are valid as defined in Zserio.

### Code Comments

The code comments generate Javadoc comments for all generated Zserio objects. Some comments available
in Zserio schema are used as well.

### Type Information

The type information generates static method `typeInfo()` in all generated Zserio types (except of Zserio
subtypes). This method returns all static information of Zserio type which is available in the Zserio schema
(e.g. schema name, if field is optional, if field is array, etc...).

### JSON Debug String

JSON debug string feature provides export and import to/from JSON string for all Zserio structures,
choices and unions:

- Export to the JSON string
  (method [`zserio.runtime.DebugStringUtil.toJsonString()`](https://zserio.org/doc/runtime/latest/java/zserio/runtime/DebugStringUtil.html)).
- Import from the JSON string
  (method [`zserio.runtime.DebugStringUtil.fromJsonString()`](https://zserio.org/doc/runtime/latest/java/zserio/runtime/DebugStringUtil.html)).

> Note that this feature is available only if type information is enabled!

## Compatibility check

Java generator honors the `zserio_compatibility_version` specified in the schema. However note that only
the version specified in the root package of the schema is taken into account. The generator checks that
language features used in the schema are still encoded in a binary compatible way with the specified
compatibility version and fires an error when it detects any problem.

> Note: Binary encoding of packed arrays has been changed in version `2.5.0` and thus versions `2.4.x` are
binary incompatible with later versions.

## Optimizations

The Java generator provides the following optimizations of the generated code:

- If any Zserio structure, choice or union type is not used in the packed array, no packing interface methods
  will be generated for them
  (e.g. `write(zserio.runtime.array.PackingContext context, zserio.runtime.io.BitStreamWriter out)`).

Such optimizations can be done because Zserio relays on the fact that the entire schema is known during the
generation. Therefore, splitting schema into two parts and generating them independently cannot guarantee
correct functionality. This can lead to a problem especially for templates, if a template is defined
in one part and instantiated in the other.

## Out of Memory Allocation Errors

Zserio tries to prevent out of memory allocation errors which could happen when stored array sizes contain
invalid values. It does so by checking initial array size allocations against maximum allowed value
`maxPreallocatedArraySize`. This value can be configured in the
[`zserio.runtime.io.ByteArrayBitStreamReader`](https://zserio.org/doc/runtime/latest/java/zserio/runtime/io/ByteArrayBitStreamReader.html)
constructor or passed directly to the
[`zserio.runtime.io.SerializeUtil.deserialize`](https://zserio.org/doc/runtime/latest/java/zserio/runtime/io/SerializeUtil.html) methods.

Please note that even with this check, Zserio cannot always guarantee data validity if the incoming stream is
corrupted. We recommend using checksums at the application level to defend against such corruption.

> [!CAUTION]
Earlier Zserio versions (up to and including version 2.18.1) did not include this check. However now, it is
set to 1024 elements by default to ensure protection in all cases. If stored array elements exceed this limit
the array will be reallocated but this can have an effect on the overall performance, so please don't forget
to choose a suitable limit for your application!

### Read Limits

Each reader limits the memory that reading can create and the nesting depth of recursive types that it reads.

Before the first element of any array is read, the reader charges the number of elements multiplied by the size
of one element in memory against its memory limit. The size of one element is the width of a primitive element,
8 bytes for an element of an enum type and 24 bytes for any other object element (a reference and a minimal
object). A read which would exceed the limit throws `IOException` with the message "ByteArrayBitStreamReader:
Memory limit exceeded while reading an array!" (`zserio.runtime.ZserioError` from the `SerializeUtil` methods).

A type is recursive when it contains a field of its own type; such a field is optional or an array. The
generated code reads such data by nested calls, one per level, which use the stack. Each read of a recursive
field enters one nesting level, an optional field when it is present, an array also when it is empty. A read
which would exceed the maximum depth throws `IOException` with the message
"ByteArrayBitStreamReader: Depth limit exceeded while reading a recursive type!" (`zserio.runtime.ZserioError`
from the `SerializeUtil` methods). Schemas without recursive types are not affected.

A chain of n values nested in one another therefore needs n levels through an optional field and n + 1 levels
through an array, because the innermost, empty array counts as well. Valid data nested deeper than the maximum
depth is refused, also data which earlier versions of zserio read. To read such data, raise the maximum depth by
`setMaxDepth()` or, for the whole process, by the system property `zserio.readMaxDepth` (see below).

By default, the memory limit is the larger of 64 MiB and 1024 times the size of the read buffer and the
maximum depth is 256 levels. Both can be set by `zserio.runtime.io.ReadLimits`, which is accepted by the
[`zserio.runtime.io.ByteArrayBitStreamReader`](https://zserio.org/doc/runtime/latest/java/zserio/runtime/io/ByteArrayBitStreamReader.html)
constructors after the maximum preallocated array size and by the
[`zserio.runtime.io.SerializeUtil.deserialize`](https://zserio.org/doc/runtime/latest/java/zserio/runtime/io/SerializeUtil.html)
methods:

```java
final ReadLimits readLimits = new ReadLimits();
readLimits.setMemoryLimit(256L * 1024 * 1024); // fixed limit in bytes
// readLimits.setMemoryLimit(ReadLimits.UNLIMITED); // only UNLIMITED switches the limit off
readLimits.setMaxDepth(1024); // maximum nesting depth of recursive types
// readLimits.setMaxDepth(ReadLimits.UNLIMITED); // only UNLIMITED switches the limit off

final SomeZserioObject object = SerializeUtil.deserialize(SomeZserioObject.class, bitBuffer, readLimits);
```

The default grows with the size of the input, and the size of the input is chosen by the sender: a sender of
a 1 MiB message can still make a reader create about 1 GiB. A service which accepts large messages from peers
it does not fully trust should therefore set a fixed limit which fits its own data.

The limit belongs to one reader, and every reader starts with the whole limit. Each row of a SQLite table and
each message of a service or pubsub is read by its own reader, so each of them gets the limit again, and the
memory of all rows or messages which an application keeps adds up; a table read returns all its rows at once.
The generated code creates these readers itself with the default limits; to lower what they may create, set
lower defaults by the system properties below. An application which knows its data should set a fixed limit
for its own reads, for example derived from the size of the buffer it reads:

```java
// memoryPerInputByte: the most memory per byte of input which the application's own data need
final ReadLimits readLimits = new ReadLimits();
readLimits.setMemoryLimit(memoryPerInputByte * bitBuffer.getByteSize());
final SomeZserioObject object = SerializeUtil.deserialize(SomeZserioObject.class, bitBuffer, readLimits);
```

The defaults can be set for the whole process by the following system properties, which are read once when
`ReadLimits` is loaded. They apply to readers which the generated code creates itself (SQLite tables, services
and pubsub) as well:

| System property | Default | Meaning |
| --------------- | ------- | ------- |
| `zserio.readMemoryLimitMin` | `67108864` | Minimum memory limit in bytes |
| `zserio.readMemoryLimitFactor` | `1024` | Memory limit as a multiple of the read buffer size |
| `zserio.readMaxDepth` | `256` | Maximum nesting depth of recursive types |

The default limit is the larger of the minimum and of the factor times the size of the read buffer, so a value
of 0 makes its part zero and both values 0 give a limit of 0 bytes. A value of -1 in either property switches
the memory limit off (`ReadLimits.UNLIMITED`). A value which is not one of them is ignored and the built-in
default applies.

`zserio.readMaxDepth` is the maximum number of levels; 0 is a limit of 0 levels, which allows no recursive field
to be read, and -1 switches the depth limit off. Any other value is ignored and the built-in default of 256
levels applies.

Please note that the limit bounds how far reading can grow; it is not a budget of the memory really used. The
24 bytes per object element are a floor, not a bound: a real object, its fields and the objects it holds take
more, by a factor which depends on the schema. One reader charges every array it reads, also when the same
data are read again after the bit position was set back.

An own implementation of `zserio.runtime.io.BitStreamReader` which does not override the methods for the
memory limit has no memory limit, and one which does not override the methods for the depth limit
(`getMaxDepth()`, `getDepth()`, `enterRecursiveRead()`, `leaveRecursiveRead()`) counts no levels and has no
depth limit, as before this version.

The JSON reader applies the same maximum depth when it creates the value of a recursive field;
`zserio.runtime.json.JsonReader` and `zserio.runtime.creator.ZserioTreeCreator` accept `ReadLimits` as a
constructor argument. A JSON input which is nested deeper throws `zserio.runtime.ZserioError` with the message
"ZserioTreeCreator: Depth limit exceeded while creating a recursive type!". The JSON reader uses only the
maximum depth of the `ReadLimits` it is given; it does not apply the memory limit.

The maximum depth limits levels, it is not a bound on the stack. The values of a recursive type are kept on the
heap, but each level costs the frames of the calls between two levels, and their size depends on the JVM, on
whether the code runs interpreted or compiled, and on the schema. Applications which read on threads with a
small stack should lower the maximum depth or give the thread a larger stack (`-Xss` or the stack size argument
of `Thread`).

For comparison, small test types needed up to 1052 bytes of stack per level before the code was compiled by the
JIT compiler, measured with Java 11 on arm64. These figures hold for small types only.

## Division in Expressions

Expressions of a schema can divide by, or take the modulo by, values which are read from the data, for example
in array lengths, conditions of optional fields, constraints, parameters and lengths of dynamic bit fields.
Where such an integer division or modulo can divide by a value from the data, the generated code calls
`zserio.runtime.CheckedDivision.checkedDivide()` or `zserio.runtime.CheckedDivision.checkedModulo()` instead of
the plain operator. A divisor of zero throws `zserio.runtime.ZserioError` with the message "Division by zero in
an expression!" or "Modulo by zero in an expression!" instead of `ArithmeticException`. A modulo whose
expression needs `BigInteger`, because it involves `uint64`, `varuint` or `bit<64>` values, is calculated by
`BigInteger.mod()`; where it calls the checked method and its divisor is negative, for example a signed field,
it throws `zserio.runtime.ZserioError` with the message "Modulo by a negative value in an expression!" instead
of `ArithmeticException`. All other results are the same as the results of the plain operators.

A division or modulo keeps the plain operator when

- neither operand reads data, so it contains no field, parameter, function call or array index; such an
  expression stays a constant expression in constants and `case` labels, for example `TOTAL / (FLAG ? 2 : 4)`,
  or
- the divisor is a single literal, a single constant whose definition is a single literal or such a
  constant, or `valueof` of a single enumeration item or bitmask value, and its value is not zero, for example
  `value / 4` or `value / ITEM_SIZE` with `const uint32 ITEM_SIZE = 4;`.

Every other integer division or modulo is checked, also when its divisor consists only of constants and its
dividend reads data, for example `value / (FLAG ? 2 : 4)`, `value / -2`, or `value / TOTAL_SIZE` with
`const uint32 TOTAL_SIZE = ITEM_SIZE * 2;`: the generated code evaluates such a definition in the arithmetic
of Java. Floating point division is not checked.

The three languages treat the most negative value of a signed type divided by minus one differently: C++ throws
an exception, Java wraps around to the most negative value and its modulo gives 0, as before, and Python
computes the exact result.

With `-withTypeInfoCode`, the expression texts in the type information, which are the selector expression of a
choice and the length of a dynamic bit field column in an SQL table, show the checked call where the generated
code calls it.
