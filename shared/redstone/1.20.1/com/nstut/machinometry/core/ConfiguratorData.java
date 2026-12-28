package com.nstut.machinometry.core;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

final class ConfiguratorData {
    private static final String KEY = "MachinometryRule";

    static String read(ItemStack stack) {
        return stack.hasTag() ? stack.getTag().getString(KEY) : "";
    }

    static void write(ItemStack stack, String value) {
        stack.getOrCreateTag().putString(KEY, value);
    }

    static void notify(Player player, Component message) {
        player.displayClientMessage(message, true);
    }
}
