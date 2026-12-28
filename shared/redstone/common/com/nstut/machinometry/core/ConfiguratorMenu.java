package com.nstut.machinometry.core;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Vanilla clients click the two icons. OpenUI clients submit the same choice on Apply. */
public final class ConfiguratorMenu extends PanelMenuBase {
    static final int RELATIVE = 11, ABSOLUTE = 15;
    private final Player owner;
    private final InteractionHand hand;
    private final ItemStack tool;
    private String payload;

    static void open(ServerPlayer player, InteractionHand hand) {
        ItemStack tool = player.getItemInHand(hand);
        if (player.isSpectator() || !player.mayBuild() || !(tool.getItem() instanceof GaugeConfigurator)) return;
        String payload = ConfiguratorData.read(tool);
        String key = RedstoneControl.copiedType(payload);
        Component source = key.isEmpty() ? option("empty") : option("source", Component.translatable("block." + key));
        String mode = RedstoneControl.legacyCopy(payload) ? "legacy" :
                RedstoneControl.relativeMode(payload) ? "relative" : "absolute";
        player.openMenu(new SimpleMenuProvider((id, inventory, user) ->
                new ConfiguratorMenu(id, inventory, user, hand, tool, payload), option("title", mode, source)));
    }

    static Component option(String name, Object... args) {
        return Component.translatable("machinometry.selector." + name, args);
    }

    private ConfiguratorMenu(int id, Inventory inventory, Player owner, InteractionHand hand,
                             ItemStack tool, String payload) {
        super(id, inventory);
        this.owner = owner;
        this.hand = hand;
        this.tool = tool;
        this.payload = payload;
        paint();
    }

    @Override public boolean stillValid(Player player) {
        return player == owner && !player.isSpectator() && player.mayBuild()
                && player.getItemInHand(hand) == tool && !tool.isEmpty()
                && tool.getItem() instanceof GaugeConfigurator && payload.equals(ConfiguratorData.read(tool));
    }

    @Override void press(int index) { clickMenuButton(owner, index); }

    @Override public boolean clickMenuButton(Player player, int id) {
        if ((id != RELATIVE && id != ABSOLUTE) || player.containerMenu != this || !stillValid(player)
                || RedstoneControl.legacyCopy(payload)) return false;
        String updated = RedstoneControl.withRelativeMode(payload, id == RELATIVE);
        if (!payload.equals(updated)) {
            ConfiguratorData.write(tool, updated);
            payload = updated;
            player.getInventory().setChanged();
            paint();
            broadcastChanges();
        }
        return true;
    }

    private void paint() {
        boolean locked = RedstoneControl.legacyCopy(payload);
        boolean relative = RedstoneControl.relativeMode(payload);
        var rotate = new ItemStack(locked ? Items.BARRIER : Items.REPEATER);
        var compass = new ItemStack(Items.COMPASS);
        label(rotate, locked ? option("legacy") : option("slot.relative", relative ? option("selected") : Component.empty()));
        label(compass, option("slot.absolute", relative ? Component.empty() : option("selected")));
        getContainer().setItem(RELATIVE, rotate);
        getContainer().setItem(ABSOLUTE, compass);
    }
}
