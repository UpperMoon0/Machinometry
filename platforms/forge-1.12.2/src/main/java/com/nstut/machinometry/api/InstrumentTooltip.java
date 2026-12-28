package com.nstut.machinometry.api;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.Item;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.item.ItemBlock;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;

@EventBusSubscriber(modid = "machinometry", value = Side.CLIENT)
public final class InstrumentTooltip {
    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        Item item = event.getItemStack().getItem();
        if (!(item instanceof ItemBlock) || !(((ItemBlock) item).getBlock() instanceof ProbeBlock)) return;
        Instrument instrument = ((ProbeBlock) ((ItemBlock) item).getBlock()).instrument;
        String prefix = "tooltip." + instrument.id().replace(':', '.');
        if (!I18n.hasKey(prefix + ".scope") || !I18n.hasKey(prefix + ".mount")) return;
        String unit = instrument.unit();
        if (instrument.id().startsWith("machinometry:") && unit.endsWith("/s"))
            unit = unit.substring(0, unit.length() - 2);
        if (!GuiScreen.isShiftKeyDown()) {
            event.getToolTip().add(TextFormatting.GRAY + I18n.format("machinometry.help.expand",
                    TextFormatting.AQUA + net.minecraft.client.settings.GameSettings.getKeyDisplayString(42)));
            return;
        }
        event.getToolTip().add(TextFormatting.AQUA + I18n.format(prefix + ".mount"));
        event.getToolTip().add(I18n.format(prefix + ".scope"));
        if (!unit.isEmpty()) event.getToolTip().add(I18n.format("machinometry.help.unit", unit));
        event.getToolTip().add(TextFormatting.GRAY + I18n.format("machinometry.help.configure",
                Minecraft.getMinecraft().gameSettings.keyBindUseItem.getDisplayName()));
    }
}
