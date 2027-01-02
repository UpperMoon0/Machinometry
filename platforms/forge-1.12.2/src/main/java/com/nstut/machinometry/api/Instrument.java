package com.nstut.machinometry.api;

import java.math.BigDecimal;
import java.util.Objects;

/** The nominal dial scale applies only when the source reports no capacity. */
public final class Instrument {
    private final String id;
    public String id() { return id; }
    private final String unit;
    public String unit() { return unit; }
    private final BigDecimal fullScale;
    public BigDecimal fullScale() { return fullScale; }

    public Instrument(String id, String unit, BigDecimal fullScale) {
        if (!id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) throw new IllegalArgumentException(id);
        Objects.requireNonNull(unit);
        if (fullScale.signum() <= 0) throw new IllegalArgumentException("Nonpositive scale");
        this.id = id;
        this.unit = unit;
        this.fullScale = fullScale;
    }

    /** Only count nouns inflect. Symbols like s and SU are invariant. */
    public String unitFor(BigDecimal value) {
        return DialDetail.unitFor(unit, value);
    }
    @Override public boolean equals(Object obj) {
        if (!(obj instanceof Instrument)) return false;
        Instrument other = (Instrument) obj;
        return id.equals(other.id) && unit.equals(other.unit) && fullScale.equals(other.fullScale);
    }
    @Override public int hashCode() { return java.util.Objects.hash(id, unit, fullScale); }
}
