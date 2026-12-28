package com.nstut.machinometry.core;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

final class ConfiguratorData {
    private static final String KEY = "MachinometryRule";

    static String read(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getString(KEY);
    }

    static void write(ItemStack stack, String value) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putString(KEY, value));
    }

    static void notify(Player player, Component message) {
        player.displayClientMessage(message, true);
    }
}
