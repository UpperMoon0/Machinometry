package com.nstut.machinometry.api;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

class ProbeTest {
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

    @Test void loadedButUntickedSourcesExpire() {
        assertFalse(PanelLink.fresh(Long.MIN_VALUE, 0, 10));
        assertTrue(PanelLink.fresh(30, 30, 10));
        assertTrue(PanelLink.fresh(30, 40, 10));
        assertFalse(PanelLink.fresh(30, 41, 10));
        assertFalse(PanelLink.fresh(30, 29, 10));
    }

    @Test void selectionExpiresAndDoesNotLeakAcrossPlayers() {
        Object a = new Object(), b = new Object(), source = new Object(), other = new Object();
        assertNull(PanelLink.select(a, source, 10));
        assertNull(PanelLink.select(b, other, 15));
        assertSame(source, PanelLink.select(a, other, 1209));
        assertNull(PanelLink.select(b, source, 1215));
        PanelLink.cancel(b);
        assertNull(PanelLink.select(b, source, 1216));
        PanelLink.cancel(b);
        assertTrue(PanelLink.withinRange(-64, 0, 0));
        assertFalse(PanelLink.withinRange(64, 1, 0));
        assertFalse(PanelLink.withinRange(0, 0, 0));
        assertFalse(PanelLink.withinRange(4294967295L, 0, 0));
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
