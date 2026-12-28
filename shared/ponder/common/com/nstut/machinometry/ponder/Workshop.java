package com.nstut.machinometry.ponder;

import java.util.function.Predicate;

/** Registry names only. No integration or target mod classes are linked here. */
final class Workshop {
    private Workshop() {}

    static boolean accepts(String namespace) {
        return namespace.equals("machinometry") || namespace.equals("machinometry_mekanism")
                || namespace.equals("machinometry_refined_storage");
    }

    // Resolve against the running block registry. Missing optional modules
    // (notably Mekanism Generators) must never resolve to the default air block.
    static String target(String namespace, String id, Predicate<String> registered) {
        if (namespace.equals("machinometry")) {
            switch (id) {
                case "item_flow_meter": case "inventory_gauge":
                    return first(registered, "minecraft:barrel");
                case "fluid_flow_meter": case "tank_gauge":
                    return first(registered, "mekanism:basic_fluid_tank", "create:fluid_tank", "ae2:sky_stone_tank");
                case "energy_flow_meter": case "energy_gauge":
                    return first(registered, "mekanism:basic_energy_cube", "ae2:controller", "refinedstorage:controller");
                default: return null;
            }
        }
        if (namespace.equals("machinometry_refined_storage") && id.equals("crafter_slots"))
            return first(registered, "refinedstorage:autocrafter", "refinedstorage:crafter");
        String block = integrationTarget(namespace, id);
        return block != null && registered.test(block) ? block : null;
    }

    private static String first(Predicate<String> registered, String... candidates) {
        for (String candidate : candidates) if (registered.test(candidate)) return candidate;
        return null;
    }

    static String endpoint(String id) {
        switch (id) {
            case "chemical_flow": return "mekanism:basic_chemical_tank";
            case "cable_flow": case "cable_buffer": return "mekanism:basic_energy_cube";
            default: return null;
        }
    }

    private static String integrationTarget(String namespace, String id) {
        if (namespace.equals("machinometry_refined_storage")) {
            if (id.contains("disk") || id.equals("saturation_alarm")) return "refinedstorage:disk_drive";
            switch (id) {
                case "selected_item_stock": return "refinedstorage:storage_monitor";
                case "wireless_range": return "refinedstorage:wireless_transmitter";
                case "external_item_storage": return "refinedstorage:external_storage";
                default: return "refinedstorage:controller";
            }
        }
        if (namespace.equals("machinometry_mekanism")) {
            if (id.startsWith("cable_")) return "mekanism:basic_universal_cable";
            if (id.startsWith("matrix_")) return "mekanism:induction_casing";
            if (id.startsWith("fission_") || id.startsWith("coolant_") || id.equals("nuclear_waste"))
                return "mekanismgenerators:fission_reactor_casing";
            if (id.startsWith("fusion_")) return "mekanismgenerators:fusion_reactor_frame";
            if (id.startsWith("turbine_")) return "mekanismgenerators:turbine_casing";
            if (id.startsWith("boiler_")) return "mekanism:boiler_casing";
            if (id.startsWith("qio_")) return "mekanism:qio_drive_array";
            if (id.startsWith("factory_")) return "mekanism:basic_smelting_factory";
            switch (id) {
                case "generator_output": return "mekanismgenerators:heat_generator";
                case "evaporation_rate": return "mekanism:thermal_evaporation_controller";
                case "miner_remaining": return "mekanism:digital_miner";
                case "machine_activity": return "mekanism:energized_smelter";
                case "chemical_flow": return "mekanism:basic_pressurized_tube";
                case "chemical_consumption": case "chemical_production":
                case "antimatter_rate": case "antimatter_stock": case "sps_processing":
                    return "mekanism:sps_casing";
                case "infusion_tank": return "mekanism:metallurgic_infuser";
                case "pigment_tank": return "mekanism:pigment_extractor";
                case "slurry_tank": return "mekanism:chemical_washer";
                default: return "mekanism:basic_chemical_tank";
            }
        }
        return null;
    }
}
