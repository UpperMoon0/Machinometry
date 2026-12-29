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
        if (value.abs().compareTo(BigDecimal.ONE) != 0) return unit;
        return switch (unit) {
            case "cells", "bytes", "CPUs", "channels", "nodes", "items", "jobs", "steps",
                 "slots", "units", "patterns", "types", "full cells", "full disks",
                 "APs", "tasks", "fluid units" -> unit.substring(0, unit.length() - 1);
            default -> unit;
        };
    }
}
