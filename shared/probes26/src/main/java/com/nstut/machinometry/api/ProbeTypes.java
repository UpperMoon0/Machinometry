package com.nstut.machinometry.api;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;

public final class ProbeTypes {
    // Fabric mod initializers may register additional probes after this type is constructed.
    static final Set<Block> BLOCKS = ConcurrentHashMap.newKeySet();
    public static BlockEntityType<ProbeBlockEntity> type;
    public static BlockEntityType<? extends StorageGauge> gauge;

    public static BlockEntityType<ProbeBlockEntity> create() {
        return type = PlatformTypes.create();
    }
    private ProbeTypes() {}
}
