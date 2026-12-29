package com.nstut.machinometry.core;

/** Per-menu draft. Client requests are button numbers, never arbitrary world coordinates. */
public final class MountEditor {
    public interface Actions {
        boolean bind(int x, int y, int z, int face);
        String preview(int x, int y, int z);
        void direct();
    }

    private final MountSelection.Panel panel;
    private final Actions actions;
    private final int[] origin, delta = new int[3];
    private final int facing;
    private int face;
    private boolean direct, open;
    private String status, saved;
    private static final String[] FACES = {"down", "up", "north", "south", "west", "east"};
    private static final int[] NEXT = {2, 0, 5, 4, 1, 3};

    public MountEditor(MountSelection.Panel panel, int x, int y, int z, int facing, Actions actions) {
        this.panel = panel;
        this.actions = actions;
        this.facing = facing;
        origin = new int[]{x, y, z};
    }

    public boolean open() { return open; }

    private void behind() {
        direct = true;
        face = facing;
        delta[0] = face == 4 ? 1 : face == 5 ? -1 : 0;
        delta[1] = face == 0 ? 1 : face == 1 ? -1 : 0;
        delta[2] = face == 2 ? 1 : face == 3 ? -1 : 0;
    }

    private boolean valid() {
        return MountSelection.within(0, 0, 0, delta[0], delta[1], delta[2]);
    }

    public void press(int button) {
        if (button == 14) {
            open = !open;
            if (!open) return;
            MountSelection m = panel.mount();
            saved = m.save();
            behind();
            if (panel.isOffset()) {
                direct = false;
                delta[0] = m.x() - origin[0];
                delta[1] = m.y() - origin[1];
                delta[2] = m.z() - origin[2];
                face = m.face();
            }
            status = direct ? "direct" : m.reachable(origin[0], origin[1], origin[2]) ? "linked" : "invalid";
            return;
        }
        if (!open) return;
        if (button == 12) {
            if (!saved.equals(panel.mount().save())) { status = "changed"; return; }
            if (direct) actions.direct();
            else if (!valid() || !actions.bind(x(), y(), z(), face)) { status = "failed"; return; }
            saved = panel.mount().save();
            status = direct ? "direct" : "linked";
            return;
        }
        if (button == 13) behind();
        else if (button == 9) {
            face = NEXT[face];
            direct = false;
        } else if (button >= 0 && button < 9 && button % 3 != 1) {
            int axis = button / 3;
            delta[axis] = Math.max(-8, Math.min(8, delta[axis] + button % 3 - 1));
            direct = false;
        } else return;
        status = direct ? "pendingDirect" : valid() ? "pending" : "range";
    }

    // While editing, IDs 0..50 encode an absolute signed offset per axis.
    // This fits the signed-byte menu protocol and avoids replaying incremental clicks.
    public boolean input(int id) {
        if (!open || id < 0 || id > 56) return false;
        if (id < 51) delta[id / 17] = id % 17 - 8;
        else face = id - 51;
        direct = false;
        status = valid() ? "pending" : "range";
        return true;
    }

    int side() { return face; }
    int x() { return origin[0] + delta[0]; }
    int y() { return origin[1] + delta[1]; }
    int z() { return origin[2] + delta[2]; }

    public String key(int slot) {
        if (!open) return slot == 14 ? "target" : null;
        switch (slot) {
            case 9: return "face." + FACES[face];
            case 10: return "position";
            case 11: return "block";
            case 12: return "save";
            case 13: return "behind";
            case 14: return "back";
            case 15: return saved.equals(panel.mount().save()) ? status : "changed";
            case 16: return "origin";
            default: return slot < 9 ? "axis" + slot : null;
        }
    }

    public String value(int slot) {
        if (!open) return "";
        if (slot < 9) return Integer.toString(delta[slot / 3]);
        if (slot == 10) return x() + ", " + y() + ", " + z();
        if (slot == 11) return valid() ? actions.preview(x(), y(), z()) : "—";
        if (slot == 16) return origin[0] + ", " + origin[1] + ", " + origin[2];
        return "";
    }
}
