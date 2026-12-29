package com.nstut.machinometry.api;

import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.world.level.block.entity.BlockEntity;
import java.util.UUID;

/** Registered at startup so the marker is available before chunks deserialize. */
public final class HostIdentity {
    private static AttachmentType<String> key;

    public static void register(AttachmentType<String> type) { key = type; }

    static String read(BlockEntity host) {
        return host == null ? null : ((AttachmentTarget) host).getAttached(key);
    }

    static String bind(BlockEntity host) {
        String id = read(host);
        if (id == null || id.isEmpty()) {
            id = UUID.randomUUID().toString();
            ((AttachmentTarget) host).setAttached(key, id);
        }
        return id;
    }
}
