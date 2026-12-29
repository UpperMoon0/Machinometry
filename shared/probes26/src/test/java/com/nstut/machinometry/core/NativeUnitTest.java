package com.nstut.machinometry.core;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NativeUnitTest {
    @Test void fabricTransferAndTankUseDroplets() {
        var counter = new RateTracker();
        counter.recordCommitted(81);
        var flow = InstrumentKind.FLUID_FLOW;
        assertTrue(MeasurementFormatter.flow(flow, counter, MeasurementFormatter.fabricUnit(flow)).contains("total 81 droplets"));
        var gauge = InstrumentKind.TANK_GAUGE;
        var contents = new GaugeReading(81, 162, true);
        assertTrue(MeasurementFormatter.gauge(gauge, contents, MeasurementFormatter.fabricUnit(gauge)).contains("81/162 droplets"));
        assertTrue(MeasurementFormatter.gauge(gauge, contents).contains("81/162 mB"));
        assertEquals("E", MeasurementFormatter.fabricUnit(InstrumentKind.ENERGY_FLOW));
        assertEquals("FE", MeasurementFormatter.unit(InstrumentKind.Unit.ENERGY));
    }
}
