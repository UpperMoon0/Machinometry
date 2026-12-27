package com.nstut.machinometry.api;

import net.minecraft.world.level.block.entity.BlockEntityType;

final class PlatformTypes {
    static BlockEntityType<ProbeBlockEntity> create() {
        return BlockEntityType.Builder.of(ProbeBlockEntity::new, ProbeTypes.BLOCKS.toArray(net.minecraft.world.level.block.Block[]::new)).build(null);
    }
}
