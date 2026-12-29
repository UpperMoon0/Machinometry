package com.nstut.machinometry.core;

import com.nstut.openui.api.ButtonWidget;
import com.nstut.openui.api.UIComponent;
import com.nstut.openui.api.Ui;
import com.nstut.openui.layout.Alignment;
import com.nstut.openui.state.Signal;
import com.nstut.openui.state.Signals;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import static com.nstut.machinometry.core.ConfiguratorMenu.option;

/** Select the paste transform, leaving the stored output mask unchanged. */
public final class ConfiguratorScreen extends InstrumentScreen {
    private final Component source;
    private final boolean legacy;
    private final Signal<Boolean> relative;
    private ButtonWidget rotate, fixed;
    private String action;

    public static ConfiguratorScreen from(ChestMenu menu, Component title) {
        if (!(title.getContents() instanceof TranslatableContents text)
                || !"machinometry.selector.title".equals(text.getKey())) return null;
        Object[] args = text.getArgs();
        if (args.length != 3 || !(args[1] instanceof Component source)) return null;
        String mode = args[0] instanceof Component value ? value.getString() : args[0].toString();
        if (!"relative".equals(mode) && !"absolute".equals(mode) && !"legacy".equals(mode)) return null;
        String action = args[2] instanceof Component name ? name.getString() : args[2].toString();
        if (!java.util.Set.of("copy", "link", "unlink").contains(action)) return null;
        return new ConfiguratorScreen(menu, title, mode, source, action);
    }

    private ConfiguratorScreen(ChestMenu menu, Component title, String mode, Component source, String action) {
        super(menu, title);
        this.source = source;
        this.action = action;
        legacy = "legacy".equals(mode);
        relative = Signals.of("relative".equals(mode));
    }

    @Override protected int uiWidth() { return Math.min(378, width - 12); }
    @Override protected int uiHeight() { return Math.min(209, height - 8); }

    private void select(boolean value) {
        if (legacy) return;
        relative.set(value);
        rotate.setActive(value);
        fixed.setActive(!value);
    }

    private ButtonWidget choice(boolean turn) {
        String key = turn ? "relative" : "absolute";
        var button = new ButtonWidget(option(key)) {
            @Override public boolean mouseScrolled(double x, double y, double delta) {
                if (legacy || delta == 0) return false;
                select(delta > 0);
                return true;
            }
        };
        button.onPress(() -> select(turn)).outline().enabled(!legacy || !turn);
        button.setActive(turn == relative.get());
        button.content(Ui.row(selectionMark(() -> relative.get() == turn),
                Ui.column(Ui.heading(option(key)).nowrap().ellipsis(),
                        Ui.text(option(key + ".action")).nowrap().ellipsis()).gap(3).flex())
                .align(Alignment.CENTER).gap(6));
        button.height(36).flex().tooltip(option(legacy ? "legacy" : "help." + key));
        return button;
    }

    private UIComponent tab(String key, net.minecraft.world.item.Item icon) {
        var button = Ui.button(option(key), () -> {
            if (!action.equals(key)) {
                action = key;
                rebuildUI();
            }
        }).outline();
        button.content(Ui.row(Ui.icon(new ItemStack(icon)), Ui.text(option(key)).nowrap().ellipsis().flex())
                .gap(4).align(Alignment.CENTER));
        button.setActive(action.equals(key));
        return button.height(25).flex().tooltip(option(key + ".help"));
    }

    private UIComponent instructions() {
        boolean link = action.equals("link");
        var first = Ui.row(Ui.icon(new ItemStack(link ? Items.TRIPWIRE_HOOK : Items.SHEARS)),
                Ui.column(Ui.heading(option(action + ".step1")), Ui.text(option(action + ".help"))).gap(3).flex())
                .gap(7).align(Alignment.CENTER);
        var second = Ui.row(Ui.icon(new ItemStack(link ? Items.COMPASS : Items.REPEATER)),
                Ui.column(Ui.heading(option(action + ".step2")),
                        Ui.text(option(link ? "link.range" : "unlink.detail"))).gap(3).flex())
                .gap(7).align(Alignment.CENTER);
        return Ui.column(first, second).gap(10);
    }

    @Override protected UIComponent buildUI() {
        ItemStack tool = BuiltInRegistries.ITEM.stream().filter(item -> item instanceof GaugeConfigurator)
                .findFirst().map(ItemStack::new).orElseGet(() -> new ItemStack(Items.COMPASS));
        var header = Ui.row(Ui.icon(tool), Ui.heading(option("title")).nowrap().ellipsis().flex(),
                themeButton()).gap(6).align(Alignment.CENTER);
        rotate = choice(true);
        fixed = choice(false);
        var preview = Ui.row(Ui.icon(new ItemStack(Items.COMPASS)),
                Ui.column(Ui.text(option("example")), Ui.text(() ->
                        option(relative.get() ? "example.relative" : "example.absolute"))).gap(3).flex())
                .align(Alignment.CENTER).gap(6);
        var footer = Ui.row(Ui.spacer().flex(),
                Ui.button(msg("cancel"), this::onClose).outline().height(18).tooltip(option("cancel")),
                Ui.confirmButton(msg("apply"), this::apply).width(74).height(18).tooltip(option("apply"))).gap(5);
        var modes = Ui.row(tab("copy", Items.PAPER), tab("link", Items.TRIPWIRE_HOOK),
                tab("unlink", Items.SHEARS)).gap(4);
        var transform = Ui.column(Ui.row(rotate, fixed).gap(6), legacy ? Ui.text(option("legacy")) : preview).gap(5);
        return Ui.card(Ui.column(header, modes, Ui.text(source).nowrap().ellipsis().tooltip(source),
                Ui.divider(), action.equals("copy") ? transform : instructions(),
                Ui.spacer().flex(), footer).gap(5)).padding(8).outlined(true);
    }

    private void apply() {
        if (active()) send(switch (action) {
            case "link" -> ConfiguratorMenu.LINK;
            case "unlink" -> ConfiguratorMenu.UNLINK;
            default -> legacy ? ConfiguratorMenu.COPY :
                    relative.get() ? ConfiguratorMenu.RELATIVE : ConfiguratorMenu.ABSOLUTE;
        });
        onClose();
    }
}
