package com.nstut.machinometry.core;

import com.nstut.openui.api.UIComponent;
import com.nstut.machinometry.api.ReadingPanel;
import com.nstut.openui.state.Signal;
import com.nstut.openui.state.Signals;
import com.nstut.openui.api.Ui;
import com.nstut.openui.controls.IconWidget;
import com.nstut.openui.graphics.LegacyGuiGraphics;
import com.nstut.openui.runtime.UiRuntime;
import com.nstut.openui.theme.ColorScheme;
import com.nstut.openui.theme.Theme;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.ITextComponent;

/** Layout only. Live slot labels and every edit come from the server's panel. */
final class LegacyPanelLayout {
    static final int WIDTH = 308;
    static final int HEIGHT = 232;
    private final IntFunction<ITextComponent> label;
    private final IntConsumer press;
    private final IntFunction<ItemStack> icon;
    private final Function<String, ITextComponent> translate;
    private final IntSupplier sideMask;
    private final IntConsumer toggleSide;
    private final IntConsumer sendInput;
    private final java.util.function.IntUnaryOperator read;
    private final java.util.List<com.nstut.openui.state.Signal<String>> offsets = new java.util.ArrayList<>();
    private final int[] sent = new int[3];
    private Runnable leave, refresh;
    private int alarm, panelHeight = HEIGHT, originY;
    private boolean flow;
    private final java.util.function.Supplier<String> descriptor;
    private final IntConsumer saveReading;
    private final Function<String, ITextComponent> name;
    private ReadingPanel.Draft draft;
    private Signal<String> measurement, display;
    private String shownReading;
    private Runnable rebuildReadings;

    private boolean initialized;
    private boolean ready, resetting, confirmDiscard, invalid;
    private final com.nstut.openui.api.ButtonWidget[] ports = new com.nstut.openui.api.ButtonWidget[6];
    private final Path flag;
    private boolean light;

    LegacyPanelLayout(IntFunction<ITextComponent> label, IntConsumer press, IntFunction<ItemStack> icon,
                      Function<String, ITextComponent> translate, IntSupplier sideMask, IntConsumer toggleSide, IntConsumer sendInput, java.util.function.IntUnaryOperator read, java.util.function.Supplier<String> descriptor,
                      java.util.function.Supplier<String> series, IntConsumer saveReading, Function<String, ITextComponent> name, Function<String, ITextComponent> literal, Path config) {
        this.literal = literal;
        this.series = series;
        this.descriptor = descriptor;
        this.saveReading = saveReading;
        this.name = name;
        this.label = label;
        this.sendInput = sendInput;
        this.read = read;
        this.press = press;
        this.icon = icon;
        this.translate = translate;
        this.sideMask = sideMask;
        this.toggleSide = toggleSide;
        flag = config.resolve("machinometry-light.flag");
        light = Files.isRegularFile(flag);
    }

    void mount(UiRuntime ui, int x, int y, ITextComponent title, ITextComponent done, Runnable close) {
        rebuildReadings = () -> showReadings(ui, x, close);
        draft = null;
        offsets.clear();
        ui.theme(light ? Theme.light() : Theme.dark());
        originY = y;
        refresh = () -> mount(ui, x, y, title, done, close);
        leave = () -> {
            press.accept(14);
            mount(ui, x, y, title, done, close);
        };
        if (!initialized && read.applyAsInt(9) >= 0) {
            initialized = true;
            showTarget(ui, x);
            return;
        }
        initialized = true;
        alarm = read.applyAsInt(0);
        flow = !icon.apply(12).isEmpty();
        java.util.List<UIComponent> rows = new java.util.ArrayList<>();
        rows.add(
                Ui.row(symbol("signal"), Ui.text(title).flex(),
                        Ui.secondaryButton(() -> icon.apply(14).isEmpty() ? translate.apply("machinometry.panel.inline")
                                : translate.apply("machinometry.panel.target"), () -> {
                            if (icon.apply(14).isEmpty()) return;
                            press.accept(14);
                            showTarget(ui, x);
                        }).height(18).width(60).tooltip(translate.apply("machinometry.panel.help.target")),
                        Ui.secondaryButton(translate.apply("machinometry.panel.theme"), () -> toggle(ui))
                                .content(symbol(light ? "moon" : "sun"))
                                .height(18).width(24).tooltip(help("theme")),
                        Ui.confirmButton(done, close).height(18).width(62).tooltip(help("done"))).gap(4).height(18));
        if (alarm > 0) {
            rows.add(pair(0, 4));
            rows.add(pair(1, 5));
            rows.add(outputs());
            rows.add(adjust(ui, 10));
            rows.add(adjust(ui, 19));
            if (alarm == 2) rows.add(adjust(ui, 25));
        } else {
            rows.add(Ui.row(button(0)).height(18));
        }
        rows.add(adjust(ui, 16));
        rows.add(flow ? pair(13, 12) : Ui.row(button(13),
                Ui.button(text("readings"), () -> {
                    String data = descriptor.get();
                    if (data.isEmpty()) return;
                    draft = new ReadingPanel.Draft(data);
                    measurement = Signals.of(draft.active);
                    display = Signals.of(draft.pinned ? "diagnosticFace" : "liveFace");
                    rebuildReadings.run();
                }).height(18).flex().tooltip(help("readings"))).gap(4).height(18));
        UIComponent secondary = alarm >= 2 ? button(7)
                : Ui.text(() -> label.apply(6)).flex().tooltip(help("6"));
        rows.add(Ui.row(secondary,
                Ui.destructiveButton(() -> label.apply(8), () -> press.accept(8)).height(18).width(106).tooltip(help("8"))).gap(3).height(18));
        viewport(ui, x, 12 + 22 * rows.size());
        ui.setRoot(Ui.column(rows.toArray(new UIComponent[0])).gap(4));
    }

    private void viewport(UiRuntime ui, int x, int height) {
        panelHeight = height;
        ui.setViewport(x + 8, originY + (HEIGHT - height) / 2 + 8, WIDTH - 16, height - 16);
    }

    private void showTarget(UiRuntime ui, int x) {
        viewport(ui, x, HEIGHT);
        ui.setRoot(targetPage());
    }

    private ITextComponent text(String key) { return translate.apply("machinometry.panel." + key); }

    void restoreReadings(LegacyPanelLayout previous) {
        if (previous == null || previous.draft == null) return;
        draft = previous.draft;
        measurement = previous.measurement;
        display = previous.display;
        rebuildReadings.run();
    }

    private final java.util.function.Supplier<String> series;
    private final ReadingPanel.Chart history = new ReadingPanel.Chart();
    private ReadingPanel.Chart chart() { return history.update(series.get()); }

    private UIComponent graph;
    private final UIComponent[] stats = new UIComponent[4];
    private final String[] hints = new String[4];
    private final Function<String, ITextComponent> literal;

    private UIComponent statistic(String key, int i) {
        hints[i] = null;
        return stats[i] = Ui.row(Ui.text(text(key)), Ui.text(() -> literal.apply(chart().value(i))).flex())
                .gap(3).flex().focusable(true);
    }

    private void showReadings(UiRuntime ui, int x, Runnable close) {
        viewport(ui, x, HEIGHT);
        shownReading = measurement.get();
        boolean diagnostic = draft.supports(shownReading);
        if (!diagnostic) display.set("liveFace");
        com.nstut.openui.controls.Select<String> choices = Ui.select(measurement);
        for (int i = 0; i < draft.count(); i++) {
            String id = draft.id(i);
            if (!draft.locked || draft.active.equals(id)) choices.option(name.apply(id), id);
        }
        com.nstut.openui.controls.Select<String> face = Ui.select(display).option(text("liveFace"), "liveFace");
        if (diagnostic) face.option(text("diagnosticFace"), "diagnosticFace");
        graph = new HistoryChart(this::chart, () -> light).height(48).focusable(true).tooltip(label.apply(22));
        ui.setRoot(Ui.column(Ui.row(symbol("signal"), Ui.text(name.apply(draft.active)).flex()).gap(5),
                Ui.row(Ui.column(Ui.text(text("measurement")), choices.height(18).tooltip(text("help.measurement"))).gap(3).flex(3),
                        Ui.column(Ui.text(text("displayFace")), face.height(18).tooltip(text("help.displayFace"))).gap(3).flex(2)).gap(6),
                Ui.row(Ui.text(text("history")), Ui.text(() -> literal.apply(chart().value(4))).flex(),
                        Ui.text(() -> literal.apply(chart().value(0))).width(36)).gap(5),
                graph,
                Ui.row(statistic("minimum", 1), statistic("average", 2), statistic("maximum", 3)).gap(5),
                Ui.row(Ui.text(() -> text(display.get())), Ui.text(() -> measurement.get().equals(draft.active)
                        ? literal.apply(chart().preview("diagnosticFace".equals(display.get()))) : text("newSamples")).flex()).gap(5),
                Ui.text(text(draft.locked ? "lockedReading" : !diagnostic ? "onlyLive" : "liveAlarm")),
                Ui.spacer().flex(),
                Ui.row(Ui.button(text("back"), () -> refresh.run()).height(18).tooltip(help("back")),
                        Ui.spacer().flex(), Ui.confirmButton(text("saveReading"), () -> {
                            int code = draft.code(measurement.get(), "diagnosticFace".equals(display.get()));
                            if (code < 0) return;
                            saveReading.accept(code);
                            close.run();
                        }).height(18).tooltip(help("saveReading"))).gap(4)).gap(5));
    }

    void tick() {
        if (draft != null) {
            graph.tooltip(label.apply(22));
            for (int i = 1; i <= 3; i++) {
                String value = chart().exact(i);
                if (value.equals(hints[i])) continue;
                hints[i] = value;
                stats[i].tooltip(literal.apply(value));
                for (UIComponent child : stats[i].children()) child.tooltip(literal.apply(value));
            }
            if (!shownReading.equals(measurement.get())) rebuildReadings.run();
            return;
        }
        if (offsets.isEmpty() && (alarm != read.applyAsInt(0) || flow == icon.apply(12).isEmpty())) {
            refresh.run();
            return;
        }
        if (offsets.size() != 3 || read.applyAsInt(9) < 0) return;
        if (resetting && read.applyAsInt(15) < 2) return;
        resetting = false;
        for (int i = 0; i < ports.length; i++) ports[i].setActive(i == read.applyAsInt(9));
        if (!ready) {
            for (int i = 0; i < 3; i++) {
                sent[i] = read.applyAsInt(i * 3 + 1);
                offsets.get(i).set(Integer.toString(sent[i]));
            }
            ready = true;
        }
        invalid = !flush();
    }

    private boolean flush() {
        if (!ready) return false;
        for (int i = 0; i < 3; i++) {
            String value = offsets.get(i).get();
            if (!value.matches("-?[0-8]")) return false;
            int n = Integer.parseInt(value);
            if (sent[i] != n) {
                confirmDiscard = false;
                sendInput.accept(i * 17 + 8 + n);
            }
            sent[i] = n;
        }
        return true;
    }

    private UIComponent axis(int slot) {
        com.nstut.openui.state.Signal<String> value = com.nstut.openui.state.Signals.of("");
        offsets.add(value);
        return Ui.row(Ui.text(translate.apply("machinometry.panel.axis" + slot)),
                Ui.textField(value).maxLength(2).flex().height(18))
                .gap(4).flex().tooltip(translate.apply("machinometry.panel.help.axis" + slot));
    }

    private UIComponent port(int index, String key) {
        ports[index] = Ui.button(translate.apply("machinometry.panel." + key), () -> {
            if (ready) {
                confirmDiscard = false;
                sendInput.accept(51 + index);
            }
        });
        return ports[index].height(18).flex();
    }

    boolean back() {
        if (draft != null) { refresh.run(); return true; }
        if (offsets.isEmpty()) return false;
        if (!confirmDiscard && (invalid || read.applyAsInt(15) > 0)) confirmDiscard = true;
        else leave.run();
        return true;
    }

    private UIComponent targetPage() {
        ready = resetting = confirmDiscard = invalid = false;
        return Ui.column(Ui.row(item(11), Ui.text(() -> label.apply(11)).flex()).gap(6).height(18),
                Ui.text(() -> label.apply(10)), Ui.text(translate.apply("machinometry.panel.offset")),
                Ui.row(axis(1), axis(4), axis(7)).gap(8).height(20),
                Ui.text(() -> label.apply(9)),
                Ui.row(port(2,"north"), port(4,"west"), port(1,"up")).gap(4),
                Ui.row(port(3,"south"), port(5,"east"), port(0,"down")).gap(4),
                Ui.text(() -> confirmDiscard ? translate.apply("machinometry.panel.discard")
                        : invalid ? translate.apply("machinometry.panel.invalidAxis") : label.apply(15)), Ui.row(
                        Ui.secondaryButton(translate.apply("machinometry.panel.back"), this::back).flex().height(18),
                        Ui.secondaryButton(translate.apply("machinometry.panel.behind"), () -> {
                            ready = confirmDiscard = false;
                            resetting = true;
                            press.accept(13);
                        }).flex().height(18),
                        Ui.confirmButton(translate.apply("machinometry.panel.saveTarget"), () -> {
                            confirmDiscard = false;
                            if (flush()) press.accept(12);
                        }).flex().height(18)
                ).gap(4)).gap(6);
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
        refresh.run();
    }

    private IconWidget symbol(String key) {
        String file = light ? "light_" + key : key;
        return IconWidget.texture("machinometry", "textures/gui/panel/" + file + ".png", 64, 64).size(16);
    }

    private ITextComponent help(String key) {
        return translate.apply("machinometry.panel.legacy.help." + key);
    }

    private UIComponent outputs() {
        // Preserve the preset shortcut alongside the individual world faces.
        return Ui.row(button(2),
                Ui.button(translate.apply("machinometry.panel.legacy.output"), () -> press.accept(3))
                        .height(18).width(48).tooltip(help("3")),
                face(0), face(1), face(2), face(3), face(4), face(5)).gap(2).height(18);
    }

    private UIComponent face(int index) {
        int bit = 1 << index;
        String face = RedstoneControl.sideName(bit);
        String key = "machinometry.panel.legacy.face." + face;
        ITextComponent on = translate.apply(key + ".on");
        ITextComponent off = translate.apply(key + ".off");
        return Ui.button(() -> (sideMask.getAsInt() & bit) != 0 ? on : off, () -> toggleSide.accept(index))
                .height(18).width(24).tooltip(help(face));
    }

    private UIComponent button(int index) {
        return Ui.button(() -> label.apply(index), () -> press.accept(index))
                .height(18).flex().tooltip(help(Integer.toString(index)));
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
        return Ui.row(Ui.button("-", () -> press.accept(index - 1)).height(18).width(28)
                        .tooltip(help(Integer.toString(index - 1))),
                indicator(ui, index), value,
                Ui.button("+", () -> press.accept(index + 1)).height(18).width(28)
                        .tooltip(help(Integer.toString(index + 1))))
                .gap(6).height(18).tooltip(help(Integer.toString(index)));
    }

    void draw(LegacyGuiGraphics graphics, UiRuntime ui, int x, int y, int mx, int my, float partial) {
        y += (HEIGHT - panelHeight) / 2;
        ColorScheme colors = ui.theme().colors();
        graphics.fill(x, y, x + WIDTH, y + panelHeight, colors.borderStrong());
        graphics.fill(x + 1, y + 1, x + WIDTH - 1, y + panelHeight - 1, colors.surface());
        graphics.fill(x + 1, y + 1, x + WIDTH - 1, y + 3, colors.primary());
        ui.render(graphics, mx, my, partial);
    }
}
