package com.nstut.machinometry.api;

import com.nstut.machinometry.core.GaugeReading;
import java.math.BigDecimal;

/** Only the two visible values drive block updates. Never infer the amount from the pointer. */
record GaugeDisplay(int fill, String legend) {
    static final GaugeDisplay EMPTY = new GaugeDisplay(-1, "");

    static GaugeDisplay of(GaugeReading reading, String unit) {
        if (!reading.available() || reading.capacity() <= 0) return EMPTY;
        int fill = (int) Math.round(4096 * reading.fillFraction());
        return new GaugeDisplay(fill, unit.isEmpty() ? "" : DialDetail.storageLegend(BigDecimal.valueOf(reading.amount()), unit));
    }
}
