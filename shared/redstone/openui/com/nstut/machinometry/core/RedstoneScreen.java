package com.nstut.machinometry.core;

import com.nstut.machinometry.api.MeasurementProfile;
import com.nstut.machinometry.api.ReadingPanel;
import com.nstut.openui.api.ButtonWidget;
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
        initialAlarm = alarmValues();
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
    @Override protected int uiHeight() {
        int size = readingDraft != null || editingTarget || enabled.get() ? 232 : binary() ? 100 : 134;
        return Math.min(size, height - 8);
    }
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

    private UIComponent alarmButton() {
        var label = msg("alarm");
        var button = new ButtonWidget(label) {
            // Label, padding and switch share one hover and keyboard target.
            @Override public UIComponent hitTest(int x, int y) {
                return super.hitTest(x, y) == null ? null : this;
            }
        };
        button.content(Ui.row(Ui.text(label).nowrap(), Ui.toggle(enabled).focusable(false).width(22).height(10))
                .gap(5).align(Alignment.CENTER));
        button.setActive(enabled.get());
        return button.onPress(() -> enabled.set(!enabled.get())).outline().height(18).tooltip(tip("alarm"));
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

    private boolean renderedEnabled;
    private String renderedMode;

    private void reflow() {
        uiRuntime().setViewport(uiLeft(), uiTop(), uiWidth(), uiHeight());
        rebuildUI();
    }

    @Override void closeInventory() {
        if (editingTarget) {
            if (saving) return;
            flushOffsets();
            confirmLocate = false;
        if (dirty && !confirmDiscard) {
                confirmDiscard = true;
                return;
            }
        }
        super.onClose();
    }

    private Component targetLabel(int slot) {
        var item = slots.getSlot(slot).getItem();
        return item.isEmpty() ? Component.literal("…") : item.getHoverName();
    }

    private final java.util.List<Signal<String>> offsets = java.util.List.of(Signals.of(""), Signals.of(""), Signals.of(""));
    private final int[] sent = new int[3];
    private static final String[] DIRECTIONS = {"down","up","north","south","west","east"};
    private final com.nstut.openui.api.ButtonWidget[] ports = new com.nstut.openui.api.ButtonWidget[6];
    private UIComponent machineIcon, locateButton;
    private ItemStack shown = ItemStack.EMPTY;
    private boolean ready, dirty, confirmDiscard, saving, restoring;
    private int port;

    private TranslatableContents translation(int slot) {
        return targetLabel(slot).getContents() instanceof TranslatableContents t &&
                t.getKey().startsWith("machinometry.mount.ui.") ? t : null;
    }

    private String raw(int slot) {
        var label = translation(slot);
        return label != null && label.getArgs().length > 0 ? label.getArgs()[0].toString() : "";
    }

    private void enterTarget() {
        if (!active()) return;
        ready = dirty = confirmDiscard = confirmLocate = saving = restoring = false;
        editingTarget = true;
        send(124);
        reflow();
    }

    private void leaveTarget() {
        if (saving || !active()) return;
        flushOffsets();
        if (dirty && !confirmDiscard) {
            confirmDiscard = true;
            return;
        }
        send(124);
        editingTarget = false;
        reflow();
    }

    @Override public void onClose() {
        if (readingDraft != null && active()) leaveReadings();
        else if (editingTarget && active()) leaveTarget();
        else super.onClose();
    }

    private void change() {
        dirty = true;
        confirmDiscard = confirmLocate = false;
    }

    private boolean flushOffsets() {
        if (!ready || saving || restoring) return false;
        boolean valid = true;
        for (int axis = 0; axis < 3; axis++) {
            String text = offsets.get(axis).get();
            if (!text.matches("-?[0-8]")) {
                dirty = true;
                valid = false;
                continue;
            }
            int value = Integer.parseInt(text);
            if (sent[axis] != value) {
                change();
                send(axis * 17 + value + 8);
                sent[axis] = value;
            }
        }
        return valid;
    }

    private void refreshPorts() {
        for (int i = 0; i < ports.length; i++) ports[i].setActive(i == port);
    }

    @Override public void tick() {
        super.tick();
        if (readingDraft != null) {
            updateStatHints();
            if (!shownReading.equals(selectedReading.get())) {
                if (!readingDraft.supports(selectedReading.get())) selectedFace.set("liveFace");
                reflow();
            }
            return;
        }
        if (active() && !editingTarget && (renderedEnabled != enabled.get() || !mode.get().equals(renderedMode))) {
            error.set("");
            reflow();
        }
        if (!active() || !editingTarget || translation(9) == null || translation(15) == null) return;
        var status = translation(15);
        if (saving && status.getArgs().length > 0 && !raw(15).equals(revision)) {
            saving = false;
            dirty = status.getKey().endsWith(".failed") || status.getKey().endsWith(".changed")
                    || raw(15).startsWith("error");
        }
        if (restoring && !status.getKey().endsWith(".pendingDirect") && !status.getKey().endsWith(".changed")) return;
        if (!ready || restoring) {
            for (int i = 0; i < 3; i++) {
                String value = raw(3*i + 1);
                if (!value.matches("-?[0-9]+")) return;
                sent[i] = Integer.parseInt(value);
                offsets.get(i).set(value);
            }
            for (int i = 0; i < 6; i++) if (translation(9).getKey().endsWith("." + DIRECTIONS[i])) port = i;
            refreshPorts();
            ready = true;
            restoring = false;
        }
        flushOffsets();
        locateButton.setVisible(canLocate(status.getKey()));
        ItemStack item = slots.getSlot(11).getItem();
        if (item.getItem() != shown.getItem()) {
            shown = item;
            machineIcon.clearChildren();
            machineIcon.addChild(Ui.icon(item));
        }
    }

    private boolean confirmLocate;

    private boolean previewCurrent() {
        if (translation(9) == null || !translation(9).getKey().endsWith("." + DIRECTIONS[port])) return false;
        for (int i = 0; i < 3; i++)
            if (!raw(i * 3 + 1).equals(Integer.toString(sent[i]))) return false;
        return true;
    }

    private boolean canLocate(String key) {
        return !key.endsWith(".protected") && !key.endsWith(".unloaded") && !key.endsWith(".range")
                && !key.endsWith(".self") && !key.endsWith(".instrument") && !key.endsWith(".empty")
                && !key.endsWith(".pendingDirect") && !key.endsWith(".invalid");
    }

    private void locate() {
        if (!active() || !flushOffsets() || translation(15) == null || !previewCurrent()) return;
        if (!canLocate(translation(15).getKey())) return;
        String[] xyz = raw(10).split(", ");
        if (xyz.length != 3) return;
        var rule = draft();
        if (!confirmLocate && (dirty || rule == null || !rule.sameActiveRule(original) || !rule.side.equals(original.side))) {
            confirmDiscard = false;
            confirmLocate = true;
            return;
        }
        net.minecraft.core.BlockPos pos;
        try {
            pos = new net.minecraft.core.BlockPos(Integer.parseInt(xyz[0]),
                    Integer.parseInt(xyz[1]), Integer.parseInt(xyz[2]));
        } catch (NumberFormatException ignored) { return; }
        if (minecraft.level == null || !minecraft.level.hasChunkAt(pos)) return;
        markBlock(pos, targetLabel(11).getString() + " · " + msg(DIRECTIONS[port]).getString());
        super.onClose();
    }

    private String revision;
    private void saveTarget() {
        if (!active() || !flushOffsets()) return;
        revision = raw(15);
        saving = true;
        confirmDiscard = confirmLocate = false;
        send(122);
    }

    private UIComponent offsetAxis(int axis) {
        var signal = offsets.get(axis);
        var box = number(signal, 2);
        var help = tip("axis" + (axis*3+1));
        return Ui.row(Ui.heading(Component.literal("XYZ".substring(axis,axis+1))),
                box.height(20).flex().tooltip(help)).gap(5).align(Alignment.CENTER).flex().tooltip(help);
    }

    private UIComponent portButton(int index) {
        var label = msg(DIRECTIONS[index]);
        var button = Ui.button(label, () -> {
            if (!active() || !ready || saving || restoring) return;
            port = index;
            send(51 + index);
            change();
            refreshPorts();
        }).outline();
        ports[index] = button;
        button.content(Ui.row(selectionMark(() -> port == index), Ui.text(label).nowrap().ellipsis().flex())
                .gap(5).align(Alignment.CENTER));
        return button.flex().height(19).tooltip(msg("portHelp", label));
    }

    private Component distance() {
        int sum = 0;
        for (int v : sent) sum += v * v;
        return msg("distance", String.format(java.util.Locale.ROOT, "%.1f", Math.sqrt(sum)));
    }

    private Component feedback() {
        if (confirmDiscard) return msg("discard");
        if (confirmLocate) return msg("confirmLocate");
        if (!ready || saving || restoring) return Component.literal("…");
        for (var value : offsets) if (!value.get().matches("-?[0-8]")) return msg("invalidAxis");
        return previewCurrent() ? targetLabel(15) : Component.literal("…");
    }

    private UIComponent targetPage() {
        var title = Ui.row(Ui.icon(gauge), Ui.heading(instrument).nowrap().ellipsis().flex(),
                Ui.text(msg("target")), themeButton()).align(Alignment.CENTER).gap(6);
        shown = ItemStack.EMPTY;
        machineIcon = Ui.row().width(18).height(16);
        locateButton = Ui.button(msg("locate"), this::locate).outline().height(18).tooltip(tip("locate"));
        locateButton.setVisible(false);
        var machine = Ui.row(machineIcon, Ui.text(() -> targetLabel(11)).nowrap().ellipsis().flex(),
                Ui.text(() -> Component.literal(raw(10))).nowrap().tooltip(tip("position")),
                locateButton)
                .align(Alignment.CENTER).gap(6);
        var offset = Ui.row(Ui.heading(msg("offset")), Ui.spacer().flex(), Ui.text(this::distance))
                .align(Alignment.CENTER).tooltip(tip("offset"));
        var footer = Ui.row(Ui.button(msg("back"), this::leaveTarget).outline().height(18).tooltip(tip("back")),
                Ui.spacer().flex(),
                Ui.button(msg("behind"), () -> {
                    if (!active() || !ready || saving) return;
                    restoring = true;
                    change();
                    send(123);
                }).outline().height(18).tooltip(tip("behind")),
                Ui.confirmButton(msg("saveTarget"), this::saveTarget).height(18).tooltip(tip("saveTarget"))).gap(4);
        var portsTop = Ui.row(portButton(2), portButton(4), portButton(1)).gap(5);
        var portsBottom = Ui.row(portButton(3), portButton(5), portButton(0)).gap(5);
        refreshPorts();
        return Ui.card(Ui.column(title, Ui.divider(), machine, Ui.divider(), offset,
                Ui.row(offsetAxis(0), offsetAxis(1), offsetAxis(2)).gap(12),
                Ui.row(Ui.heading(msg("machineFace")).tooltip(tip("machineFace")), Ui.spacer().flex()), portsTop, portsBottom,
                Ui.divider(), Ui.row(IconWidget.custom(10, g -> {
                    var t = translation(15);
                    boolean live = t != null && (t.getKey().endsWith(".live") || t.getKey().endsWith(".directLive"));
                    int color = live && !dirty ? (light ? 0xff146444 : 0xff60dbac) : (light ? 0xff945707 : 0xffffc564);
                    g.fill(2, 1, 8, 9, color);
                    g.fill(1, 2, 9, 8, color);
                }), Ui.text(this::feedback).nowrap().ellipsis().flex()).gap(6).align(Alignment.CENTER),
                Ui.spacer().flex(), footer)
                .gap(uiHeight() < 224 ? 3 : 5)).padding(8).outlined(true);
    }

    @Override protected UIComponent buildUI() {
        if (readingDraft != null) return readingPage();
        if (editingTarget) return targetPage();
        renderedEnabled = enabled.get();
        renderedMode = mode.get();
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
                hasTarget ? Ui.button(msg("target"), this::enterTarget).outline().height(18).tooltip(tip("target")) : Ui.spacer().width(0),
                alarmButton(), themeButton()).gap(7).align(Alignment.CENTER);
        var body = Ui.column(header, Ui.divider()).gap(gap);
        if (renderedEnabled) {
            body.addChild(binary() ? stateCondition() : Ui.row(field("condition", comparison),
                    field("threshold", number(threshold, 32)), field("units", measure),
                    field("hysteresis", number(band, 32))).gap(uiWidth() < 372 ? 4 : 6));
        }
        if (renderedEnabled || !binary()) {
            var response = Ui.row().gap(uiWidth() < 372 ? 4 : 6);
            if (renderedEnabled) {
                response.addChild(field("mode", options(mode, PanelEdit.MODES)));
                if ("pulse".equals(renderedMode)) response.addChild(field("duration", number(duration, 4)));
                response.addChild(field("missing", options(missing, PanelEdit.MISSING)));
            } else if (flow) {
                response.addChild(field("units", measure));
            }
            if (!binary()) response.addChild(field("scale", number(scale, 32).placeholder(msg("auto").getString())));
            body.addChild(response);
            body.addChild(Ui.divider());
        }
        if (renderedEnabled) {
            body.addChild(outputs());
            body.addChild(Ui.divider());
        }
        var preview = Ui.row(symbol("signal"),
                Ui.text(this::summary).nowrap().ellipsis().flex()).gap(5).align(Alignment.CENTER).tooltip(tip("output"));
        var footer = Ui.row().gap(5);
        if (renderedEnabled && original.enabled && renderedMode.equals(original.mode)
                && ("latch".equals(renderedMode) || "pulse".equals(renderedMode)))
            footer.addChild(Ui.button(msg("pulse".equals(renderedMode) ? "stopPulse" : "reset"), this::reset).outline().height(18).tooltip(tip("reset")));
        if (!flow) footer.addChild(Ui.button(msg("readings"), this::enterReadings)
                .outline().height(18).tooltip(tip("readings")));
        footer.addChild(Ui.spacer().flex());
        footer.addChild(Ui.button(msg("cancel"), this::onClose).outline().height(18).tooltip(tip("cancel")));
        footer.addChild(Ui.confirmButton(msg("apply"), this::apply).width(74).height(18).tooltip(tip("apply")));
        body.addChild(preview);
        body.addChild(Ui.spacer().flex());
        body.addChild(footer);
        return Ui.card(body).padding(8).outlined(true);
    }

    private ReadingPanel.Draft readingDraft;
    private final Signal<String> selectedReading = Signals.of(""), selectedFace = Signals.of("liveFace");
    private String shownReading;
    private final java.util.List<Object> initialAlarm;

    private java.util.List<Object> alarmValues() {
        return java.util.List.of(enabled.get(), op.get(), threshold.get(), side.get(), mode.get(), missing.get(),
                units.get(), band.get(), scale.get(), duration.get(), state.get());
    }

    private void enterReadings() {
        if (!active() || !(targetLabel(21).getContents() instanceof TranslatableContents label)
                || !"machinometry.panel.readingSlot".equals(label.getKey()) || label.getArgs().length != 2) return;
        readingDraft = new ReadingPanel.Draft(label.getArgs()[1].toString());
        selectedReading.set(readingDraft.active);
        selectedFace.set(readingDraft.pinned ? "diagnosticFace" : "liveFace");
        reflow();
    }

    private void leaveReadings() {
        readingDraft = null;
        reflow();
    }

    private void saveReading() {
        if (!active() || !initialAlarm.equals(alarmValues())) return;
        int code = readingDraft.code(selectedReading.get(), "diagnosticFace".equals(selectedFace.get()));
        if (code < 0) return;
        send(code);
        super.onClose();
    }

    private Component readingName(String id) {
        return Component.translatable("block." + id.replace(':', '.'));
    }

    private final ReadingPanel.Chart history = new ReadingPanel.Chart();

    private ReadingPanel.Chart chart() {
        var label = targetLabel(23).getContents();
        return history.update(label instanceof TranslatableContents t && t.getArgs().length == 2
                ? t.getArgs()[1].toString() : "");
    }

    private UIComponent graph;
    private final UIComponent[] stats = new UIComponent[4];
    private final String[] hints = new String[4];

    private UIComponent statistic(String key, int index) {
        hints[index] = null;
        return stats[index] = Ui.row(Ui.text(msg(key)),
                Ui.text(() -> Component.literal(chart().value(index))).nowrap().ellipsis().flex())
                .gap(3).flex().focusable(true);
    }

    private void updateStatHints() {
        var current = chart();
        if (graph != null) graph.tooltip(targetLabel(22));
        for (int i = 1; i <= 3; i++) {
            String text = current.exact(i);
            if (stats[i] == null || text.equals(hints[i])) continue;
            hints[i] = text;
            var tip = Component.literal(text);
            stats[i].tooltip(tip);
            for (var child : stats[i].children()) child.tooltip(tip);
        }
    }

    private Component previewFace() {
        if (!selectedReading.get().equals(readingDraft.active)) return msg("newSamples");
        return msg(selectedFace.get()).copy().append("  ·  ")
                .append(chart().preview("diagnosticFace".equals(selectedFace.get())));
    }

    private UIComponent readingPage() {
        shownReading = selectedReading.get();
        var choices = new HelpSelect(selectedReading);
        for (int i = 0; i < readingDraft.count(); i++) {
            String id = readingDraft.id(i);
            if (!readingDraft.locked || readingDraft.active.equals(id))
                choices.choice(id, readingName(id), readingName(id), null);
        }
        boolean diagnostic = readingDraft.supports(shownReading);
        var face = diagnostic ? options(selectedFace, "liveFace", "diagnosticFace") : options(selectedFace, "liveFace");
        boolean dirtyAlarm = !initialAlarm.equals(alarmValues());
        var footer = Ui.row(Ui.button(msg("back"), this::leaveReadings).outline().height(18).tooltip(tip("back")),
                Ui.spacer().flex()).gap(5);
        if (!dirtyAlarm) footer.addChild(Ui.confirmButton(msg("saveReading"), this::saveReading)
                .height(18).tooltip(tip("saveReading")));
        graph = new HistoryChart(this::chart, () -> light).height(58).focusable(true).tooltip(targetLabel(22));
        var header = Ui.row(Ui.icon(gauge), Ui.heading(readingName(readingDraft.active)).nowrap().ellipsis().flex(),
                themeButton()).gap(5).align(Alignment.CENTER);
        var controls = Ui.row(Ui.column(Ui.text(msg("measurement")), choices.height(18).tooltip(tip("measurement"))).gap(3).flex(3),
                Ui.column(Ui.text(msg("displayFace")), face.height(18).tooltip(tip("displayFace"))).gap(3).flex(2)).gap(8);
        var body = Ui.column(header, Ui.divider(), controls, Ui.divider(),
                Ui.row(Ui.text(msg("history")).tooltip(tip("historyFor")), Ui.text(() -> Component.literal(chart().value(4).isEmpty() ? "" : "· " + chart().value(4))).nowrap().ellipsis().flex(),
                        Ui.text(() -> Component.literal(chart().value(0))).nowrap().width(36)).gap(5),
                graph,
                Ui.row(statistic("minimum", 1), Ui.divider().width(1), statistic("average", 2),
                        Ui.divider().width(1), statistic("maximum", 3)).gap(6),
                Ui.row(symbol("signal"), Ui.text(this::previewFace).nowrap().ellipsis().flex())
                        .gap(4).align(Alignment.CENTER).tooltip(tip("displayFace")),
                Ui.spacer().flex()).gap(4);
        if (dirtyAlarm || readingDraft.locked || !diagnostic)
            body.addChild(Ui.text(msg(dirtyAlarm ? "pendingAlarm" : readingDraft.locked ? "lockedReading" : "onlyLive")));
        body.addChild(footer);
        return Ui.card(body).padding(8).outlined(true);
    }

    private void apply() {
        if (!active()) return;
        var draft = draft();
        if (draft == null) return;
        PanelEdit.send(draft, this::send);
        onClose();
    }

    private RedstoneControl.Settings draft() {
        var draft = new RedstoneControl.Settings(original);
        draft.duration = original.duration;
        draft.enabled = enabled.get();
        draft.relative = units.get().startsWith("%");
        draft.explicitWindow = flow;
        draft.window = selectedWindow();
        draft.op = op.get();
        draft.side = side.get();
        draft.mode = mode.get();
        draft.missing = missing.get();
        if (!draft.enabled) {
            draft.relative = original.relative;
            draft.op = original.op;
        } else if (binary()) AlarmForm.setState(draft, state.get());
        String[] numbers = binary() ? new String[0] : new String[]{threshold.get(), band.get(), scale.get()};
        for (int i = draft.enabled ? 0 : 2; i < numbers.length; i++) {
            try {
                PanelEdit.setNumber(draft, i + 5, numbers[i].trim());
            } catch (IllegalArgumentException badInput) {
                error.set("invalid" + i);
                return null;
            }
        }
        try {
            if (draft.enabled) AlarmForm.pulseDuration(draft, duration.get());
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
