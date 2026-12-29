package com.nstut.machinometry.ponder;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Optional client initializers for virtual block entities that lack server render data. */
public final class WorkshopPreview {
    private static final Map<String, Consumer<BlockEntity>> handlers = new ConcurrentHashMap<>();

    private WorkshopPreview() {}

    public static void register(String blockId, Consumer<BlockEntity> initializer) {
        handlers.put(blockId, initializer);
    }

    static Consumer<BlockEntity> initializer(String blockId) {
        return handlers.get(blockId);
    }
}
