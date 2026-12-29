package com.nstut.machinometry.core;

import java.math.BigDecimal;
import java.util.HashMap;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RedstoneControlTest {
    @Test void everyFaceSelectionSurvivesReloadAndRoutesOnlyTheAlarm() {
        String[] faces = {"north", "east", "south", "west", "up", "down"};
        RedstoneControl c = RedstoneControl.probe();
        assertEquals("all", c.snapshot().side);
        assertEquals("none", RedstoneControl.sideName(0));
        assertEquals("all", RedstoneControl.sideName(63));
        for (int mask = 0; mask < 64; mask++) {
            String side = RedstoneControl.sideName(mask);
            assertEquals(mask, RedstoneControl.sideMask(side));
            c.configure(">=50% " + side);
            assertTrue(c.sample(50, 100, true, 1));
            RedstoneControl loaded = RedstoneControl.gauge();
            loaded.load(c.save(), 0);
            loaded.sample(50, 100, true, 2);
            assertTrue(loaded.powered());
            assertEquals(7, loaded.signal());
            assertEquals(0, loaded.power("invalid"));
            for (int i = 0; i < faces.length; i++) {
                int expected = (mask & (1 << i)) != 0 ? 15 : 0;
                assertEquals(expected, c.power(faces[i]));
                assertEquals(expected, loaded.power(faces[i]));
            }
        }
    }

    @Test void sidePresetsAreCanonicalAndInvalidEditsAreAtomic() {
        RedstoneControl c = RedstoneControl.probe();
        c.configure("DOWN,West,north");
        assertEquals("north,west,down", c.snapshot().side);
        String saved = c.save();
        for (String bad : new String[]{"north,", ",east", "north,,west", "all,up", "none,west", "east,east", "east,bad"}) {
            assertTrue(c.configure("off " + bad).startsWith("Invalid"));
            assertEquals(saved, c.save());
        }
        assertThrows(IllegalArgumentException.class, () -> RedstoneControl.sideName(-1));
        assertThrows(IllegalArgumentException.class, () -> RedstoneControl.sideName(64));
        c.configure("down,up,west,south,east,north");
        assertEquals("all", c.snapshot().side);
    }

    @Test void longestFaceListFitsWithFullPrecisionFieldsAndInactiveSettings() {
        RedstoneControl c = RedstoneControl.probe();
        String number = "12345678901234567890123456789012";
        c.configure(">=" + number + " h=" + number + " scale=" + number);
        c.configure("off north,east,south,west,down pulse=1200 latch missing=hold");
        String saved = c.save();
        assertTrue(saved.contains("north,east,south,west,down"));
        assertTrue(saved.contains("scale=" + number));
        c.load(saved, 0);
        assertEquals(saved, c.save());
    }

    @Test void panelTogglesOneFaceAtATime() {
        RedstonePanel panel = new RedstonePanel(RedstoneControl.probe());
        assertFalse(panel.toggleSide(-1));
        assertFalse(panel.toggleSide(6));
        for (int i = 0; i < 6; i++) assertTrue(panel.toggleSide(i));
        assertEquals("none", panel.label(3));
        panel.toggleSide(5);
        panel.toggleSide(0);
        assertEquals("north,down", panel.label(3));
    }

    @Test void changingFacesMovesALatchEvenAfterTheConditionClears() {
        RedstoneControl c = RedstoneControl.probe();
        c.configure(">0 latch north");
        c.sample(1, 10, true, 1);
        c.sample(0, 10, true, 2);
        RedstonePanel panel = new RedstonePanel(c);
        panel.toggleSide(0);
        panel.toggleSide(1);
        assertTrue(c.sample(0, 10, true, 3));
        assertEquals(0, c.power("north"));
        assertEquals(15, c.power("east"));
        c.configure(">1 west");
        c.sample(0, 10, true, 4);
        assertFalse(c.powered());
    }

    @Test void movingAPulseNeitherExtendsItNorRetriggersIt() {
        RedstoneControl c = RedstoneControl.probe();
        c.configure(">0 pulse=3 north");
        c.sample(1, 10, true, 1);
        c.configure("south,down");
        assertTrue(c.sample(1, 10, true, 2));
        assertEquals(15, c.power("down"));
        assertEquals(0, c.power("north"));
        assertTrue(c.tick(4));
        c.configure("east");
        assertTrue(c.sample(1, 10, true, 5));
        assertFalse(c.powered());
        c.sample(0, 10, true, 6);
        c.sample(1, 10, true, 7);
        assertEquals(15, c.power("east"));
    }

    @Test void loadingADifferentRouteDiscardsAnInFlightPulse() {
        RedstoneControl c = RedstoneControl.probe();
        c.configure(">0 pulse=20 east");
        c.sample(1, 10, true, 1);
        c.load(c.save().replace("east", "north"), 0);
        c.sample(1, 10, true, 2);
        assertFalse(c.powered());
        c.configure("default");
        assertEquals("all", c.snapshot().side);
        assertEquals("level", c.snapshot().mode);
    }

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

    @Test void legacyMenuOnlyOffersControlsForTheCurrentAlarmAndMeter() {
        RedstonePanel gauge = new RedstonePanel(RedstoneControl.gauge());
        assertFalse(gauge.visible(12));
        RedstonePanel meter = new RedstonePanel(RedstoneControl.flow("ITEM_FLOW", false));
        assertEquals(0, meter.alarmState());
        for (int slot : new int[]{1, 2, 3, 4, 5, 7, 9, 10, 11, 18, 19, 20, 24, 25, 26})
            assertFalse(meter.visible(slot));
        for (int slot : new int[]{0, 8, 12, 13, 15, 16, 17}) assertTrue(meter.visible(slot));
        meter.click(12);
        assertEquals("1s", meter.label(12));
        meter.click(0);
        for (int mode = 1; mode <= 3; mode++) {
            assertEquals(mode, meter.alarmState());
            assertTrue(meter.visible(10));
            assertTrue(meter.visible(12));
            assertEquals(mode >= 2, meter.visible(7));
            for (int slot = 24; slot <= 26; slot++) assertEquals(mode == 2, meter.visible(slot));
            meter.click(4);
        }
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

    @Test void fallbackEditsPreserveAlarmSwitchModeAndLiveLatch() {
        var c = RedstoneControl.gauge();
        var panel = new RedstonePanel(c);
        for (int slot : new int[]{9, 1, 2, 11, 26}) {
            assertTrue(panel.click(slot));
            assertEquals("OFF", panel.label(0));
            assertEquals("level", panel.label(4));
        }
        assertEquals("5 t", panel.label(25));
        assertEquals("100", panel.label(10));
        assertEquals(">", panel.label(1));
        c.configure(">0 latch");
        c.sample(5, 10, true, 1);
        c.sample(0, 10, true, 2);
        assertTrue(panel.click(24));
        assertEquals("latch", panel.label(4));
        assertEquals("4 t", panel.label(25));
        c.sample(0, 10, true, 3);
        assertTrue(c.powered());
    }
}
