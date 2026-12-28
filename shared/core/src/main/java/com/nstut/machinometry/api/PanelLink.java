package com.nstut.machinometry.api;

import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;

/** Server thread only. Selections must never keep a player or dimension loaded. */
final class PanelLink {
    private static final Map<Object, Selection> pending = new WeakHashMap<>();

    private static final class Selection {
        final WeakReference<Object> source;
        final long start;
        Selection(Object source, long start) {
            this.source = new WeakReference<>(source);
            this.start = start;
        }
    }

    static Object select(Object player, Object probe, long tick) {
        Selection first = pending.remove(player);
        if (first != null && tick >= first.start && tick - first.start < 1200) {
            Object source = first.source.get();
            if (source != null) return source;
        }
        pending.put(player, new Selection(probe, tick));
        return null;
    }

    static void cancel(Object player) { pending.remove(player); }

    // A chunk may be loaded without ticking. Allow both possible tick
    // orders when source and receiver are due on the same server tick.
    static boolean fresh(long sampled, long now, int interval) {
        return sampled != Long.MIN_VALUE && sampled <= now && now - sampled >= 0 && now - sampled <= interval;
    }

    static boolean withinRange(long x, long y, long z) {
        return x >= -64 && x <= 64 && y >= -64 && y <= 64 && z >= -64 && z <= 64
                && x*x + y*y + z*z <= 4096 && (x != 0 || y != 0 || z != 0);
    }
}
