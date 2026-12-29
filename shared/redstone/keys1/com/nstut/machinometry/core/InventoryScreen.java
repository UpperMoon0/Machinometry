package com.nstut.machinometry.core;

import com.nstut.openui.minecraft.UiScreen;
import net.minecraft.network.chat.Component;

abstract class InventoryScreen extends UiScreen {
    InventoryScreen(Component title) { super(title); }

    @Override public boolean keyPressed(int key, int scanCode, int modifiers) {
        return minecraft != null && minecraft.options.keyInventory.matches(key, scanCode) && inventoryShortcut()
                || super.keyPressed(key, scanCode, modifiers);
    }

    final void markBlock(net.minecraft.core.BlockPos pos, String label) {
        minecraft.debugRenderer.gameTestDebugRenderer.addMarker(pos, 0x9D21E8CB, label, 10000);
    }

    abstract boolean inventoryShortcut();
}
