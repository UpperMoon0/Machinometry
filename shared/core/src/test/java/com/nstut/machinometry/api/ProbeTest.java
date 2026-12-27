package com.nstut.machinometry.api;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

class ProbeTest {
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
