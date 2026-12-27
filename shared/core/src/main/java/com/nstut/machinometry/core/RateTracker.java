package com.nstut.machinometry.core;

import java.util.Arrays;

/**
 * Tick-based throughput tracker. Transfers are recorded only after the platform adapter has
 * established that the underlying transfer committed.
 */
public final class RateTracker {
    private static final int ONE_SECOND_TICKS = 20;
    private static final int TEN_SECOND_TICKS = 200;

    private final Window second = new Window(ONE_SECOND_TICKS);
    private final Window tenSeconds = new Window(TEN_SECOND_TICKS);

    // Even 200 maximum values fit in two separately accumulated 32-bit halves.
    // Keep both sums exact until converting to the public double rate.
    private static final class Window {
        private final long[] values;
        private long high, low;
        private int cursor, samples;

        Window(int size) { values = new long[size]; }

        void append(long value) {
            long old = values[cursor];
            high += (value >>> 32) - (old >>> 32);
            low += (value & 0xffffffffL) - (old & 0xffffffffL);
            values[cursor] = value;
            cursor = (cursor + 1) % values.length;
            samples = Math.min(samples + 1, values.length);
        }

        double rate() {
            return samples == 0 ? 0.0 : (high * 0x1.0p32 + low) * ONE_SECOND_TICKS / samples;
        }

        void clear() {
            Arrays.fill(values, 0);
            high = low = 0;
            cursor = samples = 0;
        }
    }

    private long currentTick;
    private long lastTick;
    private long total;
    private long peakTick;

    public void recordCommitted(long amount) {
        if (amount <= 0) return;
        currentTick = saturatingAdd(currentTick, amount);
        total = saturatingAdd(total, amount);
    }

    public void tick() {
        lastTick = currentTick;
        peakTick = Math.max(peakTick, currentTick);
        second.append(currentTick);
        tenSeconds.append(currentTick);
        currentTick = 0;
    }

    public long lastTick() { return lastTick; }
    public long total() { return total; }
    public long peakTick() { return peakTick; }

    /** Amount per second over the most recent one-second window. */
    public double oneSecondRate() {
        return second.rate();
    }

    /** Amount per second averaged over the most recent ten-second window. */
    public double tenSecondRate() {
        return tenSeconds.rate();
    }

    public void restoreTotal(long total) {
        this.total = Math.max(0, total);
    }

    public void resetRates() {
        second.clear();
        tenSeconds.clear();
        currentTick = lastTick = peakTick = 0;
    }

    private static long saturatingAdd(long a, long b) {
        if (b > 0 && a > Long.MAX_VALUE - b) return Long.MAX_VALUE;
        return a + b;
    }
}
