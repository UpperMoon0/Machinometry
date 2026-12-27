package com.nstut.machinometry.core;

import java.math.BigInteger;

public record GaugeReading(long amount, long capacity, boolean available) {
    public static GaugeReading unavailable() { return new GaugeReading(0, 0, false); }

    public GaugeReading {
        amount = Math.max(0, amount);
        capacity = Math.max(0, capacity);
        if (capacity > 0) amount = Math.min(amount, capacity);
    }

    public double fillFraction() {
        return available && capacity > 0 ? (double) amount / capacity : 0.0;
    }

    public int comparatorSignal() {
        if (!available || capacity <= 0) return 0;
        if (amount <= Long.MAX_VALUE / 15) return (int) (amount * 15 / capacity);
        return BigInteger.valueOf(amount).multiply(BigInteger.valueOf(15))
                .divide(BigInteger.valueOf(capacity)).intValueExact();
    }
}
