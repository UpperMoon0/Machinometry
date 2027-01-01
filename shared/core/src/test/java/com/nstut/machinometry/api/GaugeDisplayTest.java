package com.nstut.machinometry.api;

import com.nstut.machinometry.core.GaugeReading;
import com.nstut.machinometry.core.InstrumentKind;
import com.nstut.machinometry.core.MeasurementFormatter;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GaugeDisplayTest {
    @Test void legacySubclassesWithoutAUnitKeepTheirNeedle() {
        assertEquals(new GaugeDisplay(2048, ""), GaugeDisplay.of(new GaugeReading(10, 20, true), ""));
    }

    @Test void updateWhenOnlyTheNumberChanges() {
        GaugeDisplay first = GaugeDisplay.of(new GaugeReading(100, 1_000_000, true), "FE");
        GaugeDisplay second = GaugeDisplay.of(new GaugeReading(101, 1_000_000, true), "FE");
        assertEquals(first.fill(), second.fill());
        assertNotEquals(first, second);
        assertEquals("101 FE", second.legend());
        assertEquals(second, GaugeDisplay.of(new GaugeReading(101, 1_000_001, true), "FE"));
    }

    @Test void validZeroAndMissingTargetsStayDistinct() {
        assertEquals(new GaugeDisplay(0, "0 items"), GaugeDisplay.of(new GaugeReading(0, 64, true), "items"));
        assertEquals(new GaugeDisplay(4096, "1 item"), GaugeDisplay.of(new GaugeReading(1, 1, true), "items"));
        assertEquals(GaugeDisplay.EMPTY, GaugeDisplay.of(GaugeReading.unavailable(), "FE"));
        assertEquals(GaugeDisplay.EMPTY, GaugeDisplay.of(new GaugeReading(0, 0, true), "mB"));
        assertEquals("", GaugeDisplay.EMPTY.legend());
        assertEquals(-1, GaugeDisplay.EMPTY.fill());
    }

    @Test void nativeUnitsAndLargeAmountsFitTheDial() {
        GaugeReading tank = new GaugeReading(8000, 16000, true);
        var kind = InstrumentKind.TANK_GAUGE;
        assertEquals(new GaugeDisplay(2048, "8000 mB"), GaugeDisplay.of(tank, MeasurementFormatter.unit(kind.unit())));
        assertEquals("8000 droplets", GaugeDisplay.of(tank, MeasurementFormatter.fabricUnit(kind)).legend());
        assertEquals("8000 E", GaugeDisplay.of(tank, MeasurementFormatter.fabricUnit(InstrumentKind.ENERGY_GAUGE)).legend());
        assertEquals("9.22E FE", GaugeDisplay.of(new GaugeReading(Long.MAX_VALUE, Long.MAX_VALUE, true), "FE").legend());
    }
}
