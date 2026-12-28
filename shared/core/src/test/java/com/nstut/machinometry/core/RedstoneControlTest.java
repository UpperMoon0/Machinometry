package com.nstut.machinometry.core;

import java.math.BigDecimal;
import java.util.HashMap;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RedstoneControlTest {
    @Test void latchResetPreservesForcedMissingOutput() {
        RedstoneControl c = RedstoneControl.probe();
        c.configure(">0 latch missing=high");
        c.sample(1, 10, true, 1);
        c.sample(0, 0, false, 5);
        c.configure("reset");
        c.tick(6);
        assertTrue(c.powered());
        c.sample(0, 10, true, 10);
        assertFalse(c.powered());
    }

    @Test void inactiveDurationSurvivesReloadAndResetNotifiesBetweenSamples() {
        for (String mode : new String[]{"level", "latch"}) {
            RedstoneControl c = RedstoneControl.probe();
            c.configure(">0 pulse=40 " + mode);
            c.load(c.save(), 0);
            assertEquals(40, c.snapshot().duration);
            assertEquals(mode, c.snapshot().mode);
            if ("level".equals(mode)) c.configure("pulse");
            c.sample(1, 10, true, 1);
            assertTrue(c.powered());
            c.configure("reset");
            assertTrue(c.tick(2));
            assertFalse(c.powered());
            assertFalse(c.tick(3));
        }
    }

    @Test void resetClearsHeldAlarmWithoutClearingComparator() {
        for (String mode : new String[]{"pulse=20", "latch"}) {
            RedstoneControl c = RedstoneControl.probe();
            c.configure(">0 missing=hold " + mode);
            c.sample(50, 100, true, 1);
            c.sample(0, 0, false, 2);
            assertTrue(c.powered());
            c.configure("reset");
            assertTrue(c.sample(0, 0, false, 3));
            assertFalse(c.powered());
            assertEquals(7, c.signal());
            c.sample(50, 100, true, 4);
            assertFalse(c.powered());
        }
    }

    @Test void oldSettingsAndComparatorAreIndependent() {
        RedstoneControl c = RedstoneControl.probe();
        c.sample(50, 100, true, 5);
        assertEquals(7, c.signal());
        assertFalse(c.powered());
        c.load("", 50);
        c.sample(50, 100, true, 6);
        assertTrue(c.powered());
        c.configure("off");
        c.sample(Long.MAX_VALUE, Long.MAX_VALUE, true, 7);
        assertFalse(c.powered());
        assertEquals(15, c.signal());
        c.cycle();
        assertEquals(10, c.percent());
    }

    @Test void nativeThresholdsKeepSignAndPrecision() {
        RedstoneControl c = RedstoneControl.gauge();
        c.configure("<=-128.00001 h=0.00001 west");
        c.sample(new BigDecimal("-128.00001"), BigDecimal.valueOf(256), true, 0);
        assertEquals(15, c.power("west"));
        assertEquals(0, c.power("east"));
        c.sample(-128, 256, true, 1);
        assertTrue(c.powered());
        c.sample(128, 256, true, 2);
        assertFalse(c.powered());
        c.configure(">=50%");
        c.sample(-128, 256, true, 3);
        assertTrue(c.powered());
        assertEquals(7, c.signal());
    }

    @Test void percentagesDoNotUseRoundedSignalAndAllowDeadband() {
        RedstoneControl c = RedstoneControl.probe();
        c.configure(">=80% h=5");
        c.sample(7999, 10000, true, 1);
        assertFalse(c.powered());
        c.sample(8000, 10000, true, 2);
        assertTrue(c.powered());
        c.sample(7500, 10000, true, 3);
        assertTrue(c.powered());
        c.sample(7499, 10000, true, 4);
        assertFalse(c.powered());
        c.configure("<20% h=5");
        c.sample(19, 100, true, 5);
        c.sample(24, 100, true, 6);
        assertTrue(c.powered());
        c.sample(25, 100, true, 7);
        assertFalse(c.powered());
    }

    @Test void pulseEndsBetweenSamplesAndDoesNotRetriggerOnReload() {
        RedstoneControl c = RedstoneControl.flow("ITEM_FLOW", false);
        c.configure(">0 pulse=3 scale=16");
        c.flowSample(8, 201);
        assertEquals(7, c.signal());
        assertTrue(c.powered());
        assertFalse(c.tick(203));
        assertTrue(c.tick(204));
        assertFalse(c.powered());
        c.load(c.save(), 0);
        c.flowSample(8, 300);
        assertFalse(c.powered());
        c.flowSample(0, 301);
        c.flowSample(1, 302);
        assertTrue(c.powered());
    }

    @Test void latchMustRearmAfterReset() {
        RedstoneControl c = RedstoneControl.gauge();
        c.configure("=0 latch south");
        c.sample(0, 100, true, 5);
        c.sample(100, 100, true, 6);
        c.load(c.save(), 0);
        c.sample(100, 100, true, 7);
        assertEquals(15, c.power("south"));
        c.sample(0, 100, true, 8);
        c.configure("reset");
        c.sample(0, 100, true, 9);
        assertFalse(c.powered());
        c.sample(2, 100, true, 10);
        c.sample(0, 100, true, 11);
        assertTrue(c.powered());
        assertEquals(true, c.annotate(new HashMap<>()).get("alarm"));
    }

    @Test void missingIsDistinctFromZero() {
        RedstoneControl c = RedstoneControl.probe();
        c.configure("<10%");
        c.sample(0, 100, false, 1);
        assertFalse(c.powered());
        c.sample(0, 100, true, 2);
        assertTrue(c.powered());
        c.configure("missing=high");
        c.sample(0, 0, false, 3);
        assertEquals(15, c.signal());
        c.configure("missing=hold");
        c.sample(40, 100, true, 4);
        c.sample(0, 0, false, 5);
        assertEquals(6, c.signal());
        assertFalse(c.powered());
    }

    @Test void settingsAreAtomicAndPortable() {
        RedstoneControl c = RedstoneControl.flow("FLUID_FLOW", true);
        c.configure("!=0 down pulse=20");
        c.flowSample(40500, 1);
        assertEquals(7, c.signal());
        assertEquals(15, c.power("down"));
        String saved = c.save();
        for (String bad : new String[]{"up scale=0", "reset off", "-2%", "101%", "h=-1", "1e9999999", "pulse=0", "pulse=1201"}) {
            assertTrue(c.configure(bad).startsWith("Invalid"));
            assertEquals(saved, c.save());
        }
        c.load(saved, 0);
        assertEquals(saved, c.save());
    }

    @Test void panelAndPresetUseSameRules() {
        RedstoneControl c = RedstoneControl.probe();
        RedstonePanel panel = new RedstonePanel(c);
        panel.click(3);
        panel.click(9);
        panel.click(4);
        assertEquals("north", panel.label(3));
        assertEquals("99%", panel.label(10));
        assertEquals("pulse", panel.label(4));
        panel.click(8);
        assertEquals(100, c.percent());
        assertFalse(panel.click(-1));
    }
}
