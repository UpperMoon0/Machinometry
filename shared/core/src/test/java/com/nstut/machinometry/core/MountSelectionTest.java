package com.nstut.machinometry.core;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MountSelectionTest {
    @Test void eightBlockRadiusCannotWrap() {
        assertTrue(MountSelection.within(0, 0, 0, 8, 0, 0));
        assertFalse(MountSelection.within(0, 0, 0, 8, 1, 0));
        assertFalse(MountSelection.within(2, 3, 4, 2, 3, 4));
        assertFalse(MountSelection.within(Integer.MAX_VALUE, 0, 0, Integer.MIN_VALUE, 0, 0));
    }

    @Test void roundTripPreservesFaceAndInvalidation() {
        MountSelection mount = new MountSelection();
        mount.select(-33, 62, 7, 4, "test:host", new Object());
        mount.load(mount.save());
        assertEquals(-33, mount.x());
        assertEquals(62, mount.y());
        assertEquals(7, mount.z());
        assertEquals(4, mount.face());
        Object part = new Object();
        assertTrue(mount.matches(part, "test:host"));
        assertFalse(mount.matches(new Object(), "test:host"));
        mount.load(mount.save());
        assertFalse(mount.reachable(-33, 62, 9));
        assertFalse(mount.matches(part, "test:host"));
    }

    @Test void unloadAllowsFreshInstanceOfSameHostOnly() {
        MountSelection mount = new MountSelection();
        mount.select(0, 0, 1, 2, "test:host", new Object());
        mount.unloaded();
        assertTrue(mount.matches(new Object(), "test:host"));
        mount.unloaded();
        assertFalse(mount.matches(new Object(), "test:other"));
        mount.load("1,0,0,6,test:host,false");
        assertFalse(mount.reachable(0, 0, 0));
        mount.load("");
        assertEquals("", mount.save());
    }
}
