package com.nstut.machinometry.core;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;

/** Use the normal item interaction path so a crouched click can bypass block use. */
public final class GaugeConfigurator extends Item {
    public GaugeConfigurator(Properties properties) { super(properties); }

    @Override public Component getName(ItemStack stack) {
        String key = RedstoneControl.copiedType(ConfiguratorData.read(stack));
        if (key.isEmpty()) return super.getName(stack);
        return Component.translatable("machinometry.configurator.loaded",
                Component.translatable("block." + key));
    }

    @Override public InteractionResult useOn(UseOnContext context) {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        var player = context.getPlayer();
        var entity = level.getBlockEntity(pos);
        if (player == null || !(entity instanceof RedstoneControl.Target target)) return InteractionResult.PASS;
        if (player.isSpectator() || !player.mayBuild() || !level.mayInteract(player, pos)) return InteractionResult.FAIL;
        if (level instanceof net.minecraft.server.level.ServerLevel) {
            var stack = context.getItemInHand();
            var block = entity.getBlockState().getBlock();
            String id = BuiltInRegistries.BLOCK.getKey(block).toString();
            String result;
            if (player.isShiftKeyDown()) {
                ConfiguratorData.write(stack, target.control().copyRule(id));
                result = "copied";
            } else {
                result = target.control().pasteRule(id, ConfiguratorData.read(stack));
                if ("pasted".equals(result)) entity.setChanged();
            }
            ConfiguratorData.notify(player, Component.translatable("machinometry.configurator." + result, block.getName()));
        }
        return InteractionResult.SUCCESS;
    }
}
