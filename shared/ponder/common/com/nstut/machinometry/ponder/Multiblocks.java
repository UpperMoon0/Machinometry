package com.nstut.machinometry.ponder;

/**
 * Compact forms of Mekanism's Builders and GeneratorsBuilders, using the
 * structure validators' frame and interior rules. The observer touches a
 * machine tile at (0, 0, 0), never a structural glass pane.
 */
final class Multiblocks {
    private static final String M = "mekanism:";
    private static final String G = "mekanismgenerators:";
    private static final String GLASS = M + "structural_glass";
    private static final String REACTOR_GLASS = G + "reactor_glass";

    private Multiblocks() {}

    static boolean build(Assembly a, String id) {
        if (id.startsWith("matrix_")) {
            box(a, M + "induction_casing", GLASS, M + "induction_port", 2);
            for (int y = -1; y <= 1; y++) {
                layer(a, y, M + (y == 1 ? "basic_induction_provider" : "basic_induction_cell"));
            }
        } else if (id.startsWith("boiler_")) {
            box(a, M + "boiler_casing", GLASS, M + "boiler_valve", 3);
            // Contiguous heating bank, water space, full separator, steam space.
            layer(a, -1, M + "superheating_element");
            layer(a, 1, M + "pressure_disperser");
        } else if (id.startsWith("fission_") || id.startsWith("coolant_") || id.equals("nuclear_waste")) {
            box(a, G + "fission_reactor_casing", REACTOR_GLASS, G + "fission_reactor_port", 2);
            for (int x = -1; x <= 1; x++) {
                for (int z = 1; z <= 3; z++) {
                    if ((x + z) % 2 == 0) continue;
                    a.put(x, -1, z, G + "fission_fuel_assembly");
                    a.put(x, 0, z, G + "fission_fuel_assembly");
                    a.put(x, 1, z, G + "control_rod_assembly");
                }
            }
        } else if (id.startsWith("turbine_")) {
            box(a, G + "turbine_casing", GLASS, G + "turbine_valve", 2);
            a.put(0, -1, 2, G + "turbine_rotor");
            for (int x = -1; x <= 1; x++) {
                for (int z = 1; z <= 3; z++) {
                    boolean axis = x == 0 && z == 2;
                    a.put(x, 0, z, axis ? G + "rotational_complex" : M + "pressure_disperser");
                    a.put(x, 1, z, G + (axis ? "electromagnetic_coil" : "saturating_condenser"));
                }
            }
        } else if (id.equals("evaporation_rate")) {
            evaporation(a);
        } else if (id.startsWith("fusion_")) {
            rounded(a, 2);
        } else if (id.equals("sps_processing") || id.startsWith("antimatter_")
                || id.equals("chemical_consumption") || id.equals("chemical_production")) {
            rounded(a, 3);
            // Coil immediately behind the rear power port, facing into the chamber.
            a.put(0, 0, 5, M + "supercharged_coil", "facing=north");
        } else {
            return false;
        }
        return true;
    }

    private static void layer(Assembly a, int y, String block) {
        for (int x = -1; x <= 1; x++) {
            for (int z = 1; z <= 3; z++) a.put(x, y, z, block);
        }
    }

    // 5 x height x 5. Keep every edge solid. Side ports are off the frame.
    private static void box(Assembly a, String casing, String window, String valve, int top) {
        boolean turbine = casing.equals(G + "turbine_casing");
        for (int y = -2; y <= top; y++) {
            for (int x = -2; x <= 2; x++) {
                for (int z = 0; z <= 4; z++) {
                    int faces = (Math.abs(x) == 2 ? 1 : 0) + (y == -2 || y == top ? 1 : 0)
                            + (z == 0 || z == 4 ? 1 : 0);
                    if (faces == 0) continue;
                    String block = window;
                    String properties = "";
                    if (faces > 1 || y == -2 || (x == 0 && y == 0 && z == 0)) {
                        block = casing;
                    } else if (turbine && y >= 0) {
                        block = G + "turbine_vent";
                    } else if (Math.abs(x) == 2 && z == 2 && (y == -1 || y == top - 1)) {
                        block = valve;
                        if (x > 0) {
                            if (valve.equals(M + "induction_port")) properties = "active=true";
                            if (valve.equals(M + "boiler_valve"))
                                properties = y < 0 ? "mode=output_coolant" : "mode=output_steam";
                            if (valve.equals(G + "fission_reactor_port"))
                                properties = y < 0 ? "mode=output_waste" : "mode=output_coolant";
                        }
                    }
                    a.put(x, y, z, block, properties);
                }
            }
        }
    }

    private static void evaporation(Assembly a) {
        // Full floor, open 2 x 2 core and exactly one controller.
        for (int y = -1; y <= 2; y++) {
            for (int x = -1; x <= 2; x++) {
                for (int z = 0; z <= 3; z++) {
                    boolean side = x == -1 || x == 2;
                    if (y > -1 && !side && z != 0 && z != 3) continue;
                    String part = "block";
                    if (x == 0 && y == 0 && z == 0) part = "controller";
                    if (side && y == 0 && z == 1) part = "valve";
                    a.put(x, y, z, M + "thermal_evaporation_" + part);
                }
            }
        }
    }

    // FusionReactorValidator and SPSValidator specify symmetric face masks.
    // On each face the Manhattan distance from its centre defines the
    // chamfer. Shared edges and the chamfer boundary require frame blocks.
    private static void rounded(Assembly a, int radius) {
        boolean fusion = radius == 2;
        String casing = fusion ? G + "fusion_reactor_frame" : M + "sps_casing";
        String port = fusion ? G + "fusion_reactor_port" : M + "sps_port";
        int limit = fusion ? 2 : 4;
        for (int y = -radius; y <= radius; y++) {
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    int faces = (Math.abs(x) == radius ? 1 : 0) + (Math.abs(y) == radius ? 1 : 0)
                            + (Math.abs(z) == radius ? 1 : 0);
                    int distance = Math.abs(x) + Math.abs(y) + Math.abs(z) - radius;
                    if (faces == 0 || distance > limit) continue;
                    String block = fusion ? REACTOR_GLASS : GLASS;
                    if (faces > 1 || distance == limit || (distance == 0 && z == -radius)) {
                        block = casing;
                    } else if (distance == 0 && Math.abs(x) == radius) {
                        block = port;
                    } else if (distance == 0 && z == radius) {
                        block = fusion ? G + "laser_focus_matrix" : port;
                    } else if (fusion && distance == 0 && y == radius) {
                        block = G + "fusion_reactor_controller";
                    }
                    a.put(x, y, z + radius, block, block.equals(port) && x > 0 ? "active=true" : "");
                }
            }
        }
    }
}
