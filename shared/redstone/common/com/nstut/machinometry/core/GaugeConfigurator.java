package com.nstut.machinometry.core;

import com.nstut.machinometry.api.OffsetPanel;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;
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

    private record Pending(WeakReference<Player> owner, WeakReference<BlockEntity> source, Direction face, long expires) {}
    private static final WeakHashMap<ItemStack, Pending> selections = new WeakHashMap<>();

    @Override public InteractionResult useOn(UseOnContext context) {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        var player = context.getPlayer();
        var entity = level.getBlockEntity(pos);
        if (player == null || entity == null) return InteractionResult.PASS;
        if (!(entity instanceof RedstoneControl.Target) && !player.isShiftKeyDown()) return InteractionResult.PASS;
        if (player.isSpectator() || !player.mayBuild() || !level.mayInteract(player, pos)) return InteractionResult.FAIL;
        if (level instanceof net.minecraft.server.level.ServerLevel) {
            var tool = context.getItemInHand();
            var pending = selections.remove(tool);
            if (pending != null && (pending.owner.get() != player || pending.expires < level.getGameTime()))
                pending = null;
            if (!(entity instanceof RedstoneControl.Target target)) {
                Direction face = context.getClickedFace();
                if (pending != null && pending.source.get() == entity && pending.face == face) {
                    ConfiguratorData.notify(player, Component.translatable("machinometry.mount.cancel"));
                } else {
                    selections.put(tool, new Pending(new WeakReference<>(player), new WeakReference<>(entity),
                            face, level.getGameTime() + 600));
                    ConfiguratorData.notify(player, Component.translatable("machinometry.mount.select",
                            entity.getBlockState().getBlock().getName(), pos.toShortString(), face.getSerializedName()));
                }
                return InteractionResult.SUCCESS;
            }
            if (player.isShiftKeyDown() && entity instanceof OffsetPanel panel
                    && player.getOffhandItem().getItem() == net.minecraft.world.item.Items.PAPER) {
                panel.mount().load("");
                panel.mountChanged();
                entity.setChanged();
                ConfiguratorData.notify(player, Component.translatable("machinometry.mount.direct"));
                return InteractionResult.SUCCESS;
            }
            if (pending != null && !player.isShiftKeyDown()) {
                var machine = pending.source.get();
                boolean bound = entity instanceof OffsetPanel panel && machine != null && machine.getLevel() == level
                        && level.hasChunkAt(machine.getBlockPos())
                        && level.mayInteract(player, machine.getBlockPos()) && level.getBlockEntity(machine.getBlockPos()) == machine
                        && panel.bind(machine.getBlockPos(), pending.face);
                ConfiguratorData.notify(player, Component.translatable(bound ? "machinometry.mount.bound" : "machinometry.mount.failed"));
                return InteractionResult.SUCCESS;
            }
            var state = entity.getBlockState();
            if (!state.hasProperty(ProbeBlock.FACING)) return InteractionResult.FAIL;
            String facing = state.getValue(ProbeBlock.FACING).getSerializedName();
            String data = ConfiguratorData.read(tool);
            var block = state.getBlock();
            String id = BuiltInRegistries.BLOCK.getKey(block).toString();
            String result;
            if (player.isShiftKeyDown()) {
                ConfiguratorData.write(tool, target.control().copyRule(id, facing,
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
