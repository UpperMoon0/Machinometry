package com.nstut.machinometry.api;

import java.math.BigDecimal;
import java.math.MathContext;

/** Dial lettering, scale and visibility shared by every renderer. */
final class DialDetail {
    // At 12 blocks, half a step moves the tip less than 0.09 physical pixels
    // on a 2160p display with a 70-degree vertical field of view.
    static final int STEPS = 1024;
    static int step(float fraction) {
        return Math.max(0, Math.min(STEPS, Math.round(fraction * STEPS)));
    }

    // A solid meter has two opposite side panels. A viewer can see at most
    // one, and neither when looking straight through the transport axis.
    static final double SIDE_DEPTH = .446;
    static boolean sideVisible(double x, double z, int nx, int nz) {
        return x * nx + z * nz > SIDE_DEPTH;
    }

    static final int VIEW = 32;
    static final int LEGEND = 9;
    static final int SOLID = 12;

    private static final MathContext LEGEND_PRECISION = new MathContext(3);

    private DialDetail() {}

    // The three foundation storage dials use pale enamel. The add-ons use dark glass.
    static int ink(boolean enamel) {
        return enamel ? 0xFF19151A : 0xFFFFEACA;
    }

    /** Compact lettering on the glass uses the measured amount, even on a capacity dial. */
    static String legend(Reading reading, Instrument instrument) {
        if (!reading.available()) return "";
        // Legacy Forge uses the probe renderer for the three built-in storage dials.
        if (instrument.id().startsWith("machinometry:") && instrument.id().endsWith("_gauge"))
            return storageLegend(reading.value(), instrument.unit());
        String number = reading.value().toPlainString();
        if (number.length() > 7)
            number = reading.value().round(LEGEND_PRECISION).stripTrailingZeros().toString();
        return number + " " + instrument.unitFor(reading.value());
    }

    static String unitFor(String unit, BigDecimal value) {
        if (value.abs().compareTo(BigDecimal.ONE) != 0) return unit;
        switch (unit) {
            case "cells": case "bytes": case "CPUs": case "channels": case "nodes":
            case "items": case "jobs": case "steps": case "slots": case "units":
            case "patterns": case "types": case "full cells": case "full disks":
            case "APs": case "tasks": case "fluid units":
                return unit.substring(0, unit.length() - 1);
            default: return unit;
        }
    }

    static String storageLegend(BigDecimal amount, String unit) {
        String number = amount.toPlainString();
        if (number.length() > 7) {
            BigDecimal rounded = amount.round(LEGEND_PRECISION).stripTrailingZeros();
            // Select the prefix after rounding so 999,999,999 becomes 1G.
            int group = Math.min(6, (rounded.precision() - rounded.scale() - 1) / 3);
            if (group > 0) number = rounded.scaleByPowerOfTen(-3 * group).toPlainString() + "kMGTPE".charAt(group - 1);
        }
        unit = unitFor(unit, amount);
        return number + " " + unit;
    }

    /** Callers supply the localized unavailable message for a missing reading. */
    static String fullReading(Reading reading, Instrument instrument) {
        String amount = reading.value().toPlainString();
        boolean hasCapacity = reading.capacity().signum() > 0;
        if (hasCapacity) amount += " / " + reading.capacity().toPlainString();
        return amount + " " + instrument.unitFor(hasCapacity ? reading.capacity() : reading.value());
    }

    static float legendScale(int width) {
        return Math.min(0.010f, 0.43f / Math.max(1, width));
    }

    static float nameplateScale(int width) {
        return Math.min(0.013f, 0.46f / Math.max(1, width));
    }

    // Cache only translated instrument names, never live readings or world objects.
    // Divide on the nearest word boundary. A single long word is scaled to fit.
    private static final java.util.Map<String, String[]> plates = new java.util.HashMap<>();

    // Idle lettering follows the viewer on floor and ceiling mounts. The
    // calibrated scale and live needle always stay in the block's frame.
    static float plateRotation(float yaw, int normalY) {
        return Math.round(yaw / 90f) * 90f * normalY;
    }

    static String[] nameplate(String name) {
        return plates.computeIfAbsent(name, text -> {
            int split = -1;
            for (int i = 1; i < text.length() - 1; i++) {
                if (text.charAt(i) == ' ' && (split < 0 ||
                        Math.abs(2*i - text.length()) < Math.abs(2*split - text.length()))) split = i;
            }
            return split < 0 ? new String[]{text} : new String[]{text.substring(0, split), text.substring(split + 1)};
        });
    }

    static boolean visible(double x, double y, double z, int nx, int ny, int nz) {
        // The casing hides all moving surfaces from the back, including vertical mounts.
        return x * nx + y * ny + z * nz > 0 && x * x + y * y + z * z < VIEW * VIEW;
    }
}
