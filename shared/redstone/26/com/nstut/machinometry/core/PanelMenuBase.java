package com.nstut.machinometry.core;

import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

abstract class PanelMenuBase extends ChestMenu {
    PanelMenuBase(int id, Inventory inventory) {
        super(MenuType.GENERIC_9x3, id, inventory, new SimpleContainer(27), 3);
    }

    abstract void press(int index);

    static void label(ItemStack item, Component text) { item.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, text); }

    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    @Override public void clicked(int slot, int button, ContainerInput type, Player player) {
        if (type == ContainerInput.PICKUP && button == 0 && slot >= 0 && slot < 27 && stillValid(player)) press(slot);
        sendAllDataToRemote();
    }
}
