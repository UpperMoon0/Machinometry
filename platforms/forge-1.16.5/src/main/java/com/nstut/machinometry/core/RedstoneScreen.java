package com.nstut.machinometry.core;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.nstut.openui.graphics.LegacyGuiGraphics;
import com.nstut.openui.runtime.NativeWidgetHost;
import com.nstut.openui.runtime.UiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.inventory.ChestScreen;
import net.minecraft.client.gui.screen.inventory.ContainerScreen;
import net.minecraft.client.gui.widget.Widget;
import net.minecraft.inventory.container.ChestContainer;
import net.minecraft.inventory.container.ClickType;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.CClickWindowPacket;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraftforge.client.event.GuiOpenEvent;

final class RedstoneScreen extends ContainerScreen<ChestContainer> {
    private UiRuntime ui;
    private LegacyPanelLayout layout;

    static void replace(GuiOpenEvent event, ChestScreen chest) {
        event.setGui(new RedstoneScreen(chest));
    }

    private RedstoneScreen(ChestScreen chest) {
        super(chest.getMenu(), Minecraft.getInstance().player.inventory, chest.getTitle());
        imageWidth = LegacyPanelLayout.WIDTH;
        imageHeight = LegacyPanelLayout.HEIGHT;
    }

    @Override protected void init() {
        super.init();
        if (ui != null) ui.close();
        ui = new UiRuntime(font, new NativeWidgetHost() {
            public void add(Widget widget) {}
            public void remove(Widget widget) {}
        });
        LegacyPanelLayout previous = layout;
        layout = new LegacyPanelLayout(this::label, this::press, i -> menu.getSlot(i).getItem(),
                TranslationTextComponent::new, this::sideMask, index -> press(3, index + 2),
                id -> press(9, 10 + id), this::input,
                () -> menu.getSlot(21).getItem().getTag() == null ? "" : menu.getSlot(21).getItem().getTag().getString("GaugeModes"),
                () -> menu.getSlot(23).getItem().getTag() == null ? "" : menu.getSlot(23).getItem().getTag().getString("GaugeChart"),
                code -> press(21, code), id -> new TranslationTextComponent("block." + id.replace(':', '.')), StringTextComponent::new,
                minecraft.gameDirectory.toPath().resolve("config"));
        layout.mount(ui, leftPos, topPos,
                getTitle(), new TranslationTextComponent("gui.done"),
                this::onClose);
        layout.restoreReadings(previous);
    }

    private ITextComponent label(int slot) {
        ItemStack icon = menu.getSlot(slot).getItem();
        return icon.isEmpty() ? new StringTextComponent("...") : icon.getHoverName();
    }

    private int input(int slot) {
        net.minecraft.nbt.CompoundNBT tag = menu.getSlot(slot).getItem().getTag();
        return tag == null || !tag.contains("GaugeInput") ? -10 : tag.getInt("GaugeInput");
    }

    private int sideMask() {
        ItemStack compass = menu.getSlot(3).getItem();
        return compass.getTag() == null ? 0 : compass.getTag().getInt(RedstoneMenu.SIDES);
    }

    private void press(int slot) { press(slot, 0); }

    private void press(int slot, int button) {
        if (minecraft.player.containerMenu != menu || menu.getSlot(slot).getItem().isEmpty()) return;
        // The server returns EMPTY without moving the icon. Avoid predicting a pickup.
        minecraft.player.connection.send(new CClickWindowPacket(menu.containerId, slot, button, ClickType.PICKUP,
                ItemStack.EMPTY, menu.backup(minecraft.player.inventory)));
    }

    @Override public void render(MatrixStack matrix, int x, int y, float partial) {
        layout.tick();
        renderBackground(matrix);
        layout.draw(new LegacyGuiGraphics(matrix), ui, leftPos, topPos, x, y, partial);
    }

    @Override protected void renderBg(MatrixStack matrix, float partial, int x, int y) {}
    @Override public boolean mouseClicked(double x, double y, int button) { return ui.mouseClicked(x, y, button); }
    @Override public boolean mouseReleased(double x, double y, int button) { return ui.mouseReleased(x, y, button); }
    @Override public boolean charTyped(char ch, int mods) {
        return ui.charTyped(ch, mods) || super.charTyped(ch, mods);
    }
    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (key == 256 || minecraft.options.keyInventory.matches(key, scan)) {
            if (ui.overlays().hasBlockingOverlay()) { ui.keyPressed(key, scan, mods); return true; }
            if (key == 256 || !ui.hasTextInputFocus()) {
                if (!layout.back()) onClose();
            } else ui.keyPressed(key, scan, mods);
            return true;
        }
        return ui.keyPressed(key, scan, mods) || super.keyPressed(key, scan, mods);
    }
    @Override public void removed() {
        if (ui != null) ui.close();
        super.removed();
    }
}
