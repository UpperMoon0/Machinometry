package com.nstut.machinometry.core;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

final class ConfiguratorData {
    private static final String KEY = "MachinometryRule";

    static String read(ItemStack stack) { return read(stack, KEY); }

    static String read(ItemStack stack, String key) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getString(key);
    }

    static void write(ItemStack stack, String value) { write(stack, KEY, value); }

    static void write(ItemStack stack, String key, String value) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putString(key, value));
    }

    static void notify(Player player, Component message) {
        player.displayClientMessage(message, true);
    }
}
