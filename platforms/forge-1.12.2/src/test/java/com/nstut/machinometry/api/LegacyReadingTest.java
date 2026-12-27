package com.nstut.machinometry.api;

import java.math.BigDecimal;
import org.junit.Test;
import static org.junit.Assert.*;

public class LegacyReadingTest {
    private static final Instrument SPEED = new Instrument("test:speed", "RPM", BigDecimal.valueOf(256));

    @Test public void preservesSignedValueAndAlarmsOnMagnitude() {
        Reading sample = Reading.of(-128);
        assertEquals(-128, sample.value().intValueExact());
        assertEquals(7, sample.signal(SPEED));
        assertTrue(sample.alarm(SPEED, 50));
        assertFalse(sample.alarm(SPEED, 51));
        assertFalse(sample.alarm(SPEED, 0));
    }

    @Test public void unavailableIsDistinctFromZero() {
        assertFalse(Reading.unavailable().available());
        assertEquals(-1f, Reading.unavailable().needle(SPEED), 0f);
        assertTrue(Reading.of(0).available());
        assertEquals(0f, Reading.of(0).needle(SPEED), 0f);
    }

    @Test public void handlesFullLongCapacity() {
        assertEquals(15, Reading.of(Long.MAX_VALUE, Long.MAX_VALUE).signal(SPEED));
        assertEquals(14, Reading.of(Long.MAX_VALUE - 1, Long.MAX_VALUE).signal(SPEED));
    }
}
