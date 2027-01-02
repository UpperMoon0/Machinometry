package com.nstut.machinometry.api;

import java.math.BigDecimal;
import java.util.Objects;

/** The nominal dial scale applies only when the source reports no capacity. */
public record Instrument(String id, String unit, BigDecimal fullScale) {
    public Instrument {
        if (!id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) throw new IllegalArgumentException(id);
        Objects.requireNonNull(unit);
        if (fullScale.signum() <= 0) throw new IllegalArgumentException("Nonpositive scale");
    }

    /** Only count nouns inflect. Symbols like s and SU are invariant. */
    public String unitFor(BigDecimal value) {
        return DialDetail.unitFor(unit, value);
    }
}
