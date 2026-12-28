package com.nstut.machinometry.api;

import com.nstut.machinometry.core.InstrumentKind;
import com.nstut.machinometry.core.RateTracker;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ComputerReadingsTest {
    @Test void snapshotsDoNotConfuseMissingWithZero() {
        Instrument dial = new Instrument("example:stock", "items", BigDecimal.TEN);
        History history = new History(3);
        assertNull(ComputerReadings.read(new Object()));
        assertNull(ComputerReadings.read(null));
        var absent = ComputerReadings.probe(dial, Reading.unavailable(), history, 80);
        assertEquals(false, absent.get("available"));
        assertFalse(absent.containsKey("value"));
        var zero = ComputerReadings.probe(dial, Reading.of(0), history, 80);
        assertEquals(true, zero.get("available"));
        assertEquals("0", zero.get("valueExact"));
        assertFalse(zero.containsKey("capacity"));
        assertEquals("10", zero.get("scaleExact"));
    }

    @Test void exactValuesSurviveLuaNumberRounding() {
        var capacity = new BigDecimal("1000000000000000000000");
        var sample = Reading.of(new BigDecimal("900719925474099300000.25"), capacity);
        History history = new History(4);
        history.add(sample);
        Instrument instrument = new Instrument("example:stock", "items", BigDecimal.ONE);
        ComputerReadings.Source source = () -> ComputerReadings.probe(instrument, sample, history, 80);
        var reading = ComputerReadings.read(source);
        assertEquals("900719925474099300000.25", reading.get("valueExact"));
        assertEquals(capacity.toPlainString(), reading.get("capacityExact"));
        assertEquals(true, reading.get("alarm"));
        assertEquals(1, reading.get("samples"));
        reading.clear();
        assertEquals("example:stock", ComputerReadings.read(source).get("id"));
        assertEquals(1, history.size());
    }

    @Test void inspectingAFlowDoesNotAdvanceItsWindow() {
        RateTracker tracker = new RateTracker();
        tracker.recordCommitted(Long.MAX_VALUE);
        assertEquals("0", ComputerReadings.flow(InstrumentKind.FLUID_FLOW, tracker, false).get("valueExact"));
        tracker.tick();
        var flow = ComputerReadings.flow(InstrumentKind.FLUID_FLOW, tracker, true);
        assertEquals("droplets", flow.get("unit"));
        assertEquals(Long.toString(Long.MAX_VALUE), flow.get("totalExact"));
        assertEquals(flow.get("peakExact"), flow.get("valueExact"));
        assertEquals("mB", ComputerReadings.flow(InstrumentKind.FLUID_FLOW, tracker, false).get("unit"));
        assertEquals(Long.MAX_VALUE, tracker.lastTick());
    }
}
