package com.nstut.machinometry.api;

import java.math.BigDecimal;
import org.junit.Test;
import static org.junit.Assert.*;

public class LegacyReadingTest {
    private static final Instrument SPEED = new Instrument("test:speed", "RPM", BigDecimal.valueOf(256));

    @Test public void baseStorageUsesCompactUnits() {
        Instrument battery = new Instrument("machinometry:energy_gauge", "FE", BigDecimal.ONE);
        assertEquals("24M FE", DialDetail.legend(Reading.of(24_000_000), battery));
        assertEquals("1G FE", DialDetail.legend(Reading.of(999_999_999), battery));
        assertEquals("0 FE", DialDetail.legend(Reading.of(0), battery));
        assertEquals("1 item", DialDetail.storageLegend(BigDecimal.ONE, "items"));
        assertEquals("1 E", DialDetail.storageLegend(BigDecimal.ONE, "E"));
    }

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

    @Test public void sharedSamplesRespectCapacityAndThreshold() {
        assertSame(Reading.of(0, 1), Reading.of(0L, new BigDecimal("1.000")));
        assertNotEquals(Reading.of(1), Reading.of(1, 1));
        assertTrue(Reading.of(-256).alarm(SPEED, 100));
        assertFalse(Reading.of(new BigDecimal("255.999999999999999999")).alarm(SPEED, 100));
    }

    @Test public void rendererOmitsRearAndOutOfRangeFacesOnly() {
        assertTrue(DialDetail.visible(0, 31, 0, 0, 1, 0));
        assertFalse(DialDetail.visible(0, 31, 0, 0, -1, 0));
        assertFalse(DialDetail.visible(32, 0, 0, 1, 0, 0));
    }

    @Test public void handlesFullLongCapacity() {
        assertEquals(15, Reading.of(Long.MAX_VALUE, Long.MAX_VALUE).signal(SPEED));
        assertEquals(14, Reading.of(Long.MAX_VALUE - 1, Long.MAX_VALUE).signal(SPEED));
    }
}
