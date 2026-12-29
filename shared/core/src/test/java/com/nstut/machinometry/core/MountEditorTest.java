package com.nstut.machinometry.core;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MountEditorTest implements MountSelection.Panel, MountEditor.Actions {
    private final MountSelection mount = new MountSelection();
    private int writes;
    private final MountEditor editor = new MountEditor(this, -30, 45, 10, 2, this);

    public MountSelection mount() { return mount; }
    public String preview(int x, int y, int z) { return "test:machine"; }
    public void direct() { writes++; mount.load(""); }
    public boolean bind(int x, int y, int z, int face) {
        writes++;
        mount.select(x, y, z, face, "test:machine", this);
        return true;
    }

    @Test void directAndOffsetHaveIndependentSaveAndBack() {
        editor.press(14);
        assertEquals("-30, 45, 11", editor.value(10));
        editor.press(2);
        editor.press(9);
        assertFalse(isOffset());
        editor.press(12);
        assertEquals(-29, mount.x());
        assertEquals(5, mount.face());
        editor.press(13);
        editor.press(14);
        assertTrue(isOffset());
        editor.press(14);
        assertEquals("1", editor.value(1));
        editor.press(13);
        editor.press(12);
        assertFalse(isOffset());
    }

    @Test void invalidDraftOrConcurrentChangeCannotOverwriteTarget() {
        editor.press(14);
        for (int i = 0; i < 12; i++) editor.press(2);
        assertEquals("8", editor.value(1));
        editor.press(12);
        assertEquals(0, writes);
        editor.press(6);
        mount.select(-29, 45, 10, 3, "test:other", this);
        editor.press(12);
        assertEquals("changed", editor.key(15));
        assertEquals(0, writes);
        assertEquals(-29, mount.x());
    }

    @Test void typedOffsetsAreBoundedAndDoNotWriteBeforeSave() {
        assertFalse(editor.input(3));
        editor.press(14);
        assertFalse(editor.input(-1));
        assertFalse(editor.input(57));
        assertTrue(editor.input(0));
        assertEquals("range", editor.key(15));
        editor.press(12);
        assertEquals(0, writes);
        editor.input(42);
        editor.input(56);
        assertEquals("pending", editor.key(15));
        assertEquals(0, writes);
        editor.press(12);
        assertEquals(-38, mount.x());
        assertEquals(5, mount.face());
        assertEquals(1, writes);
    }
}
