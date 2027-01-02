package com.nstut.machinometry.core;

import com.nstut.machinometry.api.OffsetPanel;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;
import static com.nstut.machinometry.core.ConfiguratorMenu.option;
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
        String action = action(stack);
        if (!action.equals("copy"))
            return Component.translatable("machinometry.configurator.mode.label", super.getName(stack), option(action));
        String data = ConfiguratorData.read(stack);
        String key = RedstoneControl.copiedType(data);
        Component name = key.isEmpty() ? super.getName(stack) : Component.translatable(
                "machinometry.configurator.loaded", Component.translatable("block." + key));
        return Component.translatable("machinometry.configurator.mode.label", name,
                Component.translatable(RedstoneControl.relativeMode(data)
                        ? "machinometry.configurator.mode.relative" : "machinometry.configurator.mode.absolute"));
    }

    private static final String MODE = "MachinometryAction", HINT = "MachinometrySelection";

    static String action(ItemStack stack) {
        return switch (ConfiguratorData.read(stack, MODE)) {
            case "link" -> "link";
            case "unlink" -> "unlink";
            default -> "copy";
        };
    }

    static void choose(ItemStack stack, String mode) {
        if (action(stack).equals(mode)) return;
        selections.remove(stack);
        show(stack, null, 0);
        ConfiguratorData.write(stack, MODE, mode);
    }

    static void hints(ItemStack stack, java.util.function.Consumer<Component> add) {
        String action = action(stack);
        String data = ConfiguratorData.read(stack);
        add.accept(option(action + ".help"));
        if (action.equals("link")) {
            String[] info = ConfiguratorData.read(stack, HINT).split("[|]");
            if (info.length == 4) {
                add.accept(option("selection", Component.translatable(info[0]), info[1], info[2]));
                add.accept(option("remaining", info[3]));
            }
        }
        if (!action.equals("copy") && !RedstoneControl.copiedType(data).isEmpty()) {
            add.accept(option("source", Component.translatable("block." + RedstoneControl.copiedType(data))));
            add.accept(option(RedstoneControl.relativeMode(data) ? "relative" : "absolute"));
        }
        add.accept(Component.translatable("machinometry.configurator.mode.hint"));
    }

    // Only the server's short-lived reference can bind a machine. The synced preview is display-only.
    private static void show(ItemStack tool, Pending p, long now) {
        var block = p == null ? null : p.source.get();
        String hint = block == null ? "" : block.getBlockState().getBlock().getDescriptionId()
                + "|" + block.getBlockPos().toShortString() + "|" + p.face.getSerializedName()
                + "|" + ((p.expires - now + 19) / 20);
        if (!hint.equals(ConfiguratorData.read(tool, HINT))) ConfiguratorData.write(tool, HINT, hint);
    }

    static void refresh(ItemStack tool, long now, net.minecraft.world.entity.Entity owner) {
        if (now % 20 != 0 || !action(tool).equals("link")) return;
        Pending p = selections.get(tool);
        if (p != null && (p.expires <= now || p.owner.get() != owner || p.source.get() == null)) {
            selections.remove(tool);
            p = null;
        }
        show(tool, p, now);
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
            String mode = action(tool);
            var pending = selections.remove(tool);
            if (mode.equals("link")) show(tool, null, 0);
            if (pending != null && (pending.owner.get() != player || pending.expires <= level.getGameTime()))
                pending = null;
            if (!(entity instanceof RedstoneControl.Target target)) {
                if (!mode.equals("link")) {
                    ConfiguratorData.notify(player, option("choose"));
                    return InteractionResult.SUCCESS;
                }
                Direction face = context.getClickedFace();
                if (pending != null && pending.source.get() == entity && pending.face == face) {
                    ConfiguratorData.notify(player, Component.translatable("machinometry.mount.cancel"));
                } else {
                    selections.put(tool, new Pending(new WeakReference<>(player), new WeakReference<>(entity),
                            face, level.getGameTime() + 600));
                    show(tool, selections.get(tool), level.getGameTime());
                    ConfiguratorData.notify(player, Component.translatable("machinometry.mount.select",
                            entity.getBlockState().getBlock().getName(), pos.toShortString(), face.getSerializedName()));
                }
                return InteractionResult.SUCCESS;
            }
            if (!mode.equals("copy") && !(entity instanceof OffsetPanel)) {
                ConfiguratorData.notify(player, option("inline"));
                return InteractionResult.SUCCESS;
            }
            if (mode.equals("unlink")) {
                OffsetPanel panel = (OffsetPanel) entity;
                if (panel.isOffset()) {
                    panel.mount().load("");
                    panel.mountChanged();
                    entity.setChanged();
                }
                ConfiguratorData.notify(player, Component.translatable("machinometry.mount.direct"));
                return InteractionResult.SUCCESS;
            }
            if (mode.equals("link")) {
                if (pending == null) {
                    ConfiguratorData.notify(player, option("pick"));
                    return InteractionResult.SUCCESS;
                }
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
            var block = entity instanceof com.nstut.machinometry.api.ProbeBlockEntity probe
                    ? probe.activeProbe() : state.getBlock();
            String id = BuiltInRegistries.BLOCK.getKey(block).toString();
            String result;
            if (player.isShiftKeyDown()) {
                ConfiguratorData.write(tool, com.nstut.machinometry.api.ReadingPanel.copy(entity, target.control(), id, facing,
                        RedstoneControl.legacyCopy(data) || RedstoneControl.relativeMode(data)));
                result = "copied";
            } else {
                result = com.nstut.machinometry.api.ReadingPanel.paste(entity, target.control(), id, data, facing);
                if ("pasted".equals(result)) {
                    entity.setChanged();
                    if (entity instanceof com.nstut.machinometry.api.ProbeBlockEntity)
                        block = ((com.nstut.machinometry.api.ProbeBlockEntity) entity).activeProbe();
                }
            }
            ConfiguratorData.notify(player, Component.translatable("machinometry.configurator." + result, block.getName()));
        }
        return InteractionResult.SUCCESS;
    }
}
