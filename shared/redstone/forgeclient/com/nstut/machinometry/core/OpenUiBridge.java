package com.nstut.machinometry.core;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.inventory.MenuType;

/** Resolved only on clients with OpenUI. Keep the server-issued menu and its slot synchronization. */
final class OpenUiBridge {
    private OpenUiBridge() {}

    static Screen replacement(ContainerScreen chest) {
        return replacement(chest, field -> {});
    }

    static Screen replacement(ContainerScreen chest,
                              java.util.function.Consumer<net.minecraft.client.gui.components.EditBox> configureField) {
        var player = Minecraft.getInstance().player;
        var menu = chest.getMenu();
        if (player == null || player.containerMenu != menu || menu.getType() != MenuType.GENERIC_9x3
                || !(chest.getTitle().getContents() instanceof TranslatableContents title)) return null;
        if (!"machinometry.redstone".equals(title.getKey())) return ConfiguratorScreen.from(menu, chest.getTitle());
        return new RedstoneScreen(menu, chest.getTitle(), configureField);
    }
}
