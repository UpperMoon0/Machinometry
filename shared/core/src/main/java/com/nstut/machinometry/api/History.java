package com.nstut.machinometry.api;

import java.math.BigDecimal;
import java.math.MathContext;

/** Consecutive valid samples only. A disconnect starts a new series. */
public final class History {
    private final BigDecimal[] samples;
    private java.lang.ref.WeakReference<Object> source;
    private Object key;
    private java.lang.ref.WeakReference<Object> network;

    /** Network changes are independent of changes to a monitor or its filter. */
    public void trackNetwork(Object identity) {
        if (network == null || identity == null || network.get() != identity) {
            continuous = cursor = count = 0;
            network = new java.lang.ref.WeakReference<>(identity);
        }
    }

    /** Call before recording a sample. Keys are immutable snapshots without the measured amount. */
    public void track(Object identity, Object selection) {
        if (source == null || source.get() != identity || !java.util.Objects.equals(key, selection)) {
            continuous = cursor = count = 0;
            source = new java.lang.ref.WeakReference<>(identity);
            key = selection;
        }
    }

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

    /** Register once with each add-on catalogue. No dependencies on host mods here. */
    public enum Metric {
        REVERSALS("reversals", "rev"), TRIPS("zero exits", "on"), CHANGES("changes", "chg"),
        STABLE("unchanged", "flat"), IDLE("at zero", "idle"), ACTIVE("nonzero", "on"),
        FULL("at capacity", "full"), DUTY("nonzero samples", "duty"),
        PEAK("peak", "max"), LOW("minimum", "min"), RISE("above minimum", "rise"),
        LOSS("below peak", "loss"), RESERVE("least spare", "free"),
        DRAIN("est. to zero", "ETA"), FILL("est. to full", "ETA"), VELOCITY("net rate", "rate");

        final String title, code;
        Metric(String title, String code) { this.title = title; this.code = code; }

        public void register(String namespace, String... paths) {
            for (String path : paths) METRICS.put(namespace + ":" + path, this);
        }
    }

    private static final java.util.Map<String, Metric> METRICS = new java.util.concurrent.ConcurrentHashMap<>();
    static {
        com.nstut.machinometry.api.History.Metric.RESERVE.register("machinometry",
                "inventory_gauge");
        com.nstut.machinometry.api.History.Metric.FILL.register("machinometry",
                "tank_gauge");
        com.nstut.machinometry.api.History.Metric.DRAIN.register("machinometry",
                "energy_gauge");
    }

    static final class Result {
        final Metric metric;
        final BigDecimal value;
        final String unit;
        Result(Metric metric, BigDecimal value, String unit) {
            this.metric = metric;
            this.value = value;
            this.unit = unit;
        }
        String label() {
            return metric.title + (value == null ? " —" : " " + compact(value) + " " + unit);
        }
    }

    // Use only the contiguous segment, including for extrema. A nominal dial scale is never a limit.
    Result diagnostic(String id, String unit) {
        Metric metric = METRICS.get(id);
        if (continuous < 2 || metric == null) return null;
        int start = (cursor + samples.length - continuous) % samples.length;
        BigDecimal first = samples[start], last = first, low = first, high = first;
        int changes = 0, active = first.signum() == 0 ? 0 : 1;
        long full = 0, sameSign = 0;
        boolean wasFull = limit.signum() > 0 && first.compareTo(limit) >= 0;
        for (int i = 1; i < continuous; i++) {
            BigDecimal v = samples[(start + i) % samples.length];
            if (v.compareTo(last) != 0) changes++;
            if (v.signum() != 0) active++;
            boolean isFull = limit.signum() > 0 && v.compareTo(limit) >= 0;
            full = isFull && wasFull ? full + cadence : 0;
            wasFull = isFull;
            sameSign = (last.signum() == 0) == (v.signum() == 0) ? sameSign + cadence : 0;
            low = low.min(v);
            high = high.max(v);
            last = v;
        }
        long ticks = (continuous - 1L) * cadence;
        switch (metric) {
            case REVERSALS: return new Result(metric, BigDecimal.valueOf(trend().reversals), "");
            case TRIPS: return new Result(metric, BigDecimal.valueOf(trend().starts), "");
            case CHANGES: return new Result(metric, BigDecimal.valueOf(changes), "");
            case STABLE: return new Result(metric, BigDecimal.valueOf(trend().stable), "t");
            case IDLE: return new Result(metric, BigDecimal.valueOf(last.signum() == 0 ? sameSign : 0), "t");
            case ACTIVE: return new Result(metric, BigDecimal.valueOf(last.signum() != 0 ? sameSign : 0), "t");
            case FULL: return new Result(metric, limit.signum() == 0 ? null : BigDecimal.valueOf(full), "t");
            case DUTY: return new Result(metric, BigDecimal.valueOf(active * 100L)
                    .divide(BigDecimal.valueOf(continuous), MathContext.DECIMAL64), "%");
            case PEAK: return new Result(metric, high, unit);
            case LOW: return new Result(metric, low, unit);
            case LOSS: return new Result(metric, high.subtract(last), unit);
            case RISE: return new Result(metric, last.subtract(low), unit);
            case RESERVE: return new Result(metric, limit.signum() == 0 ? null : limit.subtract(high), unit);
            case VELOCITY: return new Result(metric, last.subtract(first).multiply(BigDecimal.valueOf(20))
                    .divide(BigDecimal.valueOf(ticks), MathContext.DECIMAL64), unit + "/s");
            case DRAIN:
            case FILL:
                boolean fill = metric == Metric.FILL;
                BigDecimal remaining = fill ? limit.subtract(last) : last;
                BigDecimal progress = fill ? last.subtract(first) : first.subtract(last);
                if (continuous < 3 || (fill && limit.signum() == 0) || progress.signum() <= 0
                        || remaining.signum() < 0) return new Result(metric, null, "s");
                return new Result(metric, remaining.multiply(BigDecimal.valueOf(ticks))
                        .divide(progress.multiply(BigDecimal.valueOf(20)), MathContext.DECIMAL64), "s");
            default: throw new AssertionError(metric);
        }
    }

    static boolean supports(String id) { return METRICS.containsKey(id); }

    /** Normalize only the uninterrupted window. One ASCII character per sample, oldest first. */
    String chart(String id, String unit) {
        if (continuous == 0) return "";
        int start = (cursor + samples.length - continuous) % samples.length;
        BigDecimal min = samples[start], max = min, total = BigDecimal.ZERO;
        for (int i = 0; i < continuous; i++) {
            BigDecimal n = samples[(start + i) % samples.length];
            min = min.min(n);
            max = max.max(n);
            total = total.add(n);
        }
        BigDecimal range = max.subtract(min);
        StringBuilder points = new StringBuilder();
        for (int i = 0; i < continuous; i++) {
            BigDecimal value = samples[(start + i) % samples.length];
            int y = range.signum() == 0 ? 25 : value.subtract(min).multiply(BigDecimal.valueOf(50))
                    .divide(range, 0, java.math.RoundingMode.HALF_UP).intValue();
            points.append((char) ('A' + y));
        }
        BigDecimal latest = samples[(cursor + samples.length - 1) % samples.length];
        Result result = diagnostic(id, unit);
        String preview = "Collecting samples";
        if (result != null) {
            if (result.value != null) preview = result.metric.title + " " + ReadingPanel.format(result.value, result.unit);
            else if (continuous >= 3 && result.metric == Metric.DRAIN) preview = "Time to empty — no net drain";
            else if (continuous >= 3 && result.metric == Metric.FILL && limit.signum() > 0) preview = "Time to full — no net gain";
            else if (continuous >= 3) preview = result.metric.title + " —";
        }
        // Preserve the sum and count so the client can present a lossless average on hover.
        return points + "|" + min + "|" + total + "|" + max + "|" + unit + "|" + latest + "|" + preview;
    }

    String statistics(String unit) {
        if (continuous == 0) return "—";
        int start = (cursor + samples.length - continuous) % samples.length;
        BigDecimal total = BigDecimal.ZERO, min = samples[start], max = min;
        for (int i = 0; i < continuous; i++) {
            BigDecimal sample = samples[(start + i) % samples.length];
            min = min.min(sample);
            max = max.max(sample);
            total = total.add(sample);
        }
        BigDecimal average = total.divide(BigDecimal.valueOf(continuous), MathContext.DECIMAL64);
        return continuous + " / " + samples.length + "   " + compact(average)
                + " [" + compact(min) + "…" + compact(max) + "] " + unit;
    }

    /** The dial still uses the raw sample. Pinning changes only the small text on its face. */
    static final class Face {
        boolean pinned;
        String text = "";
        long next;

        String configure(String name, Instrument instrument) {
            if ("diagnostic".equalsIgnoreCase(name)) {
                if (!METRICS.containsKey(instrument.id())) return "No diagnostic for this reading";
                pinned = true;
                next = Long.MIN_VALUE;
                return "Pinned " + METRICS.get(instrument.id()).title + " | alarm uses live reading";
            }
            if ("live".equalsIgnoreCase(name)) {
                pinned = false;
                return "Showing live reading";
            }
            return null;
        }

        boolean refresh(History history, Instrument instrument, long now) {
            return refresh(history, instrument.id(), instrument.unit(), now);
        }

        boolean refresh(History history, String id, String unit, long now) {
            if (pinned && now < next && history.continuous > 1) return false;
            next = now + 20;
            String label = "";
            if (pinned && history.count > 0 && METRICS.containsKey(id)) {
                Result d = history.diagnostic(id, unit);
                label = d == null ? "..." : d.metric.code + " " + (d.value == null ? "—" :
                        d.value.round(new MathContext(3)).stripTrailingZeros().toString());
            }
            if (label.equals(text)) return false;
            text = label;
            return true;
        }
    }

    String inspection(Instrument instrument) {
        return inspection(instrument.id(), instrument.unit());
    }

    String inspection(String id, String unit) {
        Result d = diagnostic(id, unit);
        if (d == null || d.metric == Metric.REVERSALS) return inspection(unit);
        return (continuous - 1L) * cadence + " ticks | " + d.label();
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
            network = null;
            source = null;
            key = null;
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
