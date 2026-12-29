package com.nstut.machinometry.api;

import net.minecraft.tileentity.TileEntity;
import java.util.UUID;

/** Server-only loader metadata. Do not trigger machine or comparator updates. */
final class HostIdentity {
    private static final String KEY = "machinometry:host_id";

    static String read(TileEntity host) {
        return host == null ? "" : host.getTileData().getString(KEY);
    }

    static String bind(TileEntity host) {
        String id = read(host);
        if (id.isEmpty()) {
            id = UUID.randomUUID().toString();
            host.getTileData().putString(KEY, id);
            host.getLevel().getChunkAt(host.getBlockPos()).setUnsaved(true);
        }
        return id;
    }
}
