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
}
