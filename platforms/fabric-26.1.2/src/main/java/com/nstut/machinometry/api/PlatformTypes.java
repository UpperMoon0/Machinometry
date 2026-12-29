package com.nstut.machinometry.api;

import net.minecraft.world.level.block.entity.BlockEntityType;

final class PlatformTypes {
    static BlockEntityType<ProbeBlockEntity> create() {
        return net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(ProbeBlockEntity::new, ProbeTypes.BLOCKS.toArray(net.minecraft.world.level.block.Block[]::new)).build();
    }
}
