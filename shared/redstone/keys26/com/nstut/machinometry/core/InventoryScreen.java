package com.nstut.machinometry.core;

import com.nstut.openui.minecraft.UiScreen;
import net.minecraft.network.chat.Component;

abstract class InventoryScreen extends UiScreen {
    InventoryScreen(Component title) { super(title); }

    @Override public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        return minecraft != null && minecraft.options.keyInventory.matches(event) && inventoryShortcut()
                || super.keyPressed(event);
    }

    final void markBlock(net.minecraft.core.BlockPos pos, String label) {
        // Invoke the native client renderer locally. No packet is sent to the server.
        var connection = minecraft.getConnection();
        if (connection != null) connection.handleGameTestHighlightPos(
                new net.minecraft.network.protocol.game.ClientboundGameTestHighlightPosPacket(pos, pos));
    }

    abstract boolean inventoryShortcut();
}
