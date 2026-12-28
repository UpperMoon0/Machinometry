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
        return out;
    }

    // Lua numbers cannot represent every counter or decimal. Always include
    // lossless text and omit the numeric convenience field on double overflow.
    private static void decimal(Map<String, Object> out, String name, BigDecimal value) {
        out.put(name + "Exact", value.toPlainString());
        double number = value.doubleValue();
        if (Double.isFinite(number)) out.put(name, number);
    }

    static Map<String, Object> probe(Instrument instrument, Reading reading, History history, int threshold) {
        Map<String, Object> out = header(instrument.id(), "gauge", instrument.unit(), reading.available());
        out.put("samples", history.size());
        out.put("threshold", threshold);
        if (reading.available()) {
            decimal(out, "value", reading.value());
            decimal(out, "scale", reading.scale(instrument));
            if (reading.capacity().signum() > 0) decimal(out, "capacity", reading.capacity());
            if (history.size() > 0) out.put("mean", history.mean().doubleValue());
            out.put("signal", reading.signal(instrument));
            out.put("alarm", reading.alarm(instrument, threshold));
        }
        return out;
    }

    public static Map<String, Object> storage(InstrumentKind kind, String unit, boolean available,
            long amount, long capacity, int signal) {
        Map<String, Object> out = header("machinometry:" + kind.id(), "gauge", unit, available);
        if (available) {
            decimal(out, "value", BigDecimal.valueOf(amount));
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
        out.put("mount", "inline");
        out.put("scope", "boundary");
        out.put("windowTicks", ticks);
        out.put("status", tracker.ready(ticks) ? "available" : "warming_up");
        out.put("displayUnit", unit + (ticks == 1 ? "/t" : "/s"));
        if (tracker.ready(ticks)) decimal(out, "displayValue", tracker.reading(ticks));
        decimal(out, "value", BigDecimal.valueOf(tracker.lastTick()));
        decimal(out, "total", BigDecimal.valueOf(tracker.total()));
        decimal(out, "peak", BigDecimal.valueOf(tracker.peakTick()));
        out.put("rate1s", tracker.oneSecondRate());
        out.put("rate10s", tracker.tenSecondRate());
        return out;
    }
}
