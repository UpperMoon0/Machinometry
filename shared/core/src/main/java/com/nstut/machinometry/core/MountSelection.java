package com.nstut.machinometry.core;

import java.lang.ref.WeakReference;

/** Server-side, per-panel selection. Never part of a copied alarm rule. */
public final class MountSelection {
    public interface Panel {
        MountSelection mount();
        default boolean isOffset() { return mount().id != null; }
        default void mountChanged() {}
    }

    private String id;
    private int x, y, z, face;
    private WeakReference<Object> seen;
    private boolean invalid;

    public int x() { return x; }
    public int y() { return y; }
    public int z() { return z; }
    public int face() { return face; }

    public static boolean within(int x, int y, int z, int tx, int ty, int tz) {
        double a = (double)x - tx, b = (double)y - ty, c = (double)z - tz;
        double distance = a*a + b*b + c*c;
        return distance > 0 && distance <= 64;
    }

    public boolean reachable(int px, int py, int pz) {
        return !invalid && within(px, py, pz, x, y, z);
    }

    public void select(int x, int y, int z, int face, String id, Object machine) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.face = face;
        this.id = id;
        seen = machine == null ? null : new WeakReference<>(machine);
        invalid = false;
    }

    public void unloaded() { seen = null; }

    /** A replacement while observed must be explicitly selected again. */
    public boolean matches(Object machine, String name) {
        if (invalid || machine == null || !name.equals(id) || (seen != null && seen.get() != machine)) {
            invalid = true;
            return false;
        }
        if (seen == null) seen = new WeakReference<>(machine);
        return true;
    }

    public String save() {
        return id == null ? "" : x + "," + y + "," + z + "," + face + "," + id + "," + invalid;
    }

    public void load(String data) {
        select(0, 0, 0, 0, null, null);
        if (data.isEmpty()) return;
        invalid = true;
        id = "";
        if (data.length() > 512) return;
        String[] fields = data.split(",", -1);
        if (fields.length != 6 || fields[4].isEmpty()) return;
        try {
            int side = Integer.parseInt(fields[3]);
            if (side < 0 || side >= 6) return;
            select(Integer.parseInt(fields[0]), Integer.parseInt(fields[1]),
                    Integer.parseInt(fields[2]), side, fields[4], null);
            invalid = !"false".equals(fields[5]);
        } catch (NumberFormatException ignored) {
            // Keep corrupt bindings disconnected instead of sampling an unrelated neighbor.
        }
    }
}
