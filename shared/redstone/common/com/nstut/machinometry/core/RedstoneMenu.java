package com.nstut.machinometry.core;

import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Vanilla menu protocol. The server owns every button and never accepts item transfers. */
public final class RedstoneMenu extends PanelMenuBase {
    private static final Item[] ICONS = {
        Items.LEVER, Items.COMPARATOR, Items.QUARTZ, Items.COMPASS, Items.REPEATER, Items.BARRIER,
        Items.PAPER, Items.TRIPWIRE_HOOK, Items.TNT,
        Items.REDSTONE, Items.REDSTONE_TORCH, Items.EMERALD, Items.CLOCK, Items.SPYGLASS, null,
        Items.REDSTONE, Items.GOLD_INGOT, Items.EMERALD,
        Items.REDSTONE, Items.SLIME_BALL, Items.EMERALD, null, null, null,
        Items.REDSTONE, Items.CLOCK, Items.EMERALD
    };
    private final BlockEntity target;
    private final RedstonePanel panel;
    private final RedstoneControl control;
    private final PanelEdit edit = new PanelEdit();

    /** Empty hand and plain paper open settings. Only a named preset needs feedback and output refresh. */
    public static String interact(Player player, BlockEntity entity, RedstoneControl control, String preset) {
        var level = entity.getLevel();
        if (level == null || player.isSpectator() || !player.mayBuild()
                || !level.mayInteract(player, entity.getBlockPos())) return null;
        if (preset != null && !preset.isEmpty()) return control.configure(preset);
        open(player, entity, control);
        return null;
    }

    public static void open(Player player, BlockEntity entity, RedstoneControl control) {
        if (player.isSpectator() || !player.getAbilities().mayBuild) return;
        var reading = com.nstut.machinometry.api.ComputerReadings.read(entity);
        String unit = reading == null ? "" : String.valueOf(reading.get("unit"));
        if (reading != null && "flow".equals(reading.get("kind"))) unit += "/t";
        player.openMenu(new SimpleMenuProvider((id, inventory, user) ->
                new RedstoneMenu(id, inventory, entity, control),
                Component.translatable("machinometry.redstone", control.save(),
                        entity.getBlockState().getBlock().getName(), unit)));
    }

    private RedstoneMenu(int id, Inventory inventory, BlockEntity target, RedstoneControl control) {
        super(id, inventory);
        this.target = target;
        this.control = control;
        panel = new RedstonePanel(control);
        paint();
    }

    @Override public boolean stillValid(Player player) {
        var level = target.getLevel();
        var pos = target.getBlockPos();
        return level != null && !target.isRemoved() && !player.isSpectator() && player.getAbilities().mayBuild
                && player.level() == level && player.distanceToSqr(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5) <= 64
                && level.hasChunkAt(pos) && level.getBlockEntity(pos) == target && level.mayInteract(player, pos);
    }

    @Override public boolean clickMenuButton(Player player, int id) {
        if (player.containerMenu != this || !stillValid(player)) return false;
        if (!edit.receive(id, control)) return false;
        target.setChanged();
        paint();
        return true;
    }

    @Override void press(int index) {
        if (panel.click(index)) target.setChanged();
        paint();
    }

    private void paint() {
        for (int i = 0; i < ICONS.length; i++) {
            if (ICONS[i] == null || (i == 12 && !control.isFlow())) continue;
            var item = new ItemStack(ICONS[i]);
            label(item, Component.translatable("machinometry.redstone." + i, panel.label(i)));
            getContainer().setItem(i, item);
        }
    }
}
