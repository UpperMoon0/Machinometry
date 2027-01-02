package com.nstut.machinometry.api;

import com.nstut.machinometry.core.InstrumentKind;
import com.nstut.machinometry.core.RateTracker;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

/** Server-thread snapshots. No target lookups, inventory methods or computer APIs. */
public final class ComputerReadings {
    private ComputerReadings() {}

    public interface Source {
        Map<String, Object> computerReading();
    }

    /** Returns a fresh Lua-compatible table, or null for a non-instrument. */
    public static Map<String, Object> read(Object blockEntity) {
        return blockEntity instanceof Source ? ((Source) blockEntity).computerReading() : null;
    }

    private static Map<String, Object> header(String id, String kind, String unit, boolean available) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", id);
        out.put("kind", kind);
        out.put("unit", unit);
        out.put("available", available);
        out.put("status", available ? "available" : "unavailable");
        out.put("displayUnit", unit);
        MeasurementProfile.forId(id).describe(out);
        return out;
    }

    // Lua numbers cannot represent every counter or decimal. Always include
    // lossless text and omit the numeric convenience field on double overflow.
    static Map<String, Object> diagnostic(Map<String, Object> out, History history) {
        History.Result d = history.diagnostic((String) out.get("id"), (String) out.get("unit"));
        if (d != null) {
            out.put("diagnostic", d.metric.name().toLowerCase(java.util.Locale.ROOT));
            out.put("diagnosticUnit", d.unit);
            if (d.value != null) decimal(out, "diagnosticValue", d.value);
        }
        return out;
    }

    private static void decimal(Map<String, Object> out, String name, BigDecimal value) {
        out.put(name + "Exact", value.toPlainString());
        double number = value.doubleValue();
        if (Double.isFinite(number)) out.put(name, number);
    }

    private static void gaugeValue(Map<String, Object> out, BigDecimal value) {
        decimal(out, "value", value);
        out.put("displayValueExact", out.get("valueExact"));
        if (out.containsKey("value")) out.put("displayValue", out.get("value"));
    }

    static Map<String, Object> probe(Instrument instrument, Reading reading, History history, int threshold) {
        return probe(instrument, reading, history, threshold, Long.MIN_VALUE, 0, true);
    }

    static Map<String, Object> probe(Instrument instrument, Reading reading, History history, int threshold,
            long sampleTick, int interval, boolean loaded) {
        Map<String, Object> out = header(instrument.id(), "gauge", instrument.unit(), reading.available());
        if (reading.warming()) out.put("status", "warming_up");
        if (interval > 0) out.put("sampleIntervalTicks", interval);
        if (sampleTick != Long.MIN_VALUE) {
            out.put("sampleTick", sampleTick);
            if (!loaded && !reading.available()) out.put("status", "unloaded");
        }
        out.put("samples", history.size());
        out.put("historyCapacity", history.capacity());
        out.put("threshold", threshold);
        if (reading.available()) {
            gaugeValue(out, reading.value());
            decimal(out, "scale", reading.scale(instrument));
            if (reading.capacity().signum() > 0) decimal(out, "capacity", reading.capacity());
            if (history.size() > 0) {
                double mean = history.mean().doubleValue();
                if (Double.isFinite(mean)) out.put("mean", mean);
                decimal(out, "minimum", history.minimum());
                decimal(out, "maximum", history.maximum());
                History.Trend t = history.trend();
                if (t != null) {
                    diagnostic(out, history);
                    out.put("observedTicks", t.ticks);
                    out.put("unchangedTicks", t.stable);
                    decimal(out, "windowDelta", t.delta);
                    out.put("signReversals", t.reversals);
                    out.put("zeroEntries", t.stops);
                    out.put("zeroExits", t.starts);
                }
            }
            out.put("signal", reading.signal(instrument));
            out.put("alarm", reading.alarm(instrument, threshold));
        }
        return out;
    }

    public static Map<String, Object> storage(InstrumentKind kind, String unit, boolean available,
            long amount, long capacity, int signal) {
        return storage(kind, unit, available, amount, capacity, signal, Long.MIN_VALUE);
    }

    public static Map<String, Object> storage(InstrumentKind kind, String unit, boolean available,
            long amount, long capacity, int signal, long sampleTick) {
        return storage(kind, unit, available, amount, capacity, signal, sampleTick, true);
    }

    public static Map<String, Object> storage(InstrumentKind kind, String unit, boolean available,
            long amount, long capacity, int signal, long sampleTick, boolean loaded) {
        Map<String, Object> out = header("machinometry:" + kind.id(), "gauge", unit, available);
        if (!available && !loaded && sampleTick != Long.MIN_VALUE) out.put("status", "unloaded");
        out.put("sampleIntervalTicks", 5);
        if (sampleTick != Long.MIN_VALUE) out.put("sampleTick", sampleTick);
        if (available) {
            gaugeValue(out, BigDecimal.valueOf(amount));
            if (capacity > 0) decimal(out, "capacity", BigDecimal.valueOf(capacity));
            out.put("signal", signal);
        }
        return out;
    }

    public static Map<String, Object> flow(InstrumentKind kind, RateTracker tracker, boolean fabric) {
        return flow(kind, tracker, fabric, 1);
    }

    public static Map<String, Object> flow(InstrumentKind kind, RateTracker tracker, boolean fabric, int ticks) {
        String unit = kind.unit() == InstrumentKind.Unit.ITEM ? "items"
                : kind.unit() == InstrumentKind.Unit.FLUID ? (fabric ? "droplets" : "mB")
                : (fabric ? "E" : "FE");
        Map<String, Object> out = header("machinometry:" + kind.id(), "flow", unit, tracker.ready(ticks));
        out.put("sampleIntervalTicks", 1);
        if (tracker.sampleTick() != Long.MIN_VALUE) out.put("sampleTick", tracker.sampleTick());
        out.put("windowTicks", ticks);
        out.put("status", tracker.ready(ticks) ? "available" : "warming_up");
        out.put("displayUnit", unit + (ticks == 1 ? "/t" : "/s"));
        int completed = Math.min(ticks, tracker.retainedTicks());
        out.put("windowSamples", completed);
        if (completed > 0 && tracker.sampleTick() != Long.MIN_VALUE)
            out.put("windowStartTick", tracker.sampleTick() - (completed - 1));
        if (tracker.ready(ticks)) decimal(out, "displayValue", tracker.reading(ticks));
        decimal(out, "value", BigDecimal.valueOf(tracker.lastTick()));
        decimal(out, "total", BigDecimal.valueOf(tracker.total()));
        decimal(out, "peak", BigDecimal.valueOf(tracker.peakTick()));
        // Preserve historical partial-window numeric fields for old scripts. Only
        // publish exact amounts once the corresponding interval is complete.
        if (tracker.ready(20)) out.put("rate1sExact", tracker.reading(20).toPlainString());
        if (tracker.ready(200)) out.put("rate10sExact", tracker.reading(200).toPlainString());
        out.put("rate1s", tracker.oneSecondRate());
        out.put("rate10s", tracker.tenSecondRate());
        return out;
    }
}
