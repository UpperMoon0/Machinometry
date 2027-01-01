package com.nstut.machinometry.api;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

class ProbeTest {
    @Test public void baseStorageUsesCompactUnits() {
        Instrument battery = new Instrument("machinometry:energy_gauge", "FE", BigDecimal.ONE);
        assertEquals("24M FE", DialDetail.legend(Reading.of(24_000_000), battery));
        assertEquals("1G FE", DialDetail.legend(Reading.of(999_999_999), battery));
        assertEquals("0 FE", DialDetail.legend(Reading.of(0), battery));
        assertEquals("1 item", DialDetail.storageLegend(BigDecimal.ONE, "items"));
        assertEquals("1 E", DialDetail.storageLegend(BigDecimal.ONE, "E"));
    }

    @Test void compactLegendKeepsSevenCharactersAndRoundsLongerSignedValues() {
        Instrument rpm = new Instrument("test:speed", "RPM", BigDecimal.valueOf(256));
        assertEquals("", DialDetail.legend(Reading.unavailable(), rpm));
        assertEquals("0 RPM", DialDetail.legend(Reading.of(0), rpm));
        assertEquals("1234567 RPM", DialDetail.legend(Reading.of(1234567), rpm));
        assertEquals("-1.23E+6 RPM", DialDetail.legend(Reading.of(-1234567), rpm));
        assertEquals("1.24E+7 RPM", DialDetail.legend(Reading.of(12350000), rpm));
        assertEquals("-1234567 RPM", DialDetail.fullReading(Reading.of(-1234567), rpm));
    }

    @Test void legendInflectsTheAmountWhileFullReadingInflectsCapacity() {
        Instrument stock = new Instrument("test:stock", "items", BigDecimal.TEN);
        Reading one = Reading.of(1, 64);
        assertEquals("1 item", DialDetail.legend(one, stock));
        assertEquals("1 / 64 items", DialDetail.fullReading(one, stock));
        assertEquals("0 / 1 item", DialDetail.fullReading(Reading.of(0, 1), stock));
        assertEquals("1 ", DialDetail.legend(one, new Instrument("test:flag", "", BigDecimal.ONE)));
    }

    @Test void letteringShrinksToFitTheGlass() {
        assertEquals(0.010f, DialDetail.legendScale(0));
        assertEquals(0.013f, DialDetail.nameplateScale(12));
        assertEquals(0.43f / 100, DialDetail.legendScale(100));
        assertEquals(0.46f / 100, DialDetail.nameplateScale(100));
    }

    @Test void idleNamesFitTheGlassAndFollowFloorAndCeilingViews() {
        assertArrayEquals(new String[]{"Precision", "Tachometer"}, DialDetail.nameplate("Precision Tachometer"));
        assertArrayEquals(new String[]{"回転計"}, DialDetail.nameplate("回転計"));
        assertArrayEquals(new String[]{"Ten-Second", "Reserve Gauge"}, DialDetail.nameplate("Ten-Second Reserve Gauge"));
        for (int turn = -2; turn <= 2; turn++) {
            for (int offset : new int[]{-44, 0, 44}) {
                int yaw = 90 * turn + offset;
                assertEquals(90f * turn, DialDetail.plateRotation(yaw, 1));
                assertEquals((float) (-90 * turn), DialDetail.plateRotation(yaw, -1), 0.001f);
            }
        }
    }

    @Test void trendsCountOnlyObservedTransitionsWithinOneContinuousWindow() {
        History h = new History(4);
        h.add(Reading.of(-4), 0, 5);
        h.add(Reading.of(2), 5, 5);
        h.add(Reading.of(0), 10, 5);
        h.add(Reading.of(-2), 15, 5);
        h.add(Reading.of(-2), 20, 5);
        assertEquals("15 ticks | reversals 1 | stops 1", h.inspection("RPM"));
        assertEquals(5, h.trend().stable);
        assertEquals(1, h.trend().starts);
        assertEquals(-4, h.trend().delta.intValueExact());
        h.add(Reading.of(7), 30, 5);
        assertNull(h.trend());
        assertEquals(4, h.size());
        h.add(Reading.of(1), 30, 5);
        assertNull(h.trend());
        h.add(Reading.of(1), 35, 5);
        h.add(Reading.unavailable());
        assertNull(h.trend());
        assertEquals(0, h.size());
    }

    @Test void computerWindowResetsOnScaleCadenceAndWarmup() {
        History h = new History(5);
        Reading small = Reading.of(2, 10);
        Reading large = Reading.of(2, 20);
        h.add(small, 1, 1);
        h.add(large, 2, 1);
        assertFalse(ComputerReadings.probe(dial, large, h, 50).containsKey("observedTicks"));
        Reading next = Reading.of(3, 20);
        h.add(next, 3, 1);
        var result = ComputerReadings.probe(dial, next, h, 50);
        assertEquals("1", result.get("windowDeltaExact"));
        assertEquals(1L, result.get("observedTicks"));
        h.add(next, 5, 2);
        assertNull(h.trend());
        h.add(next, 7, 2);
        assertEquals(2L, h.trend().stable);
        h.add(Reading.warmingUp(), 9, 2);
        assertNull(h.trend());
    }

    @Test void inspectionShowsOnlyTheCurrentWindow() {
        History h = new History(2);
        h.add(Reading.of(100));
        h.add(Reading.of(-5));
        h.add(Reading.of(2));
        assertEquals("-1.5 [-5…2]", h.summary());
        h.add(Reading.unavailable());
        assertEquals("—", h.summary());
    }

    @Test void distantTransformsPreserveTheSweepAndStayWithinASubpixel() {
        assertEquals(0, DialDetail.step(0));
        assertEquals(DialDetail.STEPS / 2, DialDetail.step(.5f));
        assertEquals(DialDetail.STEPS, DialDetail.step(1));
        double focalLength = 1080 / Math.tan(Math.toRadians(35));
        double projectedRadius = Math.hypot(4, .5) / 16 * focalLength / (DialDetail.SOLID - .5);
        int last = 0;
        for (int i = 0; i <= 16384; i++) {
            float fraction = i / 16384f;
            int step = DialDetail.step(fraction);
            assertTrue(step >= last && step <= DialDetail.STEPS);
            double angleError = Math.toRadians(240 * Math.abs(fraction - (double) step / DialDetail.STEPS));
            assertTrue(projectedRadius * angleError < .09);
            last = step;
        }
    }

    @Test void inlineTextIsOnlyVisibleFromOutsideItsOwnPanel() {
        for (int[] axis : new int[][]{{1,0},{-1,0},{0,1},{0,-1}}) {
            int x = axis[0], z = axis[1];
            assertTrue(DialDetail.sideVisible(x, z, x, z));
            assertFalse(DialDetail.sideVisible(x, z, -x, -z));
            assertFalse(DialDetail.sideVisible(z, x, x, z));
            assertFalse(DialDetail.sideVisible(.446 * x, .446 * z, x, z));
            assertTrue(DialDetail.sideVisible(.447 * x, .447 * z, x, z));
        }
    }

    @Test void cameraCullingCoversAllMountsAndPreservesFarNeedles() {
        for (int[] face : new int[][]{{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}}) {
            int x = face[0], y = face[1], z = face[2];
            assertTrue(DialDetail.visible(x, y, z, x, y, z));
            assertFalse(DialDetail.visible(-x, -y, -z, x, y, z));
            assertFalse(DialDetail.visible(y, z, x, x, y, z));
            assertTrue(DialDetail.visible(31*x, 31*y, 31*z, x, y, z));
            assertFalse(DialDetail.visible(32*x, 32*y, 32*z, x, y, z));
        }
        assertTrue(DialDetail.LEGEND < DialDetail.SOLID && DialDetail.SOLID < DialDetail.VIEW);
    }

    final Instrument dial = new Instrument("example:rpm", "RPM", BigDecimal.valueOf(256));

    @Test void countUnitsRespectSingularAndTimeSymbols() {
        var cells = new Instrument("example:occupancy", "cells", BigDecimal.TEN);
        assertEquals("cell", cells.unitFor(new BigDecimal("1.0")));
        assertEquals("cells", cells.unitFor(BigDecimal.ZERO));
        assertEquals("s", new Instrument("example:time", "s", BigDecimal.TEN).unitFor(BigDecimal.ONE));
    }

    @Test void alarmsUseMagnitudeWithoutRoundingOrClampingNativeReadings() {
        var speed = Reading.of(-128);
        assertEquals(7, speed.signal(dial));
        assertTrue(speed.alarm(dial, 50));
        assertFalse(speed.alarm(dial, 51));
        assertFalse(speed.alarm(dial, 0));
        assertEquals(0.5f, speed.needle(dial));
        var huge = BigInteger.ONE.shiftLeft(100);
        assertEquals(huge, Reading.of(huge, 256).value().toBigIntegerExact());
        assertEquals(15, Reading.of(huge, 256).signal(dial));
        assertEquals(14, Reading.of(new BigDecimal("0.9999999999999999999"), 1).signal(dial));
        assertTrue(Reading.of(0).available());
        assertEquals(-1f, Reading.unavailable().needle(dial));
    }

    @Test void commonReadingsPreserveScaleAndNativePrecision() {
        assertSame(Reading.of(0, 1), Reading.of(BigInteger.ZERO, new BigDecimal("1.000")));
        assertSame(Reading.of(1), Reading.of(1L, 0));
        assertNotEquals(Reading.of(1), Reading.of(1, 1));
        assertNotEquals(Reading.of(0), Reading.unavailable());
        assertEquals(new BigDecimal("0.1"), Reading.of(0.1f).value());
        assertEquals(Long.MIN_VALUE, Reading.of(Long.MIN_VALUE).value().longValueExact());
        assertThrows(IllegalArgumentException.class, () -> Reading.of(0, -1));
        assertTrue(Reading.of(-256).alarm(dial, 100));
        assertFalse(Reading.of(new BigDecimal("255.999999999999999999")).alarm(dial, 100));
    }

    @Test void overwriteOldestAndForgetDisconnectedSeries() {
        var history = new History(2);
        for (int i = 0; i < 3; i++) history.add(Reading.of(i));
        assertEquals(new BigDecimal("1.5"), history.mean());
        history.add(Reading.unavailable());
        assertEquals(0, history.size());
        assertThrows(IllegalStateException.class, history::mean);
    }

    @Test void replacedNetworksNeverInheritSamplesEvenWithMatchingIds() {
        record Network(String name) {}
        var calls = new AtomicInteger();
        var samples = new NetworkSamples<Network, Integer>(10, network -> calls.incrementAndGet());
        var a = new Network("factory");
        for (int i = 0; i < 1000; i++) assertEquals(1, samples.read(a, i % 10));
        assertEquals(2, samples.read(new Network("factory"), 9));
        assertEquals(3, samples.read(a, 10));
        assertEquals(4, samples.read(a, 0));
        samples.invalidate(a);
        assertEquals(5, samples.read(a, 0));
    }
}
