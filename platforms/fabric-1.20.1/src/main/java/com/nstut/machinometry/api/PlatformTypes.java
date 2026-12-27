package com.nstut.machinometry.api;

import net.minecraft.world.level.block.entity.BlockEntityType;

final class PlatformTypes {
    static BlockEntityType<ProbeBlockEntity> create() {
        return new BlockEntityType<>(ProbeBlockEntity::new, ProbeTypes.BLOCKS, null);
    }
}
