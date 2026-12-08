package zserio.runtime.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

public class ReadLimitsTest
{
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

            System.setProperty(property, " 0 ");
            assertEquals(0, ReadLimits.readDefault(property, 5));

            System.setProperty(property, "-1");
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
    public void readMaxDepthDefault()
    {
        final String property = "zserio.test.readMaxDepthProperty";
        try
        {
            System.clearProperty(property);
            assertEquals(5, ReadLimits.readMaxDepthDefault(property, 5));

            System.setProperty(property, "1000");
            assertEquals(1000, ReadLimits.readMaxDepthDefault(property, 5));

            // 0 is a limit of 0 levels
            System.setProperty(property, " 0 ");
            assertEquals(0, ReadLimits.readMaxDepthDefault(property, 5));

            // -1 switches the limit off
            System.setProperty(property, "-1");
            assertEquals(ReadLimits.UNLIMITED, ReadLimits.readMaxDepthDefault(property, 5));

            // any other value is ignored
            System.setProperty(property, "-2");
            assertEquals(5, ReadLimits.readMaxDepthDefault(property, 5));

            System.setProperty(property, "256 levels");
            assertEquals(5, ReadLimits.readMaxDepthDefault(property, 5));
        }
        finally
        {
            System.clearProperty(property);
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

        // switched off
        assertEquals(ReadLimits.UNLIMITED, ReadLimits.calcMemoryLimit(0, 0, 0));
        assertEquals(ReadLimits.UNLIMITED, ReadLimits.calcMemoryLimit(0, 0, 1024));

        // saturation
        assertEquals(ReadLimits.UNLIMITED, ReadLimits.calcMemoryLimit(0, Long.MAX_VALUE, 2));
        assertEquals(ReadLimits.UNLIMITED, ReadLimits.calcMemoryLimit(0, 2, Long.MAX_VALUE));
        assertEquals(Long.MAX_VALUE, ReadLimits.calcMemoryLimit(0, 1, Long.MAX_VALUE));
    }
}
