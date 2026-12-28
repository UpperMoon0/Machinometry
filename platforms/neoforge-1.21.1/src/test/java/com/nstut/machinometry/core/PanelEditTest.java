package com.nstut.machinometry.core;

import java.util.ArrayList;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PanelEditTest {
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
