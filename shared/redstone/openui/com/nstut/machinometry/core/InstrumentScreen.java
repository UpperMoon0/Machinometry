package com.nstut.machinometry.core;

import com.nstut.openui.api.UIComponent;
import com.nstut.openui.controls.IconWidget;
import com.nstut.openui.theme.Theme;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ChestMenu;

abstract class InstrumentScreen extends InventoryScreen {
    private static final Path LIGHT = Path.of("config", "machinometry-light.flag");
    static boolean light = Files.exists(LIGHT);

    private final ChestMenu menu;

    InstrumentScreen(ChestMenu menu, Component title) {
        super(title);
        this.menu = menu;
    }

    @Override protected void init() {
        super.init();
        uiRuntime().theme(light ? Theme.light() : Theme.dark());
    }

    static IconWidget selectionMark(java.util.function.BooleanSupplier value) {
        // The check stays visible independently of hover and keyboard focus.
        return IconWidget.custom(12, g -> {
            boolean selected = value.getAsBoolean();
            int edge = selected ? (light ? 0xFF264BA2 : 0xFF62E6C4) : (light ? 0xFF757887 : 0xFF9899AA);
            int ink = light ? 0xFFFFFFFF : 0xFF142E29;
            g.fill(1, 0, 11, 12, edge);
            g.fill(0, 1, 12, 11, edge);
            if (selected) {
                for (int i = 0; i < 3; i++) g.fill(2+i, 5+i, 4+i, 7+i, ink);
                for (int i = 0; i < 5; i++) g.fill(4+i, 7-i, 6+i, 9-i, ink);
            } else g.fill(1, 1, 11, 11, light ? 0xFFF4F5F9 : 0xFF19191F);
        });
    }

    static IconWidget symbol(String key) {
        String file = (light ? "light_" : "") + key;
        return IconWidget.texture("machinometry", "textures/gui/panel/" + file + ".png", 64, 64).size(16);
    }

    final UIComponent themeButton() {
        var button = new com.nstut.openui.api.ButtonWidget(msg("theme"));
        button.content(symbol(light ? "moon" : "sun"));
        button.tooltip(msg(light ? "dark" : "light"));
        button.onPress(() -> {
            light = !light;
            uiRuntime().theme(light ? Theme.light() : Theme.dark());
            rebuildUI();
            try {
                if (light) {
                    Files.createDirectories(LIGHT.getParent());
                    Files.writeString(LIGHT, "");
                } else Files.deleteIfExists(LIGHT);
            } catch (IOException ex) {
                System.getLogger("Machinometry").log(System.Logger.Level.WARNING, "Cannot save client theme", ex);
            }
        });
        return button.outline().width(24).height(22);
    }

    @Override final boolean inventoryShortcut() {
        // Follow OpenUI container key ownership without exposing our protocol slots.
        if (uiRuntime().hasTextInputFocus() || uiRuntime().overlays().hasBlockingOverlay()) return false;
        closeInventory();
        return true;
    }

    void closeInventory() { onClose(); }

    @Override public boolean isPauseScreen() { return false; }
    @Override protected int uiLeft() { return (width - uiWidth()) / 2; }
    @Override protected int uiTop() { return (height - uiHeight()) / 2; }

    static Component msg(String key, Object... args) {
        return Component.translatable("machinometry.panel." + key, args);
    }

    final boolean active() {
        return minecraft != null && minecraft.player != null && minecraft.gameMode != null &&
                minecraft.player.containerMenu == menu;
    }

    final void send(int id) { minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id); }

    @Override public void tick() {
        super.tick();
        if (!active()) onClose();
    }

    @Override public void onClose() {
        if (active()) minecraft.player.closeContainer();
        else super.onClose();
    }
}
