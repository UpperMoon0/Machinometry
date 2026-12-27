package com.nstut.machinometry.api;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

abstract class ProbeBase extends Block {
    ProbeBase(Properties properties) {
        super(properties);
        // Fabric API copies the supported blocks at type construction. Initializers
        // running later must update that copy through its public extension.
        if (ProbeTypes.type != null) ProbeTypes.type.addSupportedBlock(this);
    }

    @Override public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof ProbeBlockEntity probe) {
            probe.inspect(player);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
