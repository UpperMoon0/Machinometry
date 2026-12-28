package com.nstut.machinometry.ponder;

/** Registry names only. No integration or target mod classes are linked here. */
final class Workshop {
    private Workshop() {}

    static boolean accepts(String namespace) {
        return namespace.equals("machinometry") || namespace.equals("machinometry_mekanism")
                || namespace.equals("machinometry_refined_storage");
    }

    // Ponder runs in a virtual world. Use a coloured socket and a target item
    // instead of constructing an unformed reactor, drive or network in it.
    static String target(String namespace, String id) {
        if (namespace.equals("machinometry_refined_storage")) {
            if (id.contains("disk") || id.equals("saturation_alarm")) return "refinedstorage:disk_drive";
            switch (id) {
                case "selected_item_stock": return "refinedstorage:storage_monitor";
                case "wireless_range": return "refinedstorage:wireless_transmitter";
                case "external_item_storage": return "refinedstorage:external_storage";
                case "crafter_slots": return "refinedstorage:autocrafter";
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
        if (id.startsWith("item_") || id.equals("inventory_gauge")) return "minecraft:barrel";
        if (id.startsWith("fluid_") || id.equals("tank_gauge")) return "minecraft:water_bucket";
        return "minecraft:redstone";
    }
}
