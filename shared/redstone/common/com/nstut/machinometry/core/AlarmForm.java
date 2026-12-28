package com.nstut.machinometry.core;

import java.math.BigDecimal;

/** Presentation choices expressed using the existing, server-validated panel protocol. */
final class AlarmForm {
    private AlarmForm() {}

    static String state(RedstoneControl.Settings rule) {
        // Keep advanced rules from paper, legacy screens and older worlds verbatim.
        if (rule.relative && rule.scale == null && rule.band.signum() == 0) {
            if (rule.op.equals(">=") && rule.threshold.compareTo(BigDecimal.valueOf(100)) == 0) return "stateOn";
            if (rule.op.equals("<=") && rule.threshold.signum() == 0) return "stateOff";
        }
        return "stateSaved";
    }

    static void setState(RedstoneControl.Settings draft, String state) {
        if ("stateSaved".equals(state)) return;
        if (!"stateOn".equals(state) && !"stateOff".equals(state)) throw new IllegalArgumentException();
        draft.relative = true;
        draft.op = state.equals("stateOn") ? ">=" : "<=";
        draft.threshold = state.equals("stateOn") ? BigDecimal.valueOf(100) : BigDecimal.ZERO;
        draft.band = BigDecimal.ZERO;
        draft.scale = null;
    }

    static void pulseDuration(RedstoneControl.Settings draft, String ticks) {
        // An incomplete edit in the detached pulse field must never block another mode.
        if (draft.mode.equals("pulse")) PanelEdit.setNumber(draft, 8, ticks.trim());
    }
}
