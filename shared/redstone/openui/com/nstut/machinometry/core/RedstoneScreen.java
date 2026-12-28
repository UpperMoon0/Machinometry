package com.nstut.machinometry.core;

import com.nstut.openui.api.UIComponent;
import com.nstut.openui.controls.IconWidget;
import com.nstut.openui.controls.TextField;
import net.minecraft.client.gui.components.EditBox;
import java.util.function.Consumer;
import com.nstut.openui.layout.Alignment;
import com.nstut.openui.theme.Theme;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import com.nstut.openui.api.Ui;
import com.nstut.openui.minecraft.UiScreen;
import com.nstut.openui.state.Signal;
import com.nstut.openui.state.Signals;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.inventory.ChestMenu;

/** Edits remain local until Apply. The menu owns the server-side validation. */
public final class RedstoneScreen extends UiScreen {
    private static final Path LIGHT = Path.of("config", "machinometry-light.flag");
    private static boolean light = Files.exists(LIGHT);
    private final ItemStack gauge;
    private final Consumer<EditBox> configureField;
    private final ChestMenu menu;
    private final Component instrument;
    private final String unit;
    private final boolean flow;
    private final Signal<Boolean> enabled;
    private final Signal<String> op, threshold, side, mode, missing, units, band, scale, duration;
    private final Signal<String> error = Signals.of("");

    public RedstoneScreen(ChestMenu menu, Component title) {
        this(menu, title, field -> {});
    }

    RedstoneScreen(ChestMenu menu, Component title, Consumer<EditBox> configureField) {
        super(title);
        this.configureField = configureField;
        this.menu = menu;
        Object[] args = ((TranslatableContents) title.getContents()).getArgs();
        RedstoneControl control = RedstoneControl.probe();
        if (args.length > 0) control.load(args[0].toString(), 100);
        instrument = args.length > 1 && args[1] instanceof Component name ? name : title;
        gauge = BuiltInRegistries.BLOCK.stream()
                .filter(block -> BuiltInRegistries.BLOCK.getKey(block).getNamespace().startsWith("machinometry"))
                .filter(block -> block.getName().equals(instrument))
                .findFirst().map(block -> new ItemStack(block)).orElseGet(() -> new ItemStack(Items.COMPARATOR));
        unit = args.length > 2 ? args[2].toString() : "";
        flow = !gauge.isEmpty() && BuiltInRegistries.ITEM.getKey(gauge.getItem()).getNamespace().equals("machinometry")
                && BuiltInRegistries.ITEM.getKey(gauge.getItem()).getPath().endsWith("_flow_meter");
        var s = control.snapshot();
        enabled = Signals.of(s.enabled);
        op = Signals.of(s.op);
        threshold = Signals.of(s.threshold.toPlainString());
        side = Signals.of(s.side);
        mode = Signals.of(s.mode);
        missing = Signals.of(s.missing);
        units = Signals.of((s.relative ? "%" : "native") + (flow ? Integer.toString(s.window) : ""));
        band = Signals.of(s.band.toPlainString());
        scale = Signals.of(s.scale == null ? "" : s.scale.toPlainString());
        duration = Signals.of(Integer.toString(s.duration));
    }

    @Override protected void init() {
        super.init();
        uiRuntime().theme(light ? Theme.light() : Theme.dark());
    }

    private UIComponent themeButton() {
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

    private TextField number(Signal<String> value, int length) {
        TextField field = Ui.textField(value).maxLength(length);
        configureField.accept(field.getEditBox());
        return field;
    }

    private IconWidget modeIcon(String name) {
        return IconWidget.custom(12, g -> {
            // The selected dropdown row is deep blue even in the light theme.
            if (light) {
                g.fill(-1, 1, 13, 11, 0xFFF0F1F5);
                g.fill(0, 0, 12, 12, 0xFFF0F1F5);
            }
            int color = light ? 0xFF2054AD : 0xFF62E6C4;
            switch (name) {
                case "level" -> {
                    // Sustained output, with no fixed falling edge.
                    g.fill(0, 9, 4, 11, color);
                    g.fill(2, 2, 4, 9, color);
                    g.fill(4, 2, 12, 4, color);
                }
                case "pulse" -> {
                    g.fill(0, 9, 4, 11, color);
                    g.fill(2, 2, 4, 9, color);
                    g.fill(4, 2, 8, 4, color);
                    g.fill(7, 2, 9, 11, color);
                    g.fill(9, 9, 12, 11, color);
                }
                case "latch" -> {
                    // A closed lock denotes a signal held until reset.
                    g.fill(4, 0, 8, 2, color);
                    g.fill(3, 1, 5, 5, color);
                    g.fill(7, 1, 9, 5, color);
                    g.fill(1, 5, 11, 7, color);
                    g.fill(1, 7, 5, 10, color);
                    g.fill(7, 7, 11, 10, color);
                    g.fill(1, 10, 11, 12, color);
                }
            }
        });
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override protected int uiWidth() { return Math.min(412, width - 12); }
    @Override protected int uiHeight() { return Math.min(232, height - 8); }
    @Override protected int uiLeft() { return (width - uiWidth()) / 2; }
    @Override protected int uiTop() { return (height - uiHeight()) / 2; }

    private static Component msg(String key, Object... args) {
        return Component.translatable("machinometry.panel." + key, args);
    }

    private static Component tip(String name) { return msg("help." + name); }

    private UIComponent field(String label, UIComponent control) {
        Component help = tip(label);
        // The select arrow and waveform take space that a numeric input can use for text.
        int weight = uiWidth() >= 372 ? 1 : switch (label) {
            case "condition", "mode" -> 88;
            case "threshold", "duration" -> 55;
            case "units", "missing" -> 77;
            default -> 60;
        };
        return Ui.column(Ui.text(msg(label)).nowrap().ellipsis().tooltip(help), control.height(18).tooltip(help))
                .gap(3).flex(weight).tooltip(help);
    }

    private HelpSelect options(Signal<String> value, String... names) {
        var select = new HelpSelect(value);
        for (String name : names)
            select.choice(name, msg(name), tip(name), value == mode ? () -> modeIcon(name) : null);
        return select;
    }

    private int selectedWindow() {
        return units.get().endsWith("200") ? 200 : units.get().endsWith("20") ? 20 : 1;
    }

    private String selectedUnit() {
        return flow && selectedWindow() != 1 ? unit.replace("/t", "/s") : unit;
    }

    private Component summary() {
        if (!error.get().isEmpty() && draft() == null) return msg(error.get());
        if (!enabled.get()) return msg("disabled");
        if (side.get().equals("none")) return msg("unrouted");
        return msg("summary", op.get(), threshold.get(), units.get().startsWith("%") ? "%" : selectedUnit(), msg(mode.get()));
    }

    private final com.nstut.openui.api.ButtonWidget[] faces = new com.nstut.openui.api.ButtonWidget[6];

    private int selectedMask;

    private void selectFaces(int mask) {
        selectedMask = mask;
        side.set(RedstoneControl.sideName(mask));
        for (int i = 0; i < faces.length; i++) {
            boolean selected = (mask & (1 << i)) != 0;
            var button = faces[i];
            button.setActive(selected);
            button.tooltip(msg(selected ? "disconnect" : "connect", button.getLabel()));
        }
    }

    private UIComponent face(int index) {
        int bit = 1 << index;
        var label = msg(RedstoneControl.sideName(bit));
        var button = Ui.button(label, () -> selectFaces(selectedMask ^ bit)).outline();
        faces[index] = button;
        // The check stays visible independently of hover and keyboard focus.
        var check = IconWidget.custom(12, g -> {
            boolean selected = (selectedMask & bit) != 0;
            int edge = selected ? (light ? 0xFF264BA2 : 0xFF62E6C4) : (light ? 0xFF757887 : 0xFF9899AA);
            int ink = light ? 0xFFFFFFFF : 0xFF142E29;
            g.fill(1, 0, 11, 12, edge);
            g.fill(0, 1, 12, 11, edge);
            if (selected) {
                for (int i = 0; i < 3; i++) g.fill(2+i, 5+i, 4+i, 7+i, ink);
                for (int i = 0; i < 5; i++) g.fill(4+i, 7-i, 6+i, 9-i, ink);
            } else g.fill(1, 1, 11, 11, light ? 0xFFF4F5F9 : 0xFF19191F);
        });
        button.content(Ui.row(Ui.spacer().width(1), check, Ui.text(label).nowrap().ellipsis().flex())
                .gap(5).align(Alignment.CENTER));
        return button.height(20).flex();
    }

    private UIComponent outputs() {
        var header = Ui.row(Ui.heading(msg("side")).tooltip(tip("side")),
                Ui.text(() -> msg("count", Integer.bitCount(selectedMask))).tooltip(tip("side")), Ui.spacer().flex(),
                Ui.button(msg("all"), () -> selectFaces(63)).outline().height(18).tooltip(tip("all")),
                Ui.button(msg("clear"), () -> selectFaces(0)).outline().height(18).tooltip(tip("clear")))
                .gap(6).align(Alignment.CENTER);
        var first = Ui.row(face(0), face(3), face(4)).gap(5);
        var second = Ui.row(face(2), face(1), face(5)).gap(5);
        selectFaces(RedstoneControl.sideMask(side.get()));
        return Ui.column(header, first, second).gap(3);
    }

    @Override protected UIComponent buildUI() {
        int gap = uiHeight() < 230 ? 2 : 3;
        var comparison = new HelpSelect(op);
        for (int i = 0; i < PanelEdit.OPS.length; i++) comparison.choice(PanelEdit.OPS[i], msg("op" + i), tip("op" + i), null);
        var measure = new HelpSelect(units);
        if (flow) {
            for (int ticks : new int[]{1, 20, 200}) {
                var help = tip("window" + ticks);
                String rate = ticks == 1 ? unit : unit.replace("/t", "/s");
                measure.choice("%" + ticks, msg("window" + ticks, "%"), help, null);
                measure.choice("native" + ticks, msg("window" + ticks, rate.replace("droplets", "dr")), help, null);
            }
        } else {
            measure.choice("%", msg("percent"), tip("percent"), null);
            measure.choice("native", uiWidth() < 372 ? msg("nativeShort") : msg("native", unit), msg("help.native", unit), null);
        }
        var header = Ui.row(Ui.icon(gauge), Ui.heading(instrument).nowrap().ellipsis().flex(),
                Ui.text(msg("alarm")).tooltip(tip("alarm")), Ui.toggle(enabled).tooltip(tip("alarm")), themeButton()).gap(7).align(Alignment.CENTER);
        var condition = Ui.row(field("condition", comparison), field("threshold", number(threshold, 32)),
                field("units", measure), field("hysteresis", number(band, 32))).gap(uiWidth() < 372 ? 4 : 6);
        var response = Ui.row(field("mode", options(mode, PanelEdit.MODES)),
                field("duration", number(duration, 4)), field("missing", options(missing, PanelEdit.MISSING)),
                field("scale", number(scale, 32).placeholder(msg("auto").getString()))).gap(uiWidth() < 372 ? 4 : 6);
        var preview = Ui.row(Ui.icon(new ItemStack(Items.COMPARATOR)),
                Ui.text(this::summary).nowrap().ellipsis().flex()).gap(5).align(Alignment.CENTER).tooltip(tip("output"));
        var footer = Ui.row(Ui.button(msg("reset"), this::reset).outline().height(18).tooltip(tip("reset")), Ui.spacer().flex(),
                Ui.button(msg("cancel"), this::onClose).outline().height(18).tooltip(tip("cancel")),
                Ui.confirmButton(msg("apply"), this::apply).width(74).height(18).tooltip(tip("apply"))).gap(5);
        return Ui.card(Ui.column(header, Ui.divider(), condition, response, Ui.divider(), outputs(),
                Ui.divider(), preview, footer).gap(gap)).padding(8).outlined(true);
    }

    private boolean active() {
        return minecraft != null && minecraft.player != null && minecraft.gameMode != null &&
                minecraft.player.containerMenu == menu;
    }

    private void send(int id) { minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id); }

    private void apply() {
        if (!active()) return;
        var draft = draft();
        if (draft == null) return;
        PanelEdit.send(draft, this::send);
        onClose();
    }

    private RedstoneControl.Settings draft() {
        var draft = new RedstoneControl.Settings(enabled.get());
        draft.relative = units.get().startsWith("%");
        draft.explicitWindow = flow;
        draft.window = selectedWindow();
        draft.op = op.get();
        draft.side = side.get();
        draft.mode = mode.get();
        draft.missing = missing.get();
        String[] numbers = {threshold.get(), band.get(), scale.get(), duration.get()};
        for (int i = 0; i < numbers.length; i++) {
            try {
                PanelEdit.setNumber(draft, i + 5, numbers[i].trim());
            } catch (IllegalArgumentException badInput) {
                error.set("invalid" + i);
                return null;
            }
        }
        return draft;
    }

    private void reset() {
        if (active()) send(102);
        onClose();
    }

    @Override public void tick() {
        super.tick();
        if (!active()) onClose();
    }

    @Override public void onClose() {
        if (active()) minecraft.player.closeContainer();
        else super.onClose();
    }
}
