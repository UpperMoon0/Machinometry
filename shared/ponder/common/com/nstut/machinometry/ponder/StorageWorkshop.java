package com.nstut.machinometry.ponder;

/** Compact, face-connected networks. Coordinates are relative to the observed device. */
final class StorageWorkshop {
    private static final String RS = "refinedstorage:";
    private static final String CONTROLLER = RS + "controller";
    private static final String POWER = "energy_type=on";
    private static final String ITEMS = RS + "1k_storage_block";

    private StorageWorkshop() {}

    static void build(Assembly a, String id, String target) {
        boolean modern = a.has(RS + "autocrafter");
        String on = modern ? "active=true" : "connected=true";
        String screen = "direction=north," + on;
        String grid = !modern && id.startsWith("fluid_") ? RS + "fluid_grid" : RS + "grid";

        if (id.equals("wireless_range")) {
            // The transmitter's direction points at the supporting network block.
            a.put(0, -1, 0, CONTROLLER, POWER);
            a.put(-1, -1, 0, ITEMS, on);
            a.put(1, -1, 0, grid, screen);
            a.put(0, 0, 0, target, "direction=down," + on);
        } else if (id.equals("external_item_storage")) {
            a.put(-2, 0, 0, grid, screen);
            a.put(-1, 0, 0, CONTROLLER, POWER);
            connection(a, 0, target, modern);
        } else if (target.equals(RS + "disk_drive") || id.equals("selected_item_stock")) {
            // Keep the disk slots or item selection face accessible beside the dial.
            a.put(-1, 0, 0, CONTROLLER, POWER);
            a.put(-2, 0, 0, grid, screen);
            if (id.equals("selected_item_stock")) a.put(-1, 1, 0, ITEMS, on);
            a.put(0, 0, 0, target, "direction=east");
        } else if (id.startsWith("crafting_") || id.equals("pattern_index") || id.equals("crafter_slots")) {
            int controller = id.equals("crafter_slots") ? -1 : 0;
            int crafter = controller + 1;
            a.put(controller, 0, 0, CONTROLLER, POWER);
            a.put(controller - 1, 0, 0, ITEMS, on);
            a.put(controller - 1, 1, 0, RS + "pattern_grid", screen);
            a.put(controller, 1, 0, RS + "crafting_grid", screen);
            a.put(crafter, 0, 0, RS + (modern ? "autocrafter" : "crafter"), "direction=east," + on);
            a.put(crafter, 1, 0, RS + (modern ? "autocrafting_monitor" : "crafting_monitor"), screen);
        } else {
            boolean fluid = id.startsWith("fluid_");
            a.put(-1, 0, 0, fluid ? RS + (modern ? "64b_fluid_storage_block" : "64k_fluid_storage_block")
                    : ITEMS, on);
            a.put(0, 0, 0, target, POWER);
            if (id.endsWith("_insertion") || id.endsWith("_extraction")) {
                a.put(-1, 1, 0, grid, screen);
                if (fluid) {
                    a.put(1, 0, 0, RS + (modern ? "interface" : "fluid_interface"), screen);
                } else {
                    connection(a, 1, RS + (id.endsWith("_insertion") ? "importer" : "exporter"), modern);
                }
            } else {
                a.put(1, 0, 0, grid, screen);
            }
        }
    }

    private static void connection(Assembly a, int x, String connection, boolean modern) {
        // RS 1 bakes cable arms from state. Newer versions read adjacent devices.
        a.put(x + 1, 0, 0, "minecraft:barrel", "facing=up");
        a.put(x, 0, 0, connection, modern ? "direction=east" : "direction=east,west=true");
    }
}
