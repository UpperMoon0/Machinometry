package com.nstut.machinometry.ponder;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** A scene in mount-relative coordinates. The instrument faces north. */
final class Assembly {
    static final class Part {
        final int x, y, z;
        final String block, properties;

        Part(int x, int y, int z, String block, String properties) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.block = block;
            this.properties = properties;
        }
    }

    private final Predicate<String> registered;
    final List<Part> parts = new ArrayList<>();
    int size = 5, x = 2, y = 1, z = 3, height = 1;
    boolean inline, cutaway;

    private Assembly(Predicate<String> registered) {
        this.registered = registered;
    }

    boolean has(String name) {
        return registered.test(name);
    }

    void put(int x, int y, int z, String block) {
        put(x, y, z, block, "");
    }

    void put(int x, int y, int z, String block, String properties) {
        parts.removeIf(p -> p.x == x && p.y == y && p.z == z);
        parts.add(new Part(x, y, z, block, properties));
    }

    static Assembly layout(String namespace, String id, Predicate<String> registered) {
        String target = Workshop.target(namespace, id, registered);
        if (target == null) return null;
        Assembly a = new Assembly(registered);
        if (namespace.equals("machinometry_refined_storage")) {
            StorageWorkshop.build(a, id, target);
        } else if (namespace.equals("machinometry_mekanism")) {
            if (!Multiblocks.build(a, id)) a.machine(id, target);
        } else {
            a.inline = id.endsWith("_flow_meter");
            if (id.equals("item_flow_meter")) {
                a.put(0, 0, 0, "minecraft:hopper", "facing=north");
                a.put(0, 1, 0, "minecraft:barrel", "facing=up");
            } else {
                a.put(0, 0, 0, target, "facing=north");
            }
            if (id.equals("inventory_gauge")) {
                a.put(0, 1, 0, "minecraft:hopper", "facing=down");
                a.put(0, 2, 0, "minecraft:barrel", "facing=up");
            }
            if (a.inline) a.put(0, 0, -2, target, "facing=south");
        }
        int radius = 2, depth = 0, top = 0;
        for (Part p : a.parts) {
            if (!a.has(p.block)) return null;
            radius = Math.max(radius, Math.abs(p.x));
            depth = Math.max(depth, p.z);
            a.y = Math.max(a.y, 1 - p.y);
            top = Math.max(top, p.y);
        }
        a.height = top + a.y;
        a.cutaway = depth > 0 && a.height >= 3;
        a.size = Math.max(2 * radius + 1, depth + 3);
        if (a.size % 2 == 0) a.size++;
        a.x = a.size / 2;
        a.z = (a.size - depth + 1) / 2;
        return a;
    }

    private void machine(String id, String target) {
        String end = Workshop.endpoint(id);
        if (end != null) {
            put(-2, 0, 0, end, "facing=east");
            for (int i = -1; i <= 1; i++) put(i, 0, 0, target);
            put(2, 0, 0, end, "facing=north");
            return;
        }
        put(0, 0, 0, target, "facing=east");
        if (id.startsWith("factory_") || id.equals("machine_activity") ||
                id.equals("infusion_tank") || id.equals("pigment_tank") || id.equals("slurry_tank")) {
            put(-1, 0, 0, "mekanism:basic_energy_cube", "facing=east");
            put(0, 1, 0, "minecraft:hopper", "facing=down");
            put(0, 2, 0, "minecraft:barrel", "facing=up");
        } else if (id.equals("generator_output")) {
            put(1, 0, 0, "mekanism:basic_energy_cube", "facing=north");
        } else if (id.equals("miner_remaining")) {
            put(-2, 0, 0, "mekanism:basic_energy_cube", "facing=east");
        }
    }
}
