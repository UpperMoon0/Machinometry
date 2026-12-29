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
        assertEquals("needle", absent.get("displayStyle"));
        assertEquals(false, absent.get("selectableWindow"));
        assertEquals(3, absent.get("historyCapacity"));
        assertEquals(0, absent.get("samples"));
        assertFalse(absent.containsKey("value"));
        var zero = ComputerReadings.probe(dial, Reading.of(0), history, 80);
        assertEquals(true, zero.get("available"));
        assertEquals("0", zero.get("valueExact"));
        assertEquals("0", zero.get("displayValueExact"));
        assertEquals("items", zero.get("displayUnit"));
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
        assertEquals("digital", flow.get("displayStyle"));
        assertEquals(true, flow.get("selectableWindow"));
        assertFalse(flow.containsKey("historyCapacity"));
        assertEquals(Long.toString(Long.MAX_VALUE), flow.get("totalExact"));
        assertEquals(flow.get("peakExact"), flow.get("valueExact"));
        assertEquals("mB", ComputerReadings.flow(InstrumentKind.FLUID_FLOW, tracker, false).get("unit"));
        assertEquals(Long.MAX_VALUE, tracker.lastTick());
    }

    @Test void scopeIsIndependentOfMountAndSamplesExpire() {
        Instrument dial = new Instrument("example:output", "J/t", BigDecimal.TEN);
        new MeasurementProfile("clamp", "network", "rate", "output", 1, true).register(dial);
        History h = new History(2);
        h.add(Reading.of(500));
        h.add(Reading.of(6));
        h.add(Reading.of(0));
        var waiting = ComputerReadings.probe(dial, Reading.warmingUp(), new History(2), 50, 41L, 1, true);
        assertEquals("warming_up", waiting.get("status"));
        assertFalse(waiting.containsKey("value"));
        assertNotEquals(Reading.warmingUp(), Reading.unavailable());
        var sample = ComputerReadings.probe(dial, Reading.of(0), h, 50, 42L, 1, true);
        assertEquals("clamp", sample.get("mount"));
        assertEquals("network", sample.get("scope"));
        assertEquals("output", sample.get("direction"));
        assertEquals(42L, sample.get("sampleTick"));
        assertEquals(true, sample.get("estimated"));
        assertEquals("6", sample.get("maximumExact"));
        assertEquals("0", sample.get("minimumExact"));
        h.add(Reading.unavailable());
        var missing = ComputerReadings.probe(dial, Reading.unavailable(), h, 50, 43L, 1, false);
        assertEquals("unloaded", missing.get("status"));
        assertFalse(missing.containsKey("maximum"));
        assertFalse(missing.containsKey("value"));
    }

    @Test void foundationProfilesAndCompletedBucketTimestamps() {
        for (var kind : InstrumentKind.values()) {
            var tracker = new RateTracker();
            tracker.recordCommitted(9, 22);
            tracker.tick(23);
            var out = kind.isFlowMeter() ? ComputerReadings.flow(kind, tracker, false)
                    : ComputerReadings.storage(kind, "items", true, 9, 10, 13, 22);
            assertEquals(kind.isFlowMeter() ? "boundary" : "machine", out.get("scope"));
            assertEquals(22L, out.get("sampleTick"));
            assertEquals("9", out.get("valueExact"));
            assertEquals("9", out.get("displayValueExact"));
            assertTrue(MeasurementProfile.registered((String) out.get("id")));
        }
    }

    @Test void unsampledStorageIsNotAnUnloadedChunkOrAnEmptyTank() {
        var tank = InstrumentKind.TANK_GAUGE;
        assertEquals("unavailable", ComputerReadings.storage(tank, "mB", false, 0, 0, 0, Long.MIN_VALUE, false).get("status"));
        var missing = ComputerReadings.storage(tank, "mB", false, 0, 0, 0, 42, false);
        assertEquals("unloaded", missing.get("status"));
        assertFalse(missing.containsKey("value"));
        assertEquals("unavailable", ComputerReadings.storage(tank, "mB", false, 0, 0, 0, 47, true).get("status"));
        assertEquals("0", ComputerReadings.storage(tank, "mB", true, 0, 1000, 0, 52, true).get("valueExact"));
    }
}
