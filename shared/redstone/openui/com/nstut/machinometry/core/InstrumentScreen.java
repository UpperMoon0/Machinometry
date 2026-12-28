package com.nstut.machinometry.core;

import com.nstut.openui.api.UIComponent;
import com.nstut.openui.controls.IconWidget;
import com.nstut.openui.theme.Theme;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import com.nstut.openui.minecraft.UiScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ChestMenu;

abstract class InstrumentScreen extends UiScreen {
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

    final UIComponent themeButton() {
        var button = new com.nstut.openui.api.ButtonWidget(msg("theme"));
        button.content(IconWidget.custom(14, g -> {
            if (light) {
                // Crescent between two circular arcs.
                for (int y = 1; y < 13; y++) {
                    double dy = y - 6.5;
                    int radius = (int) Math.round(Math.sqrt(36 - dy * dy));
                    double cut = y - 4.5;
                    int end = Math.abs(cut) < 5 ? 10 - (int) Math.round(Math.sqrt(25 - cut * cut)) : 7 + radius;
                    g.fill(7 - radius, y, Math.min(7 + radius, end), y + 1, 0xFF294989);
                }
            } else {
                int gold = 0xFFFFCB61;
                g.fill(4, 5, 10, 9, gold);
                g.fill(5, 4, 9, 10, gold);
                for (int i = 0; i <= 12; i += 12) {
                    g.fill(i, 6, i + 2, 8, gold);
                    g.fill(6, i, 8, i + 2, gold);
                }
                for (int x = 2; x <= 10; x += 8)
                    for (int y = 2; y <= 10; y += 8) g.fill(x, y, x + 2, y + 2, gold);
            }
        }));
        button.tooltip(msg(light ? "dark" : "light"));
        button.onPress(() -> {
            light = !light;
            uiRuntime().theme(light ? Theme.light() : Theme.dark());
            button.tooltip(msg(light ? "dark" : "light"));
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
