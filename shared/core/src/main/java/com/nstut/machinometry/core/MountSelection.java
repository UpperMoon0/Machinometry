package com.nstut.machinometry.core;

import java.lang.ref.WeakReference;

/** Server-side, per-panel selection. Never part of a copied alarm rule. */
public final class MountSelection {
    /** Optional per-part persistence. Never substitute the marker of the surrounding cable. */
    public interface Part {
        /** A canonical UUID or an empty string. Only a confirmed bind may create a marker. */
        String machinometryMarker(boolean create);
    }

    public interface Panel {
        MountSelection mount();
        default boolean isOffset() { return mount().id != null; }
        default void mountChanged() {}
    }

    private String id;
    private String marker;
    private int x, y, z, face;
    private WeakReference<Object> seen, chunk;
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
        select(x, y, z, face, id, machine, "");
    }

    // A detachable part must never inherit the identity of its enclosing cable.
    public void select(int x, int y, int z, int face, String id, Object machine, String marker) {
        if (machine instanceof Part) marker = ((Part) machine).machinometryMarker(true);
        this.marker = marker == null ? "" : marker;
        this.x = x;
        this.y = y;
        this.z = z;
        this.face = face;
        // Forge 1.12.2 swaps vanilla block IDs while keeping the same furnace tile.
        this.id = hostId(id);
        chunk = null;
        seen = machine == null ? null : new WeakReference<>(machine);
        invalid = false;
    }

    private static String hostId(String name) {
        return "minecraft:lit_furnace".equals(name) ? "minecraft:furnace" : name;
    }

    public void unloaded() { seen = null; chunk = null; }

    /** A host chunk can unload and reload entirely between two gauge ticks. */
    public void trackChunk(Object loadedChunk) {
        if (chunk != null && chunk.get() == loadedChunk) return;
        if (chunk != null) seen = null;
        chunk = new WeakReference<>(loadedChunk);
    }

    /** Verify a pinned live reference, or a durable host marker after either chunk reloads. */
    public boolean matches(Object machine, String name, String currentMarker) {
        if (machine instanceof Part)
            currentMarker = ((Part) machine).machinometryMarker(false);
        if (invalid || machine == null || !hostId(name).equals(id)
                || (seen != null && seen.get() != machine)
                || (marker.isEmpty() ? seen == null : !marker.equals(currentMarker))) {
            invalid = true;
            return false;
        }
        if (seen == null) seen = new WeakReference<>(machine);
        return true;
    }

    public String save() {
        return id == null ? "" : x + "," + y + "," + z + "," + face + "," + id + "," + invalid + "," + marker;
    }

    public void load(String data) {
        select(0, 0, 0, 0, null, null);
        if (data.isEmpty()) return;
        invalid = true;
        id = "";
        if (data.length() > 512) return;
        String[] fields = data.split(",", -1);
        if ((fields.length != 6 && fields.length != 7) || fields[4].isEmpty()) return;
        try {
            int side = Integer.parseInt(fields[3]);
            if (side < 0 || side >= 6) return;
            select(Integer.parseInt(fields[0]), Integer.parseInt(fields[1]),
                    Integer.parseInt(fields[2]), side, fields[4], null);
            // Older saves and unmarked parts have no durable identity. Keep the
            // coordinates for inspection, but require confirmation before sampling.
            marker = fields.length == 7 ? fields[6] : "";
            invalid = !"false".equals(fields[5]) || marker.isEmpty()
                    || !java.util.UUID.fromString(marker).toString().equals(marker);
        } catch (IllegalArgumentException ignored) {
            invalid = true;
        }
    }
}
