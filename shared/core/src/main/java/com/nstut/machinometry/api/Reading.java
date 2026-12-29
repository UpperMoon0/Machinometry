package com.nstut.machinometry.api;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Signed native value. Capacity zero means unspecified, never clamp the actual value. */
public record Reading(BigDecimal value, BigDecimal capacity, boolean available, boolean warming) {
    public Reading(BigDecimal value, BigDecimal capacity, boolean available) {
        this(value, capacity, available, false);
    }

    private static final Reading WARMING = new Reading(BigDecimal.ZERO, BigDecimal.ZERO, false, true);
    public static Reading warmingUp() { return WARMING; }
    private static final Reading MISSING = new Reading(BigDecimal.ZERO, BigDecimal.ZERO, false);

    public Reading {
        if (available && warming) throw new IllegalArgumentException("Incomplete observation window");
        if (capacity.signum() < 0) throw new IllegalArgumentException("Negative capacity");
        value = value.stripTrailingZeros();
        capacity = capacity.stripTrailingZeros();
    }

    // A factory wall often has many idle machines reporting the same binary
    // state. Share only the four immutable constants, never arbitrary samples.
    private static final Reading ZERO = new Reading(BigDecimal.ZERO, BigDecimal.ZERO, true);
    private static final Reading ONE = new Reading(BigDecimal.ONE, BigDecimal.ZERO, true);
    private static final Reading OFF = new Reading(BigDecimal.ZERO, BigDecimal.ONE, true);
    private static final Reading ON = new Reading(BigDecimal.ONE, BigDecimal.ONE, true);

    private static BigDecimal decimal(Number n) {
        if (n instanceof BigDecimal) return (BigDecimal) n;
        if (n instanceof Integer || n instanceof Long || n instanceof Short || n instanceof Byte)
            return BigDecimal.valueOf(n.longValue());
        if (n instanceof java.math.BigInteger) return new BigDecimal((java.math.BigInteger) n);
        // Keep the upstream decimal representation for floats and custom units.
        return new BigDecimal(n.toString());
    }

    public static Reading unavailable() { return MISSING; }
    public static Reading of(Number value) { return of(value, BigDecimal.ZERO); }
    public static Reading of(Number value, Number capacity) {
        BigDecimal v = decimal(value), c = decimal(capacity);
        if (c.signum() == 0) {
            if (v.signum() == 0) return ZERO;
            if (v.compareTo(BigDecimal.ONE) == 0) return ONE;
        } else if (c.compareTo(BigDecimal.ONE) == 0) {
            if (v.signum() == 0) return OFF;
            if (v.compareTo(BigDecimal.ONE) == 0) return ON;
        }
        return new Reading(v, c, true);
    }

    public BigDecimal scale(Instrument instrument) {
        return capacity.signum() > 0 ? capacity : instrument.fullScale();
    }

    public int signal(Instrument instrument) {
        if (!available) return 0;
        return value.abs().min(scale(instrument)).multiply(BigDecimal.valueOf(15))
                .divide(scale(instrument), 0, RoundingMode.DOWN).intValueExact();
    }

    public boolean alarm(Instrument instrument, int percent) {
        if (!available || percent <= 0 || value.signum() == 0) return false;
        if (percent == 100) return value.abs().compareTo(scale(instrument)) >= 0;
        return value.abs().movePointRight(2).compareTo(
                scale(instrument).multiply(BigDecimal.valueOf(percent))) >= 0;
    }

    public float needle(Instrument instrument) {
        return available ? value.abs().min(scale(instrument))
                .divide(scale(instrument), 6, RoundingMode.HALF_UP).floatValue() : -1;
    }
}
