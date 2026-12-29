package com.nstut.machinometry.core;

import java.util.Arrays;
import java.math.BigDecimal;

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
        private BigDecimal rate;

        Window(int size) { values = new long[size]; }

        void append(long value) {
            long old = values[cursor];
            if (old != value) rate = null;
            high += (value >>> 32) - (old >>> 32);
            low += (value & 0xffffffffL) - (old & 0xffffffffL);
            values[cursor] = value;
            cursor = (cursor + 1) % values.length;
            samples = Math.min(samples + 1, values.length);
        }

        double rate() {
            return samples == 0 ? 0.0 : (high * 0x1.0p32 + low) * ONE_SECOND_TICKS / samples;
        }

        BigDecimal completedRate() {
            if (rate == null) {
                BigDecimal sum = high == 0 ? BigDecimal.valueOf(low)
                        : BigDecimal.valueOf(high).multiply(BigDecimal.valueOf(1L << 32)).add(BigDecimal.valueOf(low));
                rate = values.length == TEN_SECOND_TICKS ? sum.movePointLeft(1) : sum;
            }
            return rate;
        }

        void clear() {
            Arrays.fill(values, 0);
            high = low = 0;
            rate = null;
            cursor = samples = 0;
        }
    }

    // A neighboring machine may commit before or after this block entity ticks.
    // Keep both world ticks until the preceding one can be published as a whole.
    private final long[] stamps = {Long.MIN_VALUE, Long.MIN_VALUE};
    private final long[] committed = new long[2];
    private long published = Long.MIN_VALUE;

    public void recordCommitted(long amount, long time) {
        if (amount <= 0) return;
        int i = (int) (time & 1);
        committed[i] = saturatingAdd(stamps[i] == time ? committed[i] : 0, amount);
        stamps[i] = time;
        total = saturatingAdd(total, amount);
    }

    /** End of the last completed transfer bucket, or MIN_VALUE before timed sampling. */
    public long sampleTick() { return published == Long.MIN_VALUE ? published : published - 1; }

    public void tick(long time) {
        if (published == time) return;
        if (published != Long.MIN_VALUE && time != published + 1) {
            second.clear();
            tenSeconds.clear();
        }
        published = time;
        int i = (int) ((time - 1) & 1);
        currentTick = stamps[i] == time - 1 ? committed[i] : 0;
        stamps[i] = Long.MIN_VALUE;
        tick();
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

    /** A valid observation describes the local boundary, including idle ticks. */
    public boolean ready(int ticks) {
        if (ticks != 1 && ticks != 20 && ticks != 200) throw new IllegalArgumentException("Unsupported interval");
        return tenSeconds.samples >= ticks;
    }

    /** Transfers per tick or per second over a complete rolling window. */
    public BigDecimal reading(int ticks) {
        if (!ready(ticks)) throw new IllegalStateException("Incomplete flow interval");
        if (ticks == 1) return BigDecimal.valueOf(lastTick);
        return ticks == 20 ? second.completedRate() : tenSeconds.completedRate();
    }

    /** Number of consecutive completed buckets retained for the longest window. */
    public int retainedTicks() { return tenSeconds.samples; }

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
        published = Long.MIN_VALUE;
        Arrays.fill(stamps, Long.MIN_VALUE);
    }

    private static long saturatingAdd(long a, long b) {
        if (b > 0 && a > Long.MAX_VALUE - b) return Long.MAX_VALUE;
        return a + b;
    }
}
