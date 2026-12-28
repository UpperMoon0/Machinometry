package com.nstut.machinometry.core;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import com.nstut.machinometry.api.ProbeBlock;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;

/** Use the normal item interaction path so a crouched click can bypass block use. */
public final class GaugeConfigurator extends ConfiguratorItem {
    public GaugeConfigurator(Properties properties) { super(properties); }

    @Override public Component getName(ItemStack stack) {
        String data = ConfiguratorData.read(stack);
        String key = RedstoneControl.copiedType(data);
        Component name = key.isEmpty() ? super.getName(stack) : Component.translatable(
                "machinometry.configurator.loaded", Component.translatable("block." + key));
        return Component.translatable("machinometry.configurator.mode.label", name,
                Component.translatable(RedstoneControl.relativeMode(data)
                        ? "machinometry.configurator.mode.relative" : "machinometry.configurator.mode.absolute"));
    }

    static Component modeHint(ItemStack stack) {
        return Component.translatable(RedstoneControl.legacyCopy(ConfiguratorData.read(stack))
                ? "machinometry.configurator.mode.recopy" : "machinometry.configurator.mode.hint");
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
            var state = entity.getBlockState();
            if (!state.hasProperty(ProbeBlock.FACING)) return InteractionResult.FAIL;
            String facing = state.getValue(ProbeBlock.FACING).getSerializedName();
            String data = ConfiguratorData.read(stack);
            var block = state.getBlock();
            String id = BuiltInRegistries.BLOCK.getKey(block).toString();
            String result;
            if (player.isShiftKeyDown()) {
                ConfiguratorData.write(stack, target.control().copyRule(id, facing,
                        RedstoneControl.legacyCopy(data) || RedstoneControl.relativeMode(data)));
                result = "copied";
            } else {
                result = target.control().pasteRule(id, data, facing);
                if ("pasted".equals(result)) entity.setChanged();
            }
            ConfiguratorData.notify(player, Component.translatable("machinometry.configurator." + result, block.getName()));
        }
        return InteractionResult.SUCCESS;
    }
}
