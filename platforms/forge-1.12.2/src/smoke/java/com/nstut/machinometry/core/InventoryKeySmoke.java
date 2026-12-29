package com.nstut.machinometry.core;

import net.minecraft.client.Minecraft;

/** Access the protected 1.12 key handler without changing the production screen API. */
public final class InventoryKeySmoke {
    public static void close(Minecraft client) {
        try {
            ((RedstoneScreen) client.currentScreen).keyTyped('e', client.gameSettings.keyBindInventory.getKeyCode());
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
        if (client.currentScreen != null) throw new AssertionError("Inventory key left settings open");
    }
}
