package com.nstut.machinometry.core;

import com.nstut.openui.api.UIComponent;
import com.nstut.openui.api.Ui;
import com.nstut.openui.controls.IconWidget;
import com.nstut.openui.graphics.LegacyGuiGraphics;
import com.nstut.openui.runtime.UiRuntime;
import com.nstut.openui.theme.ColorScheme;
import com.nstut.openui.theme.Theme;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.ITextComponent;

/** Layout only. Live slot labels and every edit come from the server's panel. */
final class LegacyPanelLayout {
    static final int WIDTH = 308;
    static final int HEIGHT = 232;
    private final IntFunction<ITextComponent> label;
    private final IntConsumer press;
    private final IntFunction<ItemStack> icon;
    private final Path flag;
    private boolean light;

    LegacyPanelLayout(IntFunction<ITextComponent> label, IntConsumer press, IntFunction<ItemStack> icon, Path config) {
        this.label = label;
        this.press = press;
        this.icon = icon;
        flag = config.resolve("machinometry-light.flag");
        light = Files.isRegularFile(flag);
    }

    void mount(UiRuntime ui, int x, int y, ITextComponent title, ITextComponent done,
               ITextComponent themeLabel, Runnable close) {
        ui.theme(light ? Theme.light() : Theme.dark());
        ui.setViewport(x + 8, y + 8, WIDTH - 16, HEIGHT - 16);
        ui.setRoot(Ui.column(
                Ui.row(item(9), Ui.text(title).flex(),
                        Ui.secondaryButton(themeLabel, () -> toggle(ui))
                                .content(IconWidget.custom(12, g -> themeIcon(g, ui.theme().colors())))
                                .height(18).width(24),
                        Ui.confirmButton(done, close).height(18).width(62)).gap(4).height(18),
                pair(0, 4), pair(1, 5), pair(2, 3),
                adjust(ui, 10), adjust(ui, 19), adjust(ui, 16), adjust(ui, 25),
                pair(13, 7),
                Ui.row(Ui.text(() -> label.apply(6)).flex(),
                        Ui.destructiveButton(() -> label.apply(8), () -> press.accept(8)).height(18).width(106)).gap(3).height(18)
        ).gap(4));
    }

    private UIComponent item(int slot) {
        // Slots arrive after the client has mounted the screen.
        return IconWidget.custom(16, g -> {
            ItemStack stack = icon.apply(slot);
            if (!stack.isEmpty()) g.renderItem(stack, 0, 0);
        }).width(16);
    }

    private void toggle(UiRuntime ui) {
        light = !light;
        ui.theme(light ? Theme.light() : Theme.dark());
        try {
            if (light) {
                Files.createDirectories(flag.getParent());
                Files.createFile(flag);
            } else Files.deleteIfExists(flag);
        } catch (IOException | SecurityException ignored) {
            // A read-only instance can still switch themes for this screen.
        }
    }

    private void themeIcon(LegacyGuiGraphics g, ColorScheme colors) {
        if (light) {
            int blue = colors.primary();
            g.fill(3, 1, 5, 10, blue);
            g.fill(5, 1, 6, 3, blue);
            g.fill(2, 2, 5, 9, blue);
            g.fill(1, 4, 3, 8, blue);
            g.fill(4, 7, 10, 10, blue);
            g.fill(5, 8, 9, 11, blue);
            g.fill(9, 6, 11, 9, blue);
        } else {
            int gold = colors.warning();
            g.fill(4, 3, 8, 9, gold);
            g.fill(3, 4, 9, 8, gold);
            for (int i = 0; i <= 10; i += 10) {
                g.fill(5, i, 7, i + 2, gold);
                g.fill(i, 5, i + 2, 7, gold);
                int x = i == 0 ? 1 : 9;
                g.fill(x, 1, x + 2, 3, gold);
                g.fill(x, 9, x + 2, 11, gold);
            }
        }
    }

    private UIComponent button(int index) {
        return Ui.button(() -> label.apply(index), () -> press.accept(index)).height(18).flex();
    }

    private UIComponent pair(int first, int second) {
        return Ui.row(button(first), button(second)).gap(4).height(18);
    }

    private UIComponent indicator(UiRuntime ui, int index) {
        if (index == 25) return item(index); // Clock for pulse duration.
        return IconWidget.custom(16, g -> {
            int ink = ui.theme().colors().primary();
            switch (index) {
                case 10: // Reading crossing a dashed threshold.
                    for (int x = 1; x < 15; x += 4) g.fill(x, 7, x + 2, 9, ink);
                    g.fill(1, 12, 8, 14, ink);
                    g.fill(7, 2, 9, 14, ink);
                    g.fill(9, 2, 15, 4, ink);
                    break;
                case 19: // Two distinct switching limits.
                    g.fill(1, 2, 15, 4, ink);
                    g.fill(1, 12, 15, 14, ink);
                    g.fill(7, 5, 9, 11, ink);
                    g.fill(5, 5, 11, 6, ink);
                    g.fill(5, 10, 11, 11, ink);
                    break;
                case 16: // Graduated ruler for full scale.
                    g.fill(1, 4, 15, 6, ink);
                    g.fill(1, 11, 15, 13, ink);
                    for (int x = 1; x <= 13; x += 3)
                        g.fill(x, 6, x + 2, x == 1 || x == 13 ? 11 : x == 7 ? 10 : 8, ink);
                    break;
            }
        }).width(16);
    }

    private UIComponent adjust(UiRuntime ui, int index) {
        UIComponent value = index == 16 ? button(index)
                : Ui.text(() -> label.apply(index)).flex();
        return Ui.row(Ui.button("-", () -> press.accept(index - 1)).height(18).width(28),
                indicator(ui, index), value, Ui.button("+", () -> press.accept(index + 1)).height(18).width(28)).gap(6).height(18);
    }

    static void draw(LegacyGuiGraphics graphics, UiRuntime ui, int x, int y, int mx, int my, float partial) {
        ColorScheme colors = ui.theme().colors();
        graphics.fill(x, y, x + WIDTH, y + HEIGHT, colors.borderStrong());
        graphics.fill(x + 1, y + 1, x + WIDTH - 1, y + HEIGHT - 1, colors.surface());
        graphics.fill(x + 1, y + 1, x + WIDTH - 1, y + 3, colors.primary());
        for (int i = 0; i < 4; i++) {
            int top = y + 8 + (4 + i) * 22;
            graphics.fill(x + 9, top, x + WIDTH - 9, top + 18, colors.input());
        }
        ui.render(graphics, mx, my, partial);
    }
}
