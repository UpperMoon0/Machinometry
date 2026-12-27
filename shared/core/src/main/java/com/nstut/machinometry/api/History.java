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

    public void add(Reading sample) {
        if (!sample.available()) {
            cursor = count = 0;
            return;
        }
        samples[cursor] = sample.value();
        cursor = (cursor + 1) % samples.length;
        count = Math.min(count + 1, samples.length);
    }

    public int size() { return count; }

    public BigDecimal mean() {
        if (count == 0) throw new IllegalStateException("Empty history");
        BigDecimal sum = BigDecimal.ZERO;
        for (int i = 0; i < count; i++) sum = sum.add(samples[i]);
        return sum.divide(BigDecimal.valueOf(count), MathContext.DECIMAL64);
    }
}
