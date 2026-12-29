package com.nstut.machinometry.api;

import net.minecraft.world.level.block.entity.BlockEntity;
import java.util.UUID;

/** Server-only loader metadata. Do not trigger machine or comparator updates. */
final class HostIdentity {
    private static final String KEY = "machinometry:host_id";

    static String read(BlockEntity host) {
        return host == null ? "" : host.getPersistentData().getStringOr(KEY, "");
    }

    static String bind(BlockEntity host) {
        String id = read(host);
        if (id.isEmpty()) {
            id = UUID.randomUUID().toString();
            host.getPersistentData().putString(KEY, id);
            host.getLevel().getChunkAt(host.getBlockPos()).markUnsaved();
        }
        return id;
    }
}
