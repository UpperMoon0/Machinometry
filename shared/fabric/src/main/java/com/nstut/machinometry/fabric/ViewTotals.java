package com.nstut.machinometry.fabric;

import com.nstut.machinometry.core.GaugeReading;

/** Summing saturated longs independently can turn partial storage into a full signal. */
final class ViewTotals {
    private long amount, capacity;
    private boolean valid = true;

    boolean add(long stored, long limit) {
        if (!valid || stored < 0 || limit < 0 || stored > Long.MAX_VALUE - amount
                || limit > Long.MAX_VALUE - capacity) {
            valid = false;
            return false;
        }
        amount += stored;
        capacity += limit;
        return true;
    }

    GaugeReading reading() {
        return valid ? new GaugeReading(amount, capacity, true) : GaugeReading.unavailable();
    }
}
