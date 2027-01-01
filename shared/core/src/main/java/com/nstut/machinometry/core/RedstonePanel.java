package com.nstut.machinometry.core;

import java.math.BigDecimal;

/** Button mapping shared by all menu implementations. No slots hold real ingredients. */
public final class RedstonePanel {
    private final RedstoneControl control;
    private int exponent;

    private final int generation;
    public RedstonePanel(RedstoneControl control) {
        this.control = control;
        generation = control.generation();
    }

    public boolean current() { return generation == control.generation(); }

    /** Display state for vanilla slot menus. The client never parses localized labels. */
    public int alarmState() {
        RedstoneControl.Settings settings = control.snapshot();
        if (!settings.enabled) return 0;
        if ("pulse".equals(settings.mode)) return 2;
        if ("latch".equals(settings.mode)) return 3;
        return 1;
    }

    public boolean visible(int slot) {
        switch (slot) {
            case 12: return control.isFlow();
            case 7: return alarmState() >= 2;
            case 24: case 25: case 26: return alarmState() == 2;
            case 1: case 2: case 3: case 4: case 5:
            case 9: case 10: case 11: case 18: case 19: case 20: return alarmState() != 0;
            default: return true;
        }
    }

    private static String next(String current, String... values) {
        for (int i = 0; i < values.length; i++)
            if (values[i].equals(current)) return values[(i + 1) % values.length];
        return values[0];
    }

    private BigDecimal step() { return BigDecimal.ONE.scaleByPowerOfTen(exponent); }

    public String label(int slot) {
        RedstoneControl.Settings s = control.snapshot();
        switch (slot) {
            case 0: return s.enabled ? "ON" : "OFF";
            case 1: return s.op;
            case 2: return s.relative ? "%" : "native";
            case 3: return s.side;
            case 4: return s.mode;
            case 5: return s.missing;
            case 6: return s.duration + " t";
            case 7: return "reset";
            case 8: return "default";
            case 9: case 18: return "-" + step().toPlainString();
            case 10: return s.threshold.toPlainString() + (s.relative ? "%" : "");
            case 11: case 20: return "+" + step().toPlainString();
            case 12: return s.window == 1 ? "tick" : (s.window / 20) + "s";
            case 13: return step().toPlainString();
            case 15: case 24: return "-";
            case 16: return s.scale == null ? "auto" : s.scale.toPlainString();
            case 17: case 26: return "+";
            case 19: return s.band.toPlainString() + (s.relative ? "%" : "");
            case 25: return s.duration + " t";
            default: return "";
        }
    }

    /** Toggle one output in the bit order used by RedstoneControl.sideMask. */
    public boolean toggleSide(int bitIndex) {
        if (bitIndex < 0 || bitIndex >= 6) return false;
        RedstoneControl.Settings s = control.snapshot();
        s.side = RedstoneControl.sideName(RedstoneControl.sideMask(s.side) ^ (1 << bitIndex));
        control.apply(s);
        return true;
    }

    /** A false result means only the menu itself changed. */
    public boolean click(int slot) {
        RedstoneControl.Settings s = control.snapshot();
        BigDecimal delta = step();
        String edit;
        switch (slot) {
            case 0: edit = s.enabled ? "off" : s.op + s.threshold.toPlainString() + (s.relative ? "%" : ""); break;
            case 1: edit = next(s.op, ">=", ">", "<=", "<", "=", "!=")
                    + s.threshold.toPlainString() + (s.relative ? "%" : ""); break;
            case 2: edit = s.op + (s.relative ? s.threshold.toPlainString() : "100%"); break;
            case 3: edit = next(s.side, "all", "north", "east", "south", "west", "up", "down"); break;
            case 4: edit = next(s.mode, "level", "pulse", "latch"); break;
            case 5: edit = "missing=" + next(s.missing, "low", "high", "hold"); break;
            case 7: edit = "reset"; break;
            case 8: edit = "default"; break;
            case 9: case 11:
                BigDecimal value = s.threshold.add(slot == 9 ? delta.negate() : delta);
                if (s.relative) value = value.max(BigDecimal.ZERO).min(BigDecimal.valueOf(100));
                edit = s.op + value.toPlainString() + (s.relative ? "%" : "");
                break;
            case 12:
                if (!control.isFlow()) return false;
                edit = s.window == 1 ? "window=1s" : s.window == 20 ? "window=10s" : "window=tick";
                break;
            case 13:
                exponent = exponent == 6 ? -3 : exponent + 1;
                return false;
            case 15: case 17:
                BigDecimal scale = s.scale == null ? BigDecimal.ZERO : s.scale;
                scale = scale.add(slot == 15 ? delta.negate() : delta);
                edit = "scale=" + (scale.signum() <= 0 ? "auto" : scale.toPlainString());
                break;
            case 16: edit = "scale=auto"; break;
            case 18: case 20:
                BigDecimal band = s.band.add(slot == 18 ? delta.negate() : delta).max(BigDecimal.ZERO);
                if (s.relative) band = band.min(BigDecimal.valueOf(100));
                edit = "h=" + band.toPlainString();
                break;
            case 24: case 26:
                int ticks = Math.max(1, delta.intValue());
                edit = "pulse=" + Math.max(1, Math.min(1200, s.duration + (slot == 24 ? -ticks : ticks)))
                        + " " + s.mode;
                break;
            default: return false;
        }
        // Presets enable the alarm when given a condition. The panel has its own switch.
        if (!s.enabled && (slot == 1 || slot == 2 || slot == 9 || slot == 11)) edit += " off";
        control.configure(edit);
        return true;
    }
}
