package com.nstut.machinometry.fabric;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ViewTotalsTest {
    @Test void aggregateOverflowCannotTriggerAnAlarm() {
        var totals = new ViewTotals();
        assertTrue(totals.add(Long.MAX_VALUE / 2, Long.MAX_VALUE));
        assertFalse(totals.add(Long.MAX_VALUE / 2, Long.MAX_VALUE));
        assertFalse(totals.reading().available());
        assertEquals(0, totals.reading().comparatorSignal());
    }

    @Test void nearFullIsNotFull() {
        var totals = new ViewTotals();
        assertTrue(totals.add(Long.MAX_VALUE - 1, Long.MAX_VALUE));
        assertEquals(14, totals.reading().comparatorSignal());
        assertTrue(totals.add(1, 0));
        assertEquals(15, totals.reading().comparatorSignal());
    }

    @Test void preservesExactBoundary() {
        var totals = new ViewTotals();
        assertTrue(totals.add(1, 2));
        assertTrue(totals.add(5, Long.MAX_VALUE - 2));
        assertEquals(6, totals.reading().amount());
        assertEquals(Long.MAX_VALUE, totals.reading().capacity());
    }
}
