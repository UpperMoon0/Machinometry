package com.nstut.machinometry.core;

import com.nstut.openui.api.UIComponent;
import com.nstut.openui.api.Ui;
import com.nstut.openui.minecraft.UiScreen;
import com.nstut.openui.state.Signal;
import com.nstut.openui.state.Signals;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.inventory.ChestMenu;

/** Edits remain local until Apply. The menu owns the server-side validation. */
public final class RedstoneScreen extends UiScreen {
    private final ChestMenu menu;
    private final Component instrument;
    private final String unit;
    private final Signal<Boolean> enabled;
    private final Signal<String> op, threshold, side, mode, missing, units, band, scale, duration;
    private final Signal<String> error = Signals.of("");

    public RedstoneScreen(ChestMenu menu, Component title) {
        super(title);
        this.menu = menu;
        Object[] args = ((TranslatableContents) title.getContents()).getArgs();
        RedstoneControl control = RedstoneControl.probe();
        if (args.length > 0) control.load(args[0].toString(), 100);
        instrument = args.length > 1 && args[1] instanceof Component name ? name : title;
        unit = args.length > 2 ? args[2].toString() : "";
        var s = control.snapshot();
        enabled = Signals.of(s.enabled);
        op = Signals.of(s.op);
        threshold = Signals.of(s.threshold.toPlainString());
        side = Signals.of(s.side);
        mode = Signals.of(s.mode);
        missing = Signals.of(s.missing);
        units = Signals.of(s.relative ? "%" : "native");
        band = Signals.of(s.band.toPlainString());
        scale = Signals.of(s.scale == null ? "" : s.scale.toPlainString());
        duration = Signals.of(Integer.toString(s.duration));
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override protected int uiWidth() { return Math.min(396, width - 12); }
    @Override protected int uiHeight() { return Math.min(234, height - 8); }
    @Override protected int uiLeft() { return (width - uiWidth()) / 2; }
    @Override protected int uiTop() { return (height - uiHeight()) / 2; }

    private static Component msg(String key, Object... args) {
        return Component.translatable("machinometry.panel." + key, args);
    }

    private UIComponent field(String label, UIComponent control) {
        return Ui.column(Ui.text(msg(label)).nowrap().ellipsis(), control).gap(3).flex();
    }

    private UIComponent options(Signal<String> value, String... names) {
        var select = Ui.select(value);
        for (String name : names) select.option(msg(name), name);
        return select;
    }

    private Component summary() {
        if (!error.get().isEmpty() && draft() == null) return msg(error.get());
        if (!enabled.get()) return msg("disabled");
        return msg("summary", op.get(), threshold.get(), units.get().equals("%") ? "%" : unit, msg(side.get()));
    }

    @Override protected UIComponent buildUI() {
        int gap = uiHeight() < 225 ? 3 : 6;
        var comparison = Ui.select(op);
        for (int i = 0; i < PanelEdit.OPS.length; i++) comparison.option(msg("op" + i), PanelEdit.OPS[i]);
        var measure = Ui.select(units).option(msg("percent"), "%").option(msg("native", unit), "native");
        var header = Ui.row(Ui.heading(instrument).nowrap().ellipsis().flex(), Ui.text(msg("alarm")), Ui.toggle(enabled)).gap(7);
        var condition = Ui.row(field("condition", comparison), field("threshold", Ui.textField(threshold).maxLength(32)),
                field("units", measure)).gap(8);
        var output = Ui.row(field("side", options(side, PanelEdit.SIDES)), field("mode", options(mode, PanelEdit.MODES)),
                field("missing", options(missing, PanelEdit.MISSING))).gap(8);
        var tuning = Ui.row(field("hysteresis", Ui.textField(band).maxLength(32)),
                field("scale", Ui.textField(scale).maxLength(32).placeholder(msg("auto").getString())),
                field("duration", Ui.textField(duration).maxLength(4))).gap(8);
        var footer = Ui.row(Ui.button(msg("reset"), this::reset), Ui.spacer().flex(),
                Ui.button(msg("cancel"), this::onClose), Ui.confirmButton(msg("apply"), this::apply).width(74)).gap(5);
        return Ui.card(Ui.column(header, Ui.divider(), condition, output, tuning,
                Ui.card(Ui.column(Ui.heading(msg("output")),
                        Ui.text(this::summary).nowrap().ellipsis(),
                        Ui.text(() -> msg("explain_" + mode.get(), duration.get())).nowrap().ellipsis())
                        .gap(3)).padding(6).outlined(true),
                Ui.spacer().flex(), footer).gap(gap)).padding(10).outlined(true);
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
        draft.relative = units.get().equals("%");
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
