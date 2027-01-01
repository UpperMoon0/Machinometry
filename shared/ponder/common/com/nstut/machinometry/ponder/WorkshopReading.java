package com.nstut.machinometry.ponder;

import com.nstut.machinometry.api.Instrument;
import com.nstut.machinometry.api.Reading;
import java.math.BigDecimal;
import java.math.RoundingMode;

/** Illustrative client data only. Never sample a machine or modify its inventory. */
final class WorkshopReading {
    final Reading sample;
    final String label;
    final String dialLabel;

    private WorkshopReading(Reading sample, String unit) {
        this.sample = sample;
        String amount = sample.value().toPlainString();
        dialLabel = amount + " " + unit;
        if (sample.capacity().signum() > 0) amount += " / " + sample.capacity().toPlainString();
        label = amount + " " + unit;
    }

    static WorkshopReading probe(Instrument instrument) {
        // Whole counts, including binary meters. Use the registered native unit
        // and nominal scale unless the example machine has a known capacity.
        BigDecimal amount = instrument.fullScale().divide(BigDecimal.valueOf(2), 0, RoundingMode.UP);
        Reading sample = Reading.of(amount);
        switch (instrument.id()) {
            case "machinometry_mekanism:chemical_tank":
            case "machinometry_mekanism:gas_tank":
            case "machinometry_mekanism:infusion_tank":
            case "machinometry_mekanism:pigment_tank":
            case "machinometry_mekanism:slurry_tank": sample = Reading.of(32000, 64000); break;
            case "machinometry_mekanism:factory_lanes": sample = Reading.of(2, 3); break;
            case "machinometry_mekanism:factory_cycles": sample = Reading.of(2); break;
            case "machinometry_mekanism:fusion_injection": sample = Reading.of(48); break;
            case "machinometry_refined_storage:crafter_slots": sample = Reading.of(5, 9); break;
            case "machinometry_refined_storage:disk_occupancy": sample = Reading.of(4, 8); break;
            case "machinometry_refined_storage:saturation_alarm": sample = Reading.of(2, 4); break;
        }
        return new WorkshopReading(sample, instrument.unitFor(sample.value()));
    }

    static WorkshopReading base(String id, boolean fabric) {
        int bucket = fabric ? 81000 : 1000;
        String fluid = fabric ? "droplets" : "mB";
        String energy = fabric ? "E" : "FE";
        switch (id) {
            case "inventory_gauge": return new WorkshopReading(Reading.of(864, 1728), "items");
            case "tank_gauge": return new WorkshopReading(Reading.of(8 * bucket, 16 * bucket), fluid);
            case "energy_gauge": return new WorkshopReading(Reading.of(500000, 1000000), energy);
            // A hopper can deliver on ticks 0, 8 and 16 in one 20-tick window.
            case "item_flow_meter": return new WorkshopReading(Reading.of(3), "items/s");
            case "fluid_flow_meter": return new WorkshopReading(Reading.of(bucket / 2), fluid + "/s");
            case "energy_flow_meter": return new WorkshopReading(Reading.of(500), energy + "/s");
            default: throw new IllegalArgumentException(id);
        }
    }

    int fill() {
        return sample.value().multiply(BigDecimal.valueOf(4096))
                .divide(sample.capacity(), 0, RoundingMode.HALF_UP).intValueExact();
    }
}
