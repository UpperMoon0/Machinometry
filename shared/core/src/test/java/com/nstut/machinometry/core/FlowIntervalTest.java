package com.nstut.machinometry.core;

import com.nstut.machinometry.api.ComputerReadings;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FlowIntervalTest {
    @Test void burstPublishesSameIntervalToAlarmDisplayAndComputer() {
        var r = new RateTracker();
        var c = RedstoneControl.flow("ITEM_FLOW", false);
        c.configure("window=1s >=7 scale=14");
        r.recordCommitted(7, 0);
        for (int t=1; t<20; t++) {
            r.tick(t);
            c.flowSample(r,t);
            assertFalse(c.powered());
        }
        assertEquals(false, ComputerReadings.flow(InstrumentKind.ITEM_FLOW,r,false,c.window()).get("available"));
        r.tick(20);
        c.flowSample(r,20);
        assertTrue(c.powered());
        assertEquals(7,c.signal());
        var table = ComputerReadings.flow(InstrumentKind.ITEM_FLOW,r,false,c.window());
        assertEquals("0",table.get("valueExact"));
        assertEquals("7",table.get("displayValueExact"));
        assertEquals("items/s",table.get("displayUnit"));
        assertEquals(20, table.get("windowTicks"));
        var copy = RedstoneControl.flow("ITEM_FLOW", false);
        copy.load(c.save(),0);
        assertEquals(20,copy.window());
        r.tick(21);
        c.flowSample(r,21);
        assertFalse(c.powered());
        r.tick(90);
        assertFalse(r.ready(20));
        assertEquals(7,r.total());
    }

    @Test void tenSecondWindowPreservesFractionsAndVeryLargeCounts() {
        var r = new RateTracker();
        for (int i=0;i<200;i++) {
            r.recordCommitted(i == 0 ? 1 : Long.MAX_VALUE);
            r.tick();
        }
        assertEquals(0,new BigDecimal("183545103533410038559.4").compareTo(r.reading(200)));
        var c = RedstoneControl.gauge();
        assertTrue(c.configure("window=10s").startsWith("Invalid"));
    }

    @Test void fractionalBurstAndSteadyTrafficUseTheSelectedOutputRange() {
        var r = new RateTracker();
        var c = RedstoneControl.flow("FLUID_FLOW", true);
        c.configure("window=10s >=50% scale=0.6");
        r.recordCommitted(3, 100);
        for (int t = 101; t <= 301; t++) {
            r.tick(t);
            c.flowSample(r, t);
            var sample = c.annotate(ComputerReadings.flow(InstrumentKind.FLUID_FLOW, r, true, c.window()));
            assertEquals(Math.min(200, t - 100), sample.get("windowSamples"));
            assertEquals((long) Math.max(100, t - 200), sample.get("windowStartTick"));
            assertEquals(t >= 120, sample.containsKey("rate1sExact"));
            assertEquals(t >= 300, sample.containsKey("rate10sExact"));
            assertEquals(t == 300, sample.get("alarm"));
            assertEquals(t == 300 ? 7 : 0, sample.get("signal"));
            if (t < 300) {
                assertFalse(sample.containsKey("displayValueExact"));
                assertFalse(sample.containsKey("outputScaleExact"));
            } else {
                assertEquals(t == 300 ? "0.3" : "0.0", sample.get("displayValueExact"));
                assertEquals("droplets/s", sample.get("displayUnit"));
                assertEquals("0.6", sample.get("outputScaleExact"));
            }
        }
        c.configure("window=1s scale=80");
        for (int t = 301; t <= 320; t++) {
            r.recordCommitted(2, t);
            r.tick(t + 1);
            c.flowSample(r, t + 1);
        }
        var steady = c.annotate(ComputerReadings.flow(InstrumentKind.FLUID_FLOW, r, true, c.window()));
        assertEquals("40", steady.get("displayValueExact"));
        assertEquals("80", steady.get("outputScaleExact"));
        assertEquals(true, steady.get("alarm"));
        assertEquals(7, steady.get("signal"));
        r.tick(500);
        var gap = ComputerReadings.flow(InstrumentKind.FLUID_FLOW, r, true, c.window());
        assertEquals(499L, gap.get("windowStartTick"));
        assertEquals(1, gap.get("windowSamples"));
        assertEquals("43", gap.get("totalExact"));
        assertFalse(gap.containsKey("rate1sExact"));
    }

    @Test void applyingAnUnchangedRulePreservesEdgesAndLatches() {
        var c = RedstoneControl.gauge();
        c.configure(">0 pulse=2");
        c.sample(5, 10, true, 10);
        c.configure(">0.0 pulse=2");
        c.sample(5, 10, true, 11);
        assertTrue(c.powered());
        c.sample(5, 10, true, 12);
        assertFalse(c.powered());
        c.configure(">0 pulse=2");
        c.sample(5, 10, true, 13);
        assertFalse(c.powered());
        c.configure(">0 latch");
        c.sample(5, 10, true, 14);
        c.sample(0, 10, true, 15);
        c.configure(">0 latch");
        c.sample(0, 10, true, 16);
        assertTrue(c.powered());
    }
}
