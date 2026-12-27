package com.nstut.machinometry.api;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Signed native value. Capacity zero means unspecified, never clamp the actual value. */
public record Reading(BigDecimal value, BigDecimal capacity, boolean available) {
    private static final Reading MISSING = new Reading(BigDecimal.ZERO, BigDecimal.ZERO, false);

    public Reading {
        if (capacity.signum() < 0) throw new IllegalArgumentException("Negative capacity");
        value = value.stripTrailingZeros();
        capacity = capacity.stripTrailingZeros();
    }

    public static Reading unavailable() { return MISSING; }
    public static Reading of(Number value) { return of(value, BigDecimal.ZERO); }
    public static Reading of(Number value, Number capacity) {
        return new Reading(new BigDecimal(value.toString()), new BigDecimal(capacity.toString()), true);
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
        return available && percent > 0 && value.abs().movePointRight(2)
                .compareTo(scale(instrument).multiply(BigDecimal.valueOf(percent))) >= 0;
    }

    public float needle(Instrument instrument) {
        return available ? value.abs().min(scale(instrument))
                .divide(scale(instrument), 6, RoundingMode.HALF_UP).floatValue() : -1;
    }
}
