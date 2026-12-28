package com.nstut.machinometry.core;

import com.nstut.openui.api.Ui;
import com.nstut.openui.api.VStack;
import com.nstut.openui.controls.Card;
import com.nstut.openui.controls.IconWidget;
import com.nstut.openui.controls.Select;
import com.nstut.openui.layout.Alignment;
import com.nstut.openui.overlay.OverlayHandle;
import com.nstut.openui.overlay.OverlayLayer;
import com.nstut.openui.state.Signal;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;

/** Each choice owns its hover help. The stock Select paints every row as one hit target. */
final class HelpSelect extends Select<String> {
    private record Choice(String value, Component label, Component help, Supplier<IconWidget> icon) {}
    private final List<Choice> choices = new ArrayList<>();
    private OverlayHandle popup;

    HelpSelect(Signal<String> signal) { super(signal); }

    void choice(String value, Component label, Component help, Supplier<IconWidget> icon) {
        if (icon == null) option(label, value);
        else option(label, value, icon.get());
        choices.add(new Choice(value, label, help, icon));
    }

    @Override public void toggleDropdown() {
        if (popup == null) openDropdown();
        else closeDropdown();
    }

    @Override public void closeDropdown() {
        if (popup != null) popup.close();
    }

    @Override public void openDropdown() {
        if (popup != null || runtime() == null) return;
        var rows = new VStack().gap(2);
        for (var choice : choices) {
            var button = Ui.button(choice.label(), () -> {
                setValue(choice.value());
                closeDropdown();
            }).alignLeft().activeIndicator();
            button.setActive(choice.value().equals(getValue()));
            if (choice.icon() != null) {
                button.content(Ui.row(Ui.spacer().width(4), choice.icon().get(),
                        Ui.text(choice.label()).nowrap().ellipsis().flex()).gap(3).align(Alignment.CENTER));
            }
            rows.addChild(button.height(18).tooltip(choice.help()));
        }
        var menu = new Card(rows) {
            @Override public void layout(int x, int y, int w, int h) {
                var anchor = HelpSelect.this;
                int height = choices.size() * 20 + 6;
                int top = anchor.getY() + anchor.getHeight() + 2;
                if (top + height > y + h) top = Math.max(y, anchor.getY() - height - 2);
                super.layout(anchor.getX(), top, anchor.getWidth(), height);
            }
        }.padding(4).elevated(true);
        popup = runtime().overlays().show(OverlayLayer.DROPDOWN, menu, false, true, true, () -> popup = null);
    }
}
