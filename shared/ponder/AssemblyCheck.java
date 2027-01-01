package com.nstut.machinometry.ponder;

import com.nstut.machinometry.api.Instrument;
import java.math.BigDecimal;

/** Run with the registry paths discovered in the distribution JARs. */
public final class AssemblyCheck {
    private static void example(String key, String unit, long scale, String label, float fraction) {
        Instrument instrument = new Instrument(key, unit, BigDecimal.valueOf(scale));
        WorkshopReading example = WorkshopReading.probe(instrument);
        if (!example.label.equals(label) || Math.abs(example.sample.needle(instrument) - fraction) > 0.000001)
            throw new AssertionError("Wrong example for " + key + ": " + example.label);
    }

    public static void main(String[] ids) {
        example("machinometry_mekanism:chemical_tank", "mB", 64000, "32000 / 64000 mB", .5f);
        example("machinometry_mekanism:factory_lanes", "lanes", 9, "2 / 3 lanes", 2f / 3);
        example("machinometry_mekanism:machine_activity", "on", 1, "1 on", 1);
        example("machinometry_refined_storage:crafting_errors", "tasks", 1, "1 task", 1);
        example("machinometry_refined_storage:device_counter", "nodes", 64, "32 nodes", .5f);
        example("machinometry_refined_storage:fluid_insertion", "droplets/s", 16 * 81000, "648000 droplets/s", .5f);
        if (!WorkshopReading.base("fluid_flow_meter", true).label.equals("40500 droplets/s") ||
                !WorkshopReading.base("fluid_flow_meter", false).label.equals("500 mB/s"))
            throw new AssertionError("Incorrect flow units");
        if (!WorkshopReading.base("tank_gauge", true).dialLabel.equals("648000 droplets") ||
                !WorkshopReading.base("energy_gauge", false).dialLabel.equals("500000 FE") ||
                !WorkshopReading.base("inventory_gauge", false).dialLabel.equals("864 items"))
            throw new AssertionError("Incorrect gauge legend");
        for (String key : ids) {
            String[] item = key.split(":");
            if (item[0].equals("machinometry")) {
                for (boolean fabric : new boolean[] { false, true }) {
                    WorkshopReading example = WorkshopReading.base(item[1], fabric);
                    if (!example.sample.available() || example.sample.value().signum() <= 0 ||
                            item[1].endsWith("_gauge") && example.fill() != 2048)
                        throw new AssertionError("Incorrect storage example for " + key);
                }
            }
            for (boolean modern : new boolean[] { false, true }) {
                Assembly plan = Assembly.layout(item[0], item[1], block ->
                        !block.equals(modern ? "refinedstorage:crafter" : "refinedstorage:autocrafter"));
                if (plan == null || plan.size > 11 || plan.height > 11)
                    throw new AssertionError("No suitable plate for " + key);
                if (Assembly.layout(item[0], item[1], block -> false) != null)
                    throw new AssertionError("No dependency available for " + key);
                boolean support = false;
                for (Assembly.Part p : plan.parts) {
                    int x = plan.x + p.x, y = plan.y + p.y, z = plan.z + p.z;
                    if (x < 0 || x >= plan.size || y < 1 || z < 0 || z >= plan.size ||
                            p.z < 0 && !(plan.inline && p.z == -2 && p.x == 0 && p.y == 0))
                        throw new AssertionError("Unrevealed or overlapping block " + key + " " + p.block);
                    if (p.block.contains("terracotta") || p.block.contains("stained_glass"))
                        throw new AssertionError("Placeholder in " + key);
                    if (p.x == 0 && p.y == 0 && p.z == 0) support = true;
                }
                if (!support) throw new AssertionError("Unattached instrument " + key);
                if (plan.cutaway && plan.parts.size() < 40)
                    throw new AssertionError("Incomplete structure " + key);
                if (Workshop.endpoint(item[1]) != null && plan.parts.size() != 5)
                    throw new AssertionError("Incomplete transmission line " + key);
            }
        }
    }
}
