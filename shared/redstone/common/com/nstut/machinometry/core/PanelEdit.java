package com.nstut.machinometry.core;

import java.util.function.IntConsumer;

/**
 * Transaction on vanilla menu button IDs, including the older signed-byte protocol.
 * Only allow the known option codes and bounded decimal literals. Nothing changes
 * until the complete draft has been received and validated on the server.
 */
public final class PanelEdit {
    static final String[] OPS = {">=", ">", "<=", "<", "=", "!="};
    static final String[] SIDES = {"all", "north", "east", "south", "west", "up", "down"};
    static final String[] MODES = {"level", "pulse", "latch"};
    static final String[] MISSING = {"low", "high", "hold"};
    private static final int BEGIN = 100, APPLY = 101, RESET = 102;
    // Two groups of three bits keep custom selections clear of existing button IDs.
    private static final int SIDE_LOW = 64, SIDE_HIGH = 72;
    private static final String DIGITS = "0123456789.-";
    private final StringBuilder number = new StringBuilder();
    private RedstoneControl.Settings draft;
    private int field, sideLow;

    static void send(RedstoneControl.Settings s, IntConsumer send) {
        send.accept(BEGIN);
        send.accept((s.enabled ? 1 : 0) + (s.relative ? 2 : 0));
        send.accept(10 + index(OPS, s.op));
        int mask = RedstoneControl.sideMask(s.side);
        if (mask == 63 || Integer.bitCount(mask) == 1) {
            send.accept(20 + index(SIDES, RedstoneControl.sideName(mask)));
        } else {
            send.accept(SIDE_LOW + (mask & 7));
            send.accept(SIDE_HIGH + (mask >> 3));
        }
        send.accept(30 + index(MODES, s.mode));
        send.accept(40 + index(MISSING, s.missing));
        decimal(s.threshold.toPlainString(), send);
        decimal(s.band.toPlainString(), send);
        decimal(s.scale == null ? "" : s.scale.toPlainString(), send);
        decimal(Integer.toString(s.duration), send);
        // Old clients send APPLY immediately. Preserve the server interval in that case.
        if (s.window != 1) send.accept(s.window == 20 ? 104 : 105);
        else if (s.explicitWindow) send.accept(103);
        send.accept(APPLY);
    }

    private static int index(String[] options, String value) {
        for (int i = 0; i < options.length; i++) if (options[i].equals(value)) return i;
        throw new IllegalArgumentException();
    }

    private static void decimal(String text, IntConsumer send) {
        for (int i = 0; i < text.length(); i++) send.accept(50 + DIGITS.indexOf(text.charAt(i)));
        send.accept(62);
    }

    public boolean receive(int id, RedstoneControl control) {
        if (id == BEGIN) {
            draft = new RedstoneControl.Settings(false);
            draft.window = control.window();
            field = 0;
            sideLow = -1;
            number.setLength(0);
            return false;
        }
        if (id == RESET) {
            draft = null;
            control.configure("reset");
            return true;
        }
        if (draft == null) return false;
        try {
            if (field == 0 && id >= 0 && id <= 3) {
                draft.enabled = (id & 1) != 0;
                draft.relative = (id & 2) != 0;
            } else if (field == 1 && id >= 10 && id < 10 + OPS.length) draft.op = OPS[id - 10];
            else if (field == 2) {
                if (sideLow >= 0) {
                    if (id < SIDE_HIGH || id >= SIDE_HIGH + 8) throw new IllegalArgumentException();
                    draft.side = RedstoneControl.sideName(sideLow | ((id - SIDE_HIGH) << 3));
                } else if (id >= SIDE_LOW && id < SIDE_LOW + 8) {
                    sideLow = id - SIDE_LOW;
                    return false;
                } else if (id >= 20 && id < 20 + SIDES.length) draft.side = SIDES[id - 20];
                else throw new IllegalArgumentException();
            } else if (field == 3 && id >= 30 && id < 30 + MODES.length) draft.mode = MODES[id - 30];
            else if (field == 4 && id >= 40 && id < 40 + MISSING.length) draft.missing = MISSING[id - 40];
            else if (field >= 5 && field <= 8 && id >= 50 && id < 62 && number.length() < 32) {
                number.append(DIGITS.charAt(id - 50));
                return false;
            } else if (field >= 5 && field <= 8 && id == 62) {
                String value = number.toString();
                number.setLength(0);
                setNumber(draft, field, value);
            } else if (field == 9 && control.isFlow() && id >= 103 && id <= 105) {
                draft.window = id == 103 ? 1 : id == 104 ? 20 : 200;
            } else if ((field == 9 || field == 10) && id == APPLY) {
                control.apply(draft);
                draft = null;
                return true;
            } else {
                draft = null;
                return false;
            }
            field++;
        } catch (IllegalArgumentException invalid) {
            draft = null;
        }
        return false;
    }

    static void setNumber(RedstoneControl.Settings s, int field, String value) {
        if (value.length() > 32) throw new IllegalArgumentException();
        switch (field) {
            case 5:
                if (!value.matches("-?[0-9]+(?:\\.[0-9]+)?")) throw new IllegalArgumentException();
                boolean enabled = s.enabled;
                s.parse(s.op + value + (s.relative ? "%" : ""));
                s.enabled = enabled;
                break;
            case 6:
                if (!value.matches("[0-9]+(?:\\.[0-9]+)?")) throw new IllegalArgumentException();
                s.parse("h=" + value);
                break;
            case 7:
                if (!value.isEmpty() && !value.matches("[0-9]+(?:\\.[0-9]+)?")) throw new IllegalArgumentException();
                s.parse("scale=" + (value.isEmpty() ? "auto" : value)); break;
            case 8:
                if (!value.matches("[0-9]{1,4}")) throw new IllegalArgumentException();
                String mode = s.mode;
                s.parse("pulse=" + value);
                s.mode = mode;
                break;
            default: throw new IllegalArgumentException();
        }
    }
}
