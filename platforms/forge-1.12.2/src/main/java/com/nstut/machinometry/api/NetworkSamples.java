package com.nstut.machinometry.api;

import java.util.HashMap;
import java.lang.ref.ReferenceQueue;
import java.lang.ref.WeakReference;
import java.util.function.Function;

/**
 * Logical-server cache. Resolve the source again before every read. Keys use
 * identity equality. Immutable snapshots must never retain their key.
 */
public final class NetworkSamples<N, S> {
    private static final class Entry<S> {
        final long tick;
        final S snapshot;
        Entry(long tick, S snapshot) { this.tick = tick; this.snapshot = snapshot; }
    }
    private static final class Key<N> extends WeakReference<N> {
        private final int hash;
        Key(N network, ReferenceQueue<N> queue) {
            super(java.util.Objects.requireNonNull(network), queue);
            hash = System.identityHashCode(network);
        }
        @Override public int hashCode() { return hash; }
        @Override public boolean equals(Object other) {
            if (other == this) return true;
            N source = get();
            return source != null && other instanceof Key<?> && ((Key<?>) other).get() == source;
        }
    }
    private final ReferenceQueue<N> queue = new ReferenceQueue<>();
    private final HashMap<Key<N>, Entry<S>> entries = new HashMap<>();
    private final int period;
    private final Function<N, S> sampler;

    public NetworkSamples(int period, Function<N, S> sampler) {
        if (period <= 0) throw new IllegalArgumentException("Sample period");
        this.period = period;
        this.sampler = sampler;
    }

    public synchronized S read(N network, long tick) {
        for (java.lang.ref.Reference<?> dead = queue.poll(); dead != null; dead = queue.poll()) entries.remove(dead);
        Key<N> key = new Key<>(network, queue);
        Entry<S> entry = entries.get(key);
        if (entry == null || tick < entry.tick || tick - entry.tick >= period) {
            entry = new Entry<>(tick, sampler.apply(network));
            entries.put(key, entry);
        }
        return entry.snapshot;
    }

    public synchronized void invalidate(N network) { entries.remove(new Key<>(network, null)); }
}
