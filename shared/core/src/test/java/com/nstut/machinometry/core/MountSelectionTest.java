package com.nstut.machinometry.core;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MountSelectionTest {
    @Test void reloadBetweenSamplesStillRequiresTheSameMarker() {
        Object first = new Object();
        for (String marker : new String[]{ORIGINAL, REPLACEMENT, ""}) {
            MountSelection mount = new MountSelection();
            mount.select(1, 2, 3, 4, "test:host", new Object(), ORIGINAL);
            mount.trackChunk(first);
            mount.trackChunk(new Object());
            assertEquals(ORIGINAL.equals(marker), mount.matches(new Object(), "test:host", marker));
        }
        MountSelection live = new MountSelection();
        live.select(1, 2, 3, 4, "test:host", new Object(), ORIGINAL);
        live.trackChunk(first);
        live.trackChunk(first);
        assertFalse(live.matches(new Object(), "test:host", ORIGINAL));
    }

    @Test void legacyFurnaceKeepsIdentityWhenItLights() {
        MountSelection selection = new MountSelection();
        Object furnace = new Object();
        selection.load("1,2,3,4,minecraft:lit_furnace,false," + ORIGINAL);
        assertTrue(selection.matches(furnace, "minecraft:furnace", ORIGINAL));
        assertTrue(selection.matches(furnace, "minecraft:lit_furnace", ORIGINAL));
        assertFalse(selection.matches(new Object(), "minecraft:furnace", ORIGINAL));
    }

    @Test void eightBlockRadiusCannotWrap() {
        assertTrue(MountSelection.within(0, 0, 0, 8, 0, 0));
        assertFalse(MountSelection.within(0, 0, 0, 8, 1, 0));
        assertFalse(MountSelection.within(2, 3, 4, 2, 3, 4));
        assertFalse(MountSelection.within(Integer.MAX_VALUE, 0, 0, Integer.MIN_VALUE, 0, 0));
    }

    private static final String ORIGINAL = "00000000-0000-4000-8000-000000000001";
    private static final String REPLACEMENT = "00000000-0000-4000-8000-000000000002";

    @Test void unchangedHostSurvivesBothChunkOrdersAndRestart() {
        MountSelection mount = new MountSelection();
        mount.select(-33, 62, 7, 4, "test:host", new Object(), ORIGINAL);
        String saved = mount.save();
        mount.load(saved);
        assertEquals(-33, mount.x());
        assertEquals(62, mount.y());
        assertEquals(7, mount.z());
        assertEquals(4, mount.face());
        Object reloaded = new Object();
        assertTrue(mount.matches(reloaded, "test:host", ORIGINAL));
        mount.unloaded();
        assertTrue(mount.reachable(-33, 62, 9));
        assertTrue(mount.matches(new Object(), "test:host", ORIGINAL));
        mount.load(saved);
        mount.unloaded();
        assertTrue(mount.matches(new Object(), "test:host", ORIGINAL));
        assertEquals(saved, mount.save());
    }

    @Test void replacementCannotInheritAnotherHostsObservers() {
        MountSelection a = new MountSelection(), b = new MountSelection();
        Object original = new Object();
        a.select(0, 0, 1, 2, "test:host", original, ORIGINAL);
        b.select(0, 0, 1, 3, "test:host", original, ORIGINAL);
        a.unloaded();
        b.load(b.save());
        Object replacement = new Object();
        assertFalse(a.matches(replacement, "test:host", ""));
        assertFalse(b.matches(replacement, "test:host", REPLACEMENT));
        a.load(a.save());
        assertFalse(a.reachable(0, 0, 0));
        assertFalse(a.matches(original, "test:host", ORIGINAL));
        a.select(0, 0, 1, 2, "test:host", replacement, REPLACEMENT);
        assertTrue(a.matches(replacement, "test:host", REPLACEMENT));
        assertFalse(b.matches(replacement, "test:host", REPLACEMENT));
    }

    @Test void partsDoNotUseTheEnclosingCablesIdentity() {
        MountSelection mount = new MountSelection();
        Object part = new Object();
        mount.select(0, 0, 1, 2, "test:cable", part);
        assertTrue(mount.matches(part, "test:cable", ORIGINAL));
        String saved = mount.save();
        assertFalse(mount.matches(new Object(), "test:cable", ORIGINAL));
        mount.select(0, 0, 1, 2, "test:cable", part);
        mount.unloaded();
        assertFalse(mount.matches(new Object(), "test:cable", ORIGINAL));
        mount.load(saved);
        assertFalse(mount.reachable(0, 0, 0));
    }

    @Test void noSilentMigrationFromUnmarkedOrCorruptWorldData() {
        MountSelection mount = new MountSelection();
        mount.load("1,0,0,1,test:host,false");
        assertEquals(1, mount.x());
        assertFalse(mount.reachable(0, 0, 0));
        mount.load("1,0,0,1,test:host,false,corrupt");
        assertFalse(mount.reachable(0, 0, 0));
        mount.load("1,0,0,6,test:host,false," + ORIGINAL);
        assertFalse(mount.reachable(0, 0, 0));
        mount.load("");
        assertEquals("", mount.save());
    }

    @Test void reloadedPartNeedsItsOwnMarkerEvenIfHostOrPartInstanceIsReused() {
        class Part implements MountSelection.Part {
            String id;
            public String machinometryMarker(boolean create) {
                if (create && id == null) id = ORIGINAL;
                return id;
            }
        }
        MountSelection m = new MountSelection();
        Part old = new Part();
        m.select(1, 2, 3, 4, "test:port", old, "");
        String saved = m.save();
        m.load(saved);
        Part restored = new Part();
        restored.id = old.id;
        assertTrue(m.matches(restored, "test:port", ""));
        restored.id = REPLACEMENT;
        assertFalse(m.matches(restored, "test:port", ORIGINAL));
        m.load(saved);
        Part blank = new Part();
        assertFalse(m.matches(blank, "test:port", ORIGINAL));
        assertNull(blank.id);
    }
}
