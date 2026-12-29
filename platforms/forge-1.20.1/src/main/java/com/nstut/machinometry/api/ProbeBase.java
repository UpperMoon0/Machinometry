package com.nstut.machinometry.api;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

abstract class ProbeBase extends Block {
    ProbeBase(Properties properties) { super(properties); }

    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos,
            Player player, net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
        var stack = player.getItemInHand(hand);
        if (hand != net.minecraft.world.InteractionHand.MAIN_HAND
                || com.nstut.machinometry.core.RedstoneMenu.reservedItem(stack)) return InteractionResult.PASS;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof ProbeBlockEntity probe) {
            probe.configure(player, stack.getItem() == net.minecraft.world.item.Items.PAPER && stack.hasCustomHoverName() ? stack.getHoverName().getString() : "");
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
