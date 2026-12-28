package com.nstut.machinometry.fabric;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

final class ScreenAccess {
    private ScreenAccess() {}

    static Screen current(Minecraft client) { return client.gui.screen(); }
    static void replace(Minecraft client, Screen screen) { client.gui.setScreen(screen); }
}
