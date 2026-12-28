package com.nstut.machinometry.core;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AlarmFormTest {
    private static void send(RedstoneControl control, RedstoneControl.Settings rule) {
        PanelEdit editor = new PanelEdit();
        PanelEdit.send(rule, id -> editor.receive(id, control));
    }

    @Test void binaryTriggersDoNotInvertTheComparatorOrTreatMissingAsOff() {
        var control = RedstoneControl.probe();
        for (String state : new String[]{"stateOn", "stateOff"}) {
            var draft = control.snapshot();
            draft.enabled = true;
            AlarmForm.setState(draft, state);
            send(control, draft);
            assertEquals(state, AlarmForm.state(control.snapshot()));
            control.sample(0, 1, true, 0);
            assertEquals(state.equals("stateOff"), control.powered());
            assertEquals(0, control.signal());
            control.sample(1, 1, true, 1);
            assertEquals(state.equals("stateOn"), control.powered());
            assertEquals(15, control.signal());
            control.sample(0, 1, false, 2);
            assertFalse(control.powered());
        }
    }

    @Test void legacyNumericRuleSurvivesUnrelatedEdits() {
        var control = RedstoneControl.probe();
        control.configure(">=0.75 h=0.3 scale=2 north pulse=12 missing=hold");
        var draft = control.snapshot();
        assertEquals("stateSaved", AlarmForm.state(draft));
        AlarmForm.setState(draft, "stateSaved");
        draft.side = "south";
        String expected = control.save().replace("north", "south");
        send(control, draft);
        assertEquals(expected, control.save());
        AlarmForm.setState(draft, "stateOff");
        assertNull(draft.scale);
        assertEquals(0, draft.band.signum());
        assertEquals("hold", draft.missing);
        assertEquals(12, draft.duration);
    }

    @Test void inactivePulseFieldPreservesTheSavedDuration() {
        var draft = RedstoneControl.probe().snapshot();
        draft.duration = 34;
        for (String mode : new String[]{"level", "latch"}) {
            draft.mode = mode;
            AlarmForm.pulseDuration(draft, "");
            assertEquals(34, draft.duration);
        }
        draft.mode = "pulse";
        assertThrows(IllegalArgumentException.class, () -> AlarmForm.pulseDuration(draft, "1201"));
        AlarmForm.pulseDuration(draft, " 17 ");
        assertEquals(17, draft.duration);
    }

    @Test void signedRotationAndMagnitudeUseDifferentComparisons() {
        var control = RedstoneControl.probe();
        var rule = control.snapshot();
        rule.enabled = true;
        rule.op = "<";
        rule.relative = false;
        PanelEdit.setNumber(rule, 5, "-32");
        send(control, rule);
        control.sample(-64, 128, true, 0);
        assertTrue(control.powered());
        control.sample(64, 128, true, 1);
        assertFalse(control.powered());
        rule.op = ">=";
        rule.relative = true;
        PanelEdit.setNumber(rule, 5, "50");
        send(control, rule);
        control.sample(64, 128, true, 2);
        assertTrue(control.powered());
        control.sample(-64, 128, true, 3);
        assertTrue(control.powered());
    }
}
