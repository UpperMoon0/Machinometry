package com.nstut.machinometry.core;

import com.nstut.openui.compat.LegacyFont;
import com.nstut.openui.compat.LegacyWidget;
import com.nstut.openui.graphics.LegacyGuiGraphics;
import com.nstut.openui.runtime.NativeWidgetHost;
import com.nstut.openui.runtime.UiRuntime;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.CPacketClickWindow;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.client.event.GuiOpenEvent;

final class RedstoneScreen extends GuiContainer {
    private UiRuntime ui;
    private LegacyPanelLayout layout;

    static void replace(GuiOpenEvent event, ContainerChest menu) {
        event.setGui(new RedstoneScreen(menu));
    }

    private RedstoneScreen(ContainerChest menu) {
        super(menu);
        xSize = LegacyPanelLayout.WIDTH;
        ySize = LegacyPanelLayout.HEIGHT;
    }

    @Override public void initGui() {
        super.initGui();
        if (ui != null) ui.close();
        ui = new UiRuntime(new LegacyFont(fontRenderer), new NativeWidgetHost() {
            public void add(LegacyWidget widget) {}
            public void remove(LegacyWidget widget) {}
        });
        LegacyPanelLayout previous = layout;
        layout = new LegacyPanelLayout(this::label, this::press, i -> inventorySlots.getSlot(i).getStack(),
                TextComponentTranslation::new, this::sideMask, index -> press(3, index + 2),
                id -> press(9, 10 + id), this::input,
                () -> inventorySlots.getSlot(21).getStack().getTagCompound() == null ? "" : inventorySlots.getSlot(21).getStack().getTagCompound().getString("GaugeModes"),
                () -> inventorySlots.getSlot(23).getStack().getTagCompound() == null ? "" : inventorySlots.getSlot(23).getStack().getTagCompound().getString("GaugeChart"),
                code -> press(21, code), id -> new TextComponentTranslation("tile." + id.replace(':', '.') + ".name"), TextComponentString::new,
                mc.gameDir.toPath().resolve("config"));
        layout.mount(ui, guiLeft, guiTop,
                new TextComponentTranslation("machinometry.redstone"), new TextComponentTranslation("gui.done"),
                () -> mc.player.closeScreen());
        layout.restoreReadings(previous);
    }

    private ITextComponent label(int slot) {
        ItemStack icon = inventorySlots.getSlot(slot).getStack();
        return new TextComponentString(icon.isEmpty() ? "..." : icon.getDisplayName());
    }

    private int input(int slot) {
        net.minecraft.nbt.NBTTagCompound tag = inventorySlots.getSlot(slot).getStack().getTagCompound();
        return tag == null || !tag.hasKey("GaugeInput") ? -10 : tag.getInteger("GaugeInput");
    }

    private int sideMask() {
        ItemStack compass = inventorySlots.getSlot(3).getStack();
        return compass.getTagCompound() == null ? 0 : compass.getTagCompound().getInteger(RedstoneMenu.SIDES);
    }

    private void press(int slot) { press(slot, 0); }

    private void press(int slot, int button) {
        if (mc.player.openContainer != inventorySlots || inventorySlots.getSlot(slot).getStack().isEmpty()) return;
        // The server returns EMPTY without moving the icon. Avoid predicting a pickup.
        mc.player.connection.sendPacket(new CPacketClickWindow(inventorySlots.windowId, slot, button, ClickType.PICKUP,
                ItemStack.EMPTY, inventorySlots.getNextTransactionID(mc.player.inventory)));
    }

    @Override public void drawScreen(int x, int y, float partial) {
        layout.tick();
        drawDefaultBackground();
        try (LegacyGuiGraphics graphics = new LegacyGuiGraphics()) {
            layout.draw(graphics, ui, guiLeft, guiTop, x, y, partial);
        }
    }

    @Override protected void keyTyped(char ch, int code) throws java.io.IOException {
        if (code == 1 || mc.gameSettings.keyBindInventory.isActiveAndMatches(code)) {
            if (ui.overlays().hasBlockingOverlay()) { ui.keyPressed(code, 0, 0); return; }
            if (code == 1 || !ui.hasTextInputFocus()) {
                if (!layout.back()) mc.player.closeScreen();
                return;
            }
            ui.charTyped(ch, 0);
            return;
        }
        if (!ui.keyPressed(code, 0, 0) && !ui.charTyped(ch, 0)) super.keyTyped(ch, code);
    }
    @Override protected void drawGuiContainerBackgroundLayer(float partial, int x, int y) {}
    @Override protected void mouseClicked(int x, int y, int button) { ui.mouseClicked(x, y, button); }
    @Override protected void mouseReleased(int x, int y, int button) { ui.mouseReleased(x, y, button); }
    @Override public void onGuiClosed() {
        if (ui != null) ui.close();
        super.onGuiClosed();
    }
}
