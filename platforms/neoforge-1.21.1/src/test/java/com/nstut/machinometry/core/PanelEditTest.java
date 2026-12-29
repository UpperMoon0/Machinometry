package com.nstut.machinometry.core;

import java.util.ArrayList;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PanelEditTest {
    @Test void numericFieldsCannotChangeOtherSettings() {
        var settings = RedstoneControl.gauge().snapshot();
        settings.enabled = true;
        assertThrows(IllegalArgumentException.class, () -> PanelEdit.setNumber(settings, 6, "5 off"));
        assertThrows(IllegalArgumentException.class, () -> PanelEdit.setNumber(settings, 7, "20 south"));
        assertTrue(settings.enabled);
    }

    @Test void intervalIsAtomicAndRestrictedToFlowMeters() {
        var c = RedstoneControl.flow("ITEM",false);
        var edit = new PanelEdit();
        for (int ticks : new int[]{20,200,1}) {
            var s = c.snapshot();
            s.window = ticks;
            s.explicitWindow = true;
            var values = new ArrayList<Integer>();
            PanelEdit.send(s, values::add);
            var gauge = RedstoneControl.gauge();
            var bad = new PanelEdit();
            for (int id : values) {
                assertFalse(bad.receive(id, gauge));
                assertEquals(id == 101, edit.receive(id, c));
            }
            assertEquals(ticks,c.window());
            assertEquals(1,gauge.window());
        }
    }

    @Test void everySelectionRoundTripsAndPreservesLegacyButtonIds() {
        RedstoneControl source = RedstoneControl.probe();
        RedstoneControl dest = RedstoneControl.gauge();
        PanelEdit edit = new PanelEdit();
        for (int mask = 0; mask < 64; mask++) {
            source.configure(RedstoneControl.sideName(mask));
            var buttons = new ArrayList<Integer>();
            PanelEdit.send(source.snapshot(), buttons::add);
            if (mask == 63) assertEquals(20, buttons.get(3));
            if (Integer.bitCount(mask) == 1) assertEquals(21 + Integer.numberOfTrailingZeros(mask), buttons.get(3));
            String before = dest.save();
            for (int id : buttons) {
                assertTrue(id >= 0 && id < 128);
                assertEquals(before, dest.save());
                assertEquals(id == 101, edit.receive(id, dest));
            }
            assertEquals(source.save(), dest.save());
        }
    }

    @Test void invalidOrIncompleteFaceCodesDiscardTheDraft() {
        RedstoneControl dest = RedstoneControl.gauge();
        PanelEdit edit = new PanelEdit();
        String before = dest.save();
        for (int[] sides : new int[][]{{27}, {63}, {64}, {72}, {64, 21}, {64, 64}, {64, 80}, {64, -1}}) {
            for (int id : new int[]{100, 3, 10}) assertFalse(edit.receive(id, dest));
            for (int id : sides) assertFalse(edit.receive(id, dest));
            for (int id : new int[]{30, 40, 51, 62, 50, 62, 62, 54, 62, 101}) assertFalse(edit.receive(id, dest));
            assertEquals(before, dest.save());
        }
    }

    @Test void atomicSettingsRoundTrip() {
        RedstoneControl source = RedstoneControl.probe();
        source.configure("<-12.005 h=0.02 scale=256 pulse=1200 down missing=hold");
        var buttons = new ArrayList<Integer>();
        PanelEdit.send(source.snapshot(), buttons::add);
        RedstoneControl dest = RedstoneControl.gauge();
        PanelEdit edit = new PanelEdit();
        String before = dest.save();
        for (int id : buttons) {
            assertTrue(id >= 0 && id < 128);
            assertEquals(before, dest.save());
            assertEquals(id == 101, edit.receive(id, dest));
        }
        assertEquals(source.save(), dest.save());
    }

    @Test void malformedAndOversizedDraftsCannotCommit() {
        RedstoneControl dest = RedstoneControl.probe();
        String before = dest.save();
        var edit = new PanelEdit();
        for (int id : new int[]{100, 3, 12, 21, 30, 40, 51, 101}) assertFalse(edit.receive(id, dest));
        for (int id : new int[]{100, 3, 12, 21, 30, 40}) assertFalse(edit.receive(id, dest));
        for (int i = 0; i < 50; i++) assertFalse(edit.receive(52, dest));
        for (int id : new int[]{62, 50, 62, 62, 54, 62, 101}) assertFalse(edit.receive(id, dest));
        assertEquals(before, dest.save());
    }
}
