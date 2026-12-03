package zserio.runtime.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

public class ReadLimitsTest
{
    @Test
    public void defaultValues()
    {
        assertEquals(64L * 1024 * 1024, ReadLimits.DEFAULT_MEMORY_LIMIT_MIN);
        assertEquals(1024L, ReadLimits.DEFAULT_MEMORY_LIMIT_FACTOR);
        assertEquals(Long.MAX_VALUE, ReadLimits.UNLIMITED);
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

        readLimits.setMemoryLimit(0);
        assertEquals(ReadLimits.UNLIMITED, readLimits.getMemoryLimit(0));
        assertEquals(ReadLimits.UNLIMITED, readLimits.getMemoryLimit(1024 * 1024));

        assertThrows(IllegalArgumentException.class, () -> readLimits.setMemoryLimit(-1));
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
