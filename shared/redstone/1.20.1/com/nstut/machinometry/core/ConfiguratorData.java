package com.nstut.machinometry.core;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

final class ConfiguratorData {
    private static final String KEY = "MachinometryRule";

    static String read(ItemStack stack) { return read(stack, KEY); }

    static String read(ItemStack stack, String key) {
        return stack.hasTag() ? stack.getTag().getString(key) : "";
    }

    static void write(ItemStack stack, String value) { write(stack, KEY, value); }

    static void write(ItemStack stack, String key, String value) {
        stack.getOrCreateTag().putString(key, value);
    }

    static void notify(Player player, Component message) {
        player.displayClientMessage(message, true);
    }
}
