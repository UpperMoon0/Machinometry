package com.nstut.machinometry.api;

import java.math.BigDecimal;
import java.math.MathContext;

/** Consecutive valid samples only. A disconnect starts a new series. */
public final class History {
    private final BigDecimal[] samples;
    private int cursor;
    private int count;

    public History(int size) {
        if (size < 1 || size > 4096) throw new IllegalArgumentException("History size");
        samples = new BigDecimal[size];
    }

    private int continuous;
    private long lastTick;
    private int cadence;
    private BigDecimal limit;

    /** Keep the ordinary sample history independent of timing and scale changes. */
    void add(Reading sample, long now, int interval) {
        int length = continuous > 0 && interval > 0 && cadence == interval
                && now > lastTick && now - lastTick == interval && limit.compareTo(sample.capacity()) == 0
                ? continuous + 1 : 1;
        add(sample);
        if (!sample.available() || interval <= 0) return;
        continuous = Math.min(length, samples.length);
        lastTick = now;
        cadence = interval;
        limit = sample.capacity();
    }

    /** Only inspect observed transitions. A stop between opposite directions is one reversal. */
    Trend trend() {
        if (continuous < 2) return null;
        int start = (cursor + samples.length - continuous) % samples.length;
        BigDecimal first = samples[start], previous = first;
        int sign = first.signum(), reversals = 0, stops = 0, starts = 0;
        long stable = 0;
        for (int i = 1; i < continuous; i++) {
            BigDecimal value = samples[(start + i) % samples.length];
            stable = value.compareTo(previous) == 0 ? stable + cadence : 0;
            if (value.signum() == 0) {
                if (previous.signum() != 0) stops++;
            } else {
                if (previous.signum() == 0) starts++;
                if (sign != 0 && sign != value.signum()) reversals++;
                sign = value.signum();
            }
            previous = value;
        }
        return new Trend((continuous - 1L) * cadence, stable, previous.subtract(first), reversals, stops, starts);
    }

    static final class Trend {
        final long ticks, stable;
        final BigDecimal delta;
        final int reversals, stops, starts;

        Trend(long ticks, long stable, BigDecimal delta, int reversals, int stops, int starts) {
            this.ticks = ticks;
            this.stable = stable;
            this.delta = delta;
            this.reversals = reversals;
            this.stops = stops;
            this.starts = starts;
        }
    }

    String inspection(String unit) {
        Trend t = trend();
        if (t == null) return count == 0 ? "No valid samples" : "Waiting for a second sample";
        String window = t.ticks + " ticks | ";
        if ("RPM".equalsIgnoreCase(unit))
            return window + "reversals " + t.reversals + " | stops " + t.stops;
        return window + "Δ " + compact(t.delta) + " " + unit + " | flat " + t.stable
                + "t | 0→ " + t.starts + " | →0 " + t.stops;
    }

    public void add(Reading sample) {
        continuous = 0;
        if (!sample.available()) {
            cursor = count = 0;
            return;
        }
        samples[cursor] = sample.value();
        cursor = (cursor + 1) % samples.length;
        count = Math.min(count + 1, samples.length);
    }

    public int capacity() { return samples.length; }
    public int size() { return count; }

    /** Compute extrema on inspection only. */
    private BigDecimal extreme(boolean high) {
        if (count == 0) throw new IllegalStateException("Empty history");
        BigDecimal value = samples[0];
        for (int i = 1; i < count; i++)
            value = high ? value.max(samples[i]) : value.min(samples[i]);
        return value;
    }

    public BigDecimal minimum() { return extreme(false); }
    public BigDecimal maximum() { return extreme(true); }

    public String summary() {
        if (count == 0) return "—";
        return compact(mean()) + " [" + compact(minimum()) + "…" + compact(maximum()) + "]";
    }

    private static String compact(BigDecimal value) {
        return value.round(new MathContext(5)).stripTrailingZeros().toPlainString();
    }

    public BigDecimal mean() {
        if (count == 0) throw new IllegalStateException("Empty history");
        BigDecimal sum = BigDecimal.ZERO;
        for (int i = 0; i < count; i++) sum = sum.add(samples[i]);
        return sum.divide(BigDecimal.valueOf(count), MathContext.DECIMAL64);
    }
}
