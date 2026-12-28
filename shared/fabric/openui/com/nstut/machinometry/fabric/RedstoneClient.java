package com.nstut.machinometry.fabric;

import com.nstut.machinometry.core.ConfiguratorScreen;
import com.nstut.machinometry.core.RedstoneScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.api.VersionParsingException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.inventory.MenuType;

/** Upgrade the vanilla fallback only after its server-sent controls have arrived. */
public final class RedstoneClient implements ClientModInitializer {
    @Override public void onInitializeClient() {
        var mod = FabricLoader.getInstance().getModContainer("openui_mc");
        if (mod.isEmpty()) return;
        try {
            if (mod.get().getMetadata().getVersion().compareTo(Version.parse("0.0.20")) < 0) return;
        } catch (VersionParsingException invalidVersion) {
            throw new IllegalStateException(invalidVersion);
        }
        ClientTickEvents.END_CLIENT_TICK.register(OpenUi::replacePanel);
    }

    private static boolean translated(Component text, String key) {
        return text.getContents() instanceof TranslatableContents value && key.equals(value.getKey());
    }

    // Keep references to OpenUI-backed classes out of the unconditional entrypoint.
    private static final class OpenUi {
        static void replacePanel(Minecraft client) {
            if (client.player == null || !(ScreenAccess.current(client) instanceof ContainerScreen chest)
                    || chest.getClass() != ContainerScreen.class) return;

            var menu = chest.getMenu();
            if (client.player.containerMenu != menu || menu.getType() != MenuType.GENERIC_9x3) return;
            // A renamed chest must never be sufficient to intercept a player's inventory.
            if (translated(chest.getTitle(), "machinometry.selector.title")) {
                var rotate = menu.getSlot(11).getItem().getHoverName();
                if ((!translated(rotate, "machinometry.selector.slot.relative")
                        && !translated(rotate, "machinometry.selector.legacy"))
                        || !translated(menu.getSlot(15).getItem().getHoverName(), "machinometry.selector.slot.absolute")) return;
                var selector = ConfiguratorScreen.from(menu, chest.getTitle());
                if (selector != null) ScreenAccess.replace(client, selector);
                return;
            }
            if (!translated(chest.getTitle(), "machinometry.redstone")
                    || !translated(menu.getSlot(0).getItem().getHoverName(), "machinometry.redstone.0")
                    || !translated(menu.getSlot(1).getItem().getHoverName(), "machinometry.redstone.1")) return;

            // Preserve the container ID and its live slots. Calling onClose would send a close packet.
            ScreenAccess.replace(client, new RedstoneScreen(menu, chest.getTitle()));
        }
    }
}
