package zserio.runtime.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

public class ReadLimitsTest
{
    @BeforeAll
    public static void loadReadLimits()
    {
        // ReadLimits reads the system properties once, when the class is loaded. The property tests below set
        // the real properties, so the class must be loaded before them, or the defaults of the whole JVM would
        // come from the values of the test which happens to run first. DEFAULT_MEMORY_LIMIT_MIN is read here
        // because it is not a compile-time constant, unlike UNLIMITED, so reading it loads the class.
        assertEquals(ReadLimits.BUILTIN_MEMORY_LIMIT_MIN, ReadLimits.DEFAULT_MEMORY_LIMIT_MIN);
    }

    @Test
    public void defaultValues()
    {
        assertEquals(64L * 1024 * 1024, ReadLimits.BUILTIN_MEMORY_LIMIT_MIN);
        assertEquals(1024L, ReadLimits.BUILTIN_MEMORY_LIMIT_FACTOR);
        assertEquals(256L, ReadLimits.BUILTIN_MAX_DEPTH);
        assertEquals(Long.MAX_VALUE, ReadLimits.UNLIMITED);

        // the tests run without the system properties
        assertEquals(ReadLimits.BUILTIN_MEMORY_LIMIT_MIN, ReadLimits.DEFAULT_MEMORY_LIMIT_MIN);
        assertEquals(ReadLimits.BUILTIN_MEMORY_LIMIT_FACTOR, ReadLimits.DEFAULT_MEMORY_LIMIT_FACTOR);
        assertEquals(ReadLimits.BUILTIN_MAX_DEPTH, ReadLimits.DEFAULT_MAX_DEPTH);
    }

    @Test
    public void readDefault()
    {
        final String property = "zserio.test.readLimitsProperty";
        try
        {
            System.clearProperty(property);
            assertEquals(5, ReadLimits.readDefault(property, 5));

            System.setProperty(property, "1000");
            assertEquals(1000, ReadLimits.readDefault(property, 5));

            // 0 is a value
            System.setProperty(property, " 0 ");
            assertEquals(0, ReadLimits.readDefault(property, 5));

            // -1 switches the limit off
            System.setProperty(property, "-1");
            assertEquals(ReadLimits.UNLIMITED, ReadLimits.readDefault(property, 5));

            // any other value is ignored
            System.setProperty(property, "-2");
            assertEquals(5, ReadLimits.readDefault(property, 5));

            System.setProperty(property, "64MiB");
            assertEquals(5, ReadLimits.readDefault(property, 5));
        }
        finally
        {
            System.clearProperty(property);
        }
    }

    @Test
    public void memoryLimitMinProperty()
    {
        // the factor keeps its built-in default, the buffer of 1 KiB gives 1 MiB by the factor
        final long bufferByteSize = 1024;
        final long byFactor = ReadLimits.BUILTIN_MEMORY_LIMIT_FACTOR * bufferByteSize;
        final String property = ReadLimits.MEMORY_LIMIT_MIN_PROPERTY;
        final String savedValue = System.getProperty(property);
        try
        {
            // not set
            System.clearProperty(property);
            assertEquals(ReadLimits.BUILTIN_MEMORY_LIMIT_MIN, defaultMemoryLimit(bufferByteSize));

            // -1 switches the memory limit off
            System.setProperty(property, "-1");
            assertEquals(ReadLimits.UNLIMITED, defaultMemoryLimit(bufferByteSize));

            // 0 makes the minimum zero
            System.setProperty(property, "0");
            assertEquals(byFactor, defaultMemoryLimit(bufferByteSize));
            assertEquals(0, defaultMemoryLimit(0));

            // another negative value is ignored
            System.setProperty(property, "-2");
            assertEquals(ReadLimits.BUILTIN_MEMORY_LIMIT_MIN, defaultMemoryLimit(bufferByteSize));

            // a positive value is the minimum
            System.setProperty(property, "2097152");
            assertEquals(2097152, defaultMemoryLimit(bufferByteSize));
            System.setProperty(property, "1000");
            assertEquals(byFactor, defaultMemoryLimit(bufferByteSize));
        }
        finally
        {
            restoreProperty(property, savedValue);
        }
    }

    @Test
    public void memoryLimitFactorProperty()
    {
        // the minimum keeps its built-in default, the buffer of 1 MiB gives more by the factor
        final long bufferByteSize = 1024 * 1024;
        final String property = ReadLimits.MEMORY_LIMIT_FACTOR_PROPERTY;
        final String savedValue = System.getProperty(property);
        try
        {
            // not set
            System.clearProperty(property);
            assertEquals(ReadLimits.BUILTIN_MEMORY_LIMIT_FACTOR * bufferByteSize,
                    defaultMemoryLimit(bufferByteSize));

            // -1 switches the memory limit off, also for an empty buffer
            System.setProperty(property, "-1");
            assertEquals(ReadLimits.UNLIMITED, defaultMemoryLimit(bufferByteSize));
            assertEquals(ReadLimits.UNLIMITED, defaultMemoryLimit(0));

            // 0 makes the factor zero
            System.setProperty(property, "0");
            assertEquals(ReadLimits.BUILTIN_MEMORY_LIMIT_MIN, defaultMemoryLimit(bufferByteSize));

            // another negative value is ignored
            System.setProperty(property, "-2");
            assertEquals(ReadLimits.BUILTIN_MEMORY_LIMIT_FACTOR * bufferByteSize,
                    defaultMemoryLimit(bufferByteSize));

            // a positive value is the factor
            System.setProperty(property, "100");
            assertEquals(100 * bufferByteSize, defaultMemoryLimit(bufferByteSize));
            System.setProperty(property, "10");
            assertEquals(ReadLimits.BUILTIN_MEMORY_LIMIT_MIN, defaultMemoryLimit(bufferByteSize));
        }
        finally
        {
            restoreProperty(property, savedValue);
        }
    }

    @Test
    public void memoryLimitPropertiesBothZero()
    {
        final String savedMin = System.getProperty(ReadLimits.MEMORY_LIMIT_MIN_PROPERTY);
        final String savedFactor = System.getProperty(ReadLimits.MEMORY_LIMIT_FACTOR_PROPERTY);
        try
        {
            // both 0 give a limit of 0 bytes
            System.setProperty(ReadLimits.MEMORY_LIMIT_MIN_PROPERTY, "0");
            System.setProperty(ReadLimits.MEMORY_LIMIT_FACTOR_PROPERTY, "0");
            assertEquals(0, defaultMemoryLimit(0));
            assertEquals(0, defaultMemoryLimit(1024 * 1024));
        }
        finally
        {
            restoreProperty(ReadLimits.MEMORY_LIMIT_MIN_PROPERTY, savedMin);
            restoreProperty(ReadLimits.MEMORY_LIMIT_FACTOR_PROPERTY, savedFactor);
        }
    }

    @Test
    public void defaultMemoryLimit()
    {
        final ReadLimits readLimits = new ReadLimits();
        final long minLimit = ReadLimits.DEFAULT_MEMORY_LIMIT_MIN;
        final long factor = ReadLimits.DEFAULT_MEMORY_LIMIT_FACTOR;

        assertEquals(minLimit, readLimits.getMemoryLimit(0));
        assertEquals(minLimit, readLimits.getMemoryLimit(1));
        assertEquals(minLimit, readLimits.getMemoryLimit(minLimit / factor));
        assertEquals(minLimit + factor, readLimits.getMemoryLimit(minLimit / factor + 1));
        assertEquals(factor * 1024 * 1024, readLimits.getMemoryLimit(1024 * 1024));
    }

    @Test
    public void setMemoryLimit()
    {
        final ReadLimits readLimits = new ReadLimits();
        readLimits.setMemoryLimit(1000);
        assertEquals(1000, readLimits.getMemoryLimit(0));
        assertEquals(1000, readLimits.getMemoryLimit(1024 * 1024));

        readLimits.setMemoryLimit(ReadLimits.UNLIMITED);
        assertEquals(ReadLimits.UNLIMITED, readLimits.getMemoryLimit(0));
        assertEquals(ReadLimits.UNLIMITED, readLimits.getMemoryLimit(1024 * 1024));

        // only UNLIMITED switches a set limit off, 0 is a limit of 0 bytes
        readLimits.setMemoryLimit(0);
        assertEquals(0, readLimits.getMemoryLimit(0));
        assertEquals(0, readLimits.getMemoryLimit(1024 * 1024));

        assertThrows(IllegalArgumentException.class, () -> readLimits.setMemoryLimit(-1));
    }

    @Test
    public void defaultMaxDepth()
    {
        final ReadLimits readLimits = new ReadLimits();
        assertEquals(ReadLimits.DEFAULT_MAX_DEPTH, readLimits.getMaxDepth());
    }

    @Test
    public void setMaxDepth()
    {
        final ReadLimits readLimits = new ReadLimits();
        readLimits.setMaxDepth(10);
        assertEquals(10, readLimits.getMaxDepth());

        readLimits.setMaxDepth(ReadLimits.UNLIMITED);
        assertEquals(ReadLimits.UNLIMITED, readLimits.getMaxDepth());

        // only UNLIMITED switches the limit off, 0 is a limit
        readLimits.setMaxDepth(0);
        assertEquals(0, readLimits.getMaxDepth());

        assertThrows(IllegalArgumentException.class, () -> readLimits.setMaxDepth(-1));

        // the memory limit is independent of the maximum depth
        readLimits.setMaxDepth(10);
        readLimits.setMemoryLimit(1000);
        assertEquals(10, readLimits.getMaxDepth());
        assertEquals(1000, readLimits.getMemoryLimit(0));
    }

    @Test
    public void calcMemoryLimit()
    {
        // both parts
        assertEquals(100, ReadLimits.calcMemoryLimit(100, 10, 0));
        assertEquals(100, ReadLimits.calcMemoryLimit(100, 10, 10));
        assertEquals(110, ReadLimits.calcMemoryLimit(100, 10, 11));

        // minimum only
        assertEquals(100, ReadLimits.calcMemoryLimit(100, 0, 0));
        assertEquals(100, ReadLimits.calcMemoryLimit(100, 0, 1024 * 1024));

        // factor only
        assertEquals(0, ReadLimits.calcMemoryLimit(0, 10, 0));
        assertEquals(10240, ReadLimits.calcMemoryLimit(0, 10, 1024));

        // both parts 0 give a limit of 0 bytes
        assertEquals(0, ReadLimits.calcMemoryLimit(0, 0, 0));
        assertEquals(0, ReadLimits.calcMemoryLimit(0, 0, 1024));

        // either part without limit switches the limit off
        assertEquals(ReadLimits.UNLIMITED, ReadLimits.calcMemoryLimit(ReadLimits.UNLIMITED, 0, 0));
        assertEquals(ReadLimits.UNLIMITED, ReadLimits.calcMemoryLimit(ReadLimits.UNLIMITED, 10, 1024));
        assertEquals(ReadLimits.UNLIMITED, ReadLimits.calcMemoryLimit(0, ReadLimits.UNLIMITED, 0));
        assertEquals(ReadLimits.UNLIMITED, ReadLimits.calcMemoryLimit(100, ReadLimits.UNLIMITED, 1024));

        // saturation
        assertEquals(ReadLimits.UNLIMITED, ReadLimits.calcMemoryLimit(0, Long.MAX_VALUE, 2));
        assertEquals(ReadLimits.UNLIMITED, ReadLimits.calcMemoryLimit(0, 2, Long.MAX_VALUE));
        assertEquals(Long.MAX_VALUE, ReadLimits.calcMemoryLimit(0, 1, Long.MAX_VALUE));
    }

    // the default memory limit which the system properties give when they are read
    private static long defaultMemoryLimit(long bufferByteSize)
    {
        return ReadLimits.calcMemoryLimit(
                ReadLimits.readDefault(
                        ReadLimits.MEMORY_LIMIT_MIN_PROPERTY, ReadLimits.BUILTIN_MEMORY_LIMIT_MIN),
                ReadLimits.readDefault(
                        ReadLimits.MEMORY_LIMIT_FACTOR_PROPERTY, ReadLimits.BUILTIN_MEMORY_LIMIT_FACTOR),
                bufferByteSize);
    }

    private static void restoreProperty(String property, String savedValue)
    {
        if (savedValue == null)
            System.clearProperty(property);
        else
            System.setProperty(property, savedValue);
    }
}
