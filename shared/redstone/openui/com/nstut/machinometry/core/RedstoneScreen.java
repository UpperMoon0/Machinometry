package com.nstut.machinometry.core;

import com.nstut.machinometry.api.MeasurementProfile;
import com.nstut.openui.api.UIComponent;
import com.nstut.openui.controls.IconWidget;
import com.nstut.openui.controls.TextField;
import net.minecraft.client.gui.components.EditBox;
import java.util.function.Consumer;
import com.nstut.openui.layout.Alignment;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.nstut.openui.api.Ui;
import com.nstut.openui.state.Signal;
import com.nstut.openui.state.Signals;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.inventory.ChestMenu;

/** Edits remain local until Apply. The menu owns the server-side validation. */
public final class RedstoneScreen extends InstrumentScreen {
    private final ItemStack gauge;
    private final ChestMenu slots;
    private final boolean hasTarget;
    private boolean editingTarget;
    private final Consumer<EditBox> configureField;
    private final Component instrument;
    private final String unit;
    private final boolean flow;
    private final MeasurementProfile profile;
    private final boolean overload;
    private final RedstoneControl.Settings original;
    private final Signal<String> state;
    private final Signal<Boolean> enabled;
    private final Signal<String> op, threshold, side, mode, missing, units, band, scale, duration;
    private final Signal<String> error = Signals.of("");

    public RedstoneScreen(ChestMenu menu, Component title) {
        this(menu, title, field -> {});
    }

    RedstoneScreen(ChestMenu menu, Component title, Consumer<EditBox> configureField) {
        super(menu, title);
        this.configureField = configureField;
        Object[] args = ((TranslatableContents) title.getContents()).getArgs();
        slots = menu;
        hasTarget = args.length > 3 && "target".equals(args[3].toString());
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
        String id = BuiltInRegistries.ITEM.getKey(gauge.getItem()).toString();
        profile = MeasurementProfile.forId(id);
        overload = id.equals("machinometry_create:overstress_indicator");
        var s = control.snapshot();
        original = s;
        state = Signals.of(AlarmForm.state(s));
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

    @Override protected int uiWidth() { return Math.min(412, width - 12); }
    @Override protected int uiHeight() { return Math.min(232, height - 8); }
    private static Component tip(String name) { return msg("help." + name); }

    private UIComponent field(String label, UIComponent control) {
        Component help = tip(label);
        // The select arrow and waveform take space that a numeric input can use for text.
        int weight = uiWidth() >= 372 || label.equals("state") ? 1 : switch (label) {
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
        if (binary() && !"stateSaved".equals(state.get()))
            return msg("stateSummary", msg(mode.get()), msg(stateKey(state.get())));
        return msg("summary", op.get(), threshold.get(), units.get().startsWith("%") ? "%" : " " + selectedUnit(), msg(mode.get()));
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
        var check = selectionMark(() -> (selectedMask & bit) != 0);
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

    private boolean binary() {
        return "binary".equals(profile.type());
    }

    private String stateKey(String choice) {
        return overload && !choice.equals("stateSaved") ? choice + "Overload" : choice;
    }

    private UIComponent stateCondition() {
        var select = new HelpSelect(state);
        for (String choice : new String[]{"stateOn", "stateOff", "stateSaved"}) {
            if (choice.equals("stateSaved") && !AlarmForm.state(original).equals(choice)) continue;
            select.choice(choice, msg(stateKey(choice)), tip(stateKey(choice)), null);
        }
        var detail = Ui.text(() -> state.get().equals("stateSaved")
                ? msg("savedCondition", op.get(), threshold.get(), original.relative ? "%" : "", band.get(),
                    scale.get().isEmpty() ? msg("auto") : scale.get())
                : msg("stateHint")).nowrap().ellipsis();
        return Ui.row(field("state", select),
                Ui.column(Ui.text(msg("stateReading")), detail).gap(6).flex(2).tooltip(tip("state")))
                .gap(6);
    }

    private String unitChoice() {
        if ("rotation".equals(profile.type())) return "signed";
        if (profile.estimated()) return profile.type().equals("duration") ? "estimated" : "estimatedRate";
        return switch (unit) {
            case "K" -> "kelvin";
            case "jobs", "tasks" -> "jobCount";
            case "%" -> "actualPercent";
            default -> "native";
        };
    }

    private static void enableDuration(TextField field, String mode) {
        boolean pulse = mode.equals("pulse");
        field.focusable(pulse);
        field.getEditBox().active = pulse;
        field.getEditBox().setEditable(pulse);
        if (!pulse) field.getEditBox().setFocused(false);
    }

    private Component targetLabel(int slot) {
        var item = slots.getSlot(slot).getItem();
        return item.isEmpty() ? Component.literal("…") : item.getHoverName();
    }

    private void targetButton(int slot) {
        if (!active()) return;
        send(110 + slot);
        if (slot == 14) {
            editingTarget = !editingTarget;
            rebuildUI();
        }
    }

    private UIComponent offsetAxis(int center) {
        return Ui.row(Ui.button("-", () -> targetButton(center - 1)).outline().width(23).height(20),
                Ui.text(() -> targetLabel(center)).nowrap().ellipsis().flex(),
                Ui.button("+", () -> targetButton(center + 1)).outline().width(23).height(20))
                .align(Alignment.CENTER).gap(4).flex().tooltip(tip("axis" + center));
    }

    private UIComponent targetPage() {
        var title = Ui.row(Ui.icon(gauge), Ui.heading(msg("target")).flex(), themeButton())
                .align(Alignment.CENTER).gap(6);
        var position = Ui.row(Ui.icon(new ItemStack(Items.COMPASS)),
                Ui.text(() -> targetLabel(10)).nowrap().ellipsis().flex()).align(Alignment.CENTER).gap(5);
        var face = Ui.row(Ui.text(() -> targetLabel(9)).flex(),
                Ui.button(msg("cycle"), () -> targetButton(9)).outline().height(18).tooltip(tip("cycle")))
                .align(Alignment.CENTER).gap(5);
        var footer = Ui.row(Ui.button(msg("back"), () -> targetButton(14)).outline().height(18).tooltip(tip("back")),
                Ui.spacer().flex(),
                Ui.button(msg("behind"), () -> targetButton(13)).outline().height(18).tooltip(tip("behind")),
                Ui.confirmButton(msg("saveTarget"), () -> targetButton(12)).height(18).tooltip(tip("saveTarget"))).gap(4);
        return Ui.card(Ui.column(title, Ui.divider(), Ui.text(() -> targetLabel(16)).nowrap().ellipsis(),
                Ui.row(offsetAxis(1), offsetAxis(4), offsetAxis(7)).gap(6), position,
                Ui.text(() -> targetLabel(11)).nowrap().ellipsis(), face, Ui.divider(),
                Ui.text(() -> targetLabel(15)).nowrap().ellipsis(), Ui.spacer().flex(), footer)
                .gap(uiHeight() < 220 ? 3 : 6)).padding(8).outlined(true);
    }

    @Override protected UIComponent buildUI() {
        if (editingTarget) return targetPage();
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
            String choice = unitChoice();
            String percent = choice.equals("signed") ? "magnitude" : "percent";
            measure.choice("%", msg(percent), tip(percent), null);
            Component label = choice.equals("native") && uiWidth() < 372 ? msg("nativeShort") : msg(choice, unit);
            measure.choice("native", label, msg("help." + choice, unit), null);
        }
        var header = Ui.row(Ui.icon(gauge), Ui.heading(instrument).nowrap().ellipsis().flex(),
                hasTarget ? Ui.button(msg("target"), () -> targetButton(14)).outline().height(18).tooltip(tip("target")) : Ui.spacer().width(0),
                Ui.text(msg("alarm")).tooltip(tip("alarm")), Ui.toggle(enabled).tooltip(tip("alarm")), themeButton()).gap(7).align(Alignment.CENTER);
        var condition = binary() ? stateCondition() : Ui.row(field("condition", comparison), field("threshold", number(threshold, 32)),
                field("units", measure), field("hysteresis", number(band, 32))).gap(uiWidth() < 372 ? 4 : 6);
        var ticks = number(duration, 4);
        var modes = options(mode, PanelEdit.MODES);
        enableDuration(ticks, mode.get());
        modes.onChange(next -> enableDuration(ticks, next));
        var response = Ui.row(field("mode", modes), field("duration", ticks),
                field("missing", options(missing, PanelEdit.MISSING))).gap(uiWidth() < 372 ? 4 : 6);
        if (!binary()) response.addChild(field("scale", number(scale, 32).placeholder(msg("auto").getString())));
        var preview = Ui.row(Ui.icon(new ItemStack(Items.COMPARATOR)),
                Ui.text(this::summary).nowrap().ellipsis().flex()).gap(5).align(Alignment.CENTER).tooltip(tip("output"));
        var footer = Ui.row(Ui.button(msg("reset"), this::reset).outline().height(18).tooltip(tip("reset")), Ui.spacer().flex(),
                Ui.button(msg("cancel"), this::onClose).outline().height(18).tooltip(tip("cancel")),
                Ui.confirmButton(msg("apply"), this::apply).width(74).height(18).tooltip(tip("apply"))).gap(5);
        return Ui.card(Ui.column(header, Ui.divider(), condition, response, Ui.divider(), outputs(),
                Ui.divider(), preview, footer).gap(gap)).padding(8).outlined(true);
    }

    private void apply() {
        if (!active()) return;
        var draft = draft();
        if (draft == null) return;
        PanelEdit.send(draft, this::send);
        onClose();
    }

    private RedstoneControl.Settings draft() {
        var draft = binary() ? new RedstoneControl.Settings(original) : new RedstoneControl.Settings(false);
        draft.duration = original.duration;
        draft.enabled = enabled.get();
        draft.relative = units.get().startsWith("%");
        draft.explicitWindow = flow;
        draft.window = selectedWindow();
        draft.op = op.get();
        draft.side = side.get();
        draft.mode = mode.get();
        draft.missing = missing.get();
        if (binary()) AlarmForm.setState(draft, state.get());
        String[] numbers = binary() ? new String[0] : new String[]{threshold.get(), band.get(), scale.get()};
        for (int i = 0; i < numbers.length; i++) {
            try {
                PanelEdit.setNumber(draft, i + 5, numbers[i].trim());
            } catch (IllegalArgumentException badInput) {
                error.set("invalid" + i);
                return null;
            }
        }
        try {
            AlarmForm.pulseDuration(draft, duration.get());
        } catch (IllegalArgumentException badInput) {
            error.set("invalid3");
            return null;
        }
        return draft;
    }

    private void reset() {
        if (active()) send(102);
        onClose();
    }
}
