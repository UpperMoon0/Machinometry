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

    @Override public net.minecraft.world.ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack stack,
            BlockState state, Level level, BlockPos pos, Player player,
            net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
        if (hand != net.minecraft.world.InteractionHand.MAIN_HAND || stack.getItem() != net.minecraft.world.item.Items.PAPER)
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof ProbeBlockEntity probe) {
            var name = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
            probe.configure(player, name == null ? "" : name.getString());
        }
        return net.minecraft.world.ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        if (com.nstut.machinometry.core.RedstoneMenu.reservedItem(player.getMainHandItem())) return InteractionResult.PASS;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof ProbeBlockEntity probe) {
            probe.configure(player, "");
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
