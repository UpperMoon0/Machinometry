package com.nstut.machinometry.core;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;

/** Version-specific item callbacks shared by loaders. */
abstract class ConfiguratorItem extends Item {
    ConfiguratorItem(Properties properties) { super(properties); }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        // Vanilla also calls use after an unhandled block click. Keep that
        // interaction available to the other hand instead of opening a menu.
        if (player.isSpectator() || !player.mayBuild()
                || getPlayerPOVHitResult(level, player, ClipContext.Fluid.NONE).getType() != HitResult.Type.MISS)
            return InteractionResultHolder.pass(player.getItemInHand(hand));
        if (player instanceof ServerPlayer server) ConfiguratorMenu.open(server, hand);
        return InteractionResultHolder.success(player.getItemInHand(hand));
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, java.util.List<Component> lines, TooltipFlag flag) {
        GaugeConfigurator.hints(stack, lines::add);
    }

    @Override public void inventoryTick(ItemStack stack, Level level, net.minecraft.world.entity.Entity owner,
            int slot, boolean selected) {
        if (level instanceof net.minecraft.server.level.ServerLevel)
            GaugeConfigurator.refresh(stack, level.getGameTime(), owner);
    }
}
