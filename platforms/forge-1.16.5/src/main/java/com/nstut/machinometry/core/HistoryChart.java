package com.nstut.machinometry.core;

import com.nstut.machinometry.api.ReadingPanel;
import com.nstut.openui.api.UIComponent;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

final class HistoryChart extends UIComponent {
    private final Supplier<ReadingPanel.Chart> chart;
    private final BooleanSupplier light;

    HistoryChart(Supplier<ReadingPanel.Chart> chart, BooleanSupplier light) {
        this.chart = chart;
        this.light = light;
    }

    @Override public int preferredWidth(net.minecraft.client.gui.FontRenderer font) { return 160; }
    @Override public int preferredHeight(net.minecraft.client.gui.FontRenderer font) { return 48; }
    @Override public void render(com.nstut.openui.graphics.LegacyGuiGraphics graphics, net.minecraft.client.gui.FontRenderer font, int mx, int my, float partial) {
        int x = getX(), y = getY();
        chart.get().draw((l, t, r, b, color) -> graphics.fill(x+l, y+t, x+r, y+b, color),
                getWidth(), getHeight(), light.getAsBoolean());
    }
}
