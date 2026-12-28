package com.nstut.machinometry.api;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.Item;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.BlockItem;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;

@EventBusSubscriber(modid = "machinometry", value = Dist.CLIENT)
public final class InstrumentTooltip {
    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        Item item = event.getItemStack().getItem();
        if (!(item instanceof BlockItem) || !(((BlockItem) item).getBlock() instanceof ProbeBlock)) return;
        Instrument instrument = ((ProbeBlock) ((BlockItem) item).getBlock()).instrument;
        String prefix = "tooltip." + instrument.id().replace(':', '.');
        if (!I18n.exists(prefix + ".scope") || !I18n.exists(prefix + ".mount")) return;
        String unit = instrument.unit();
        if (instrument.id().startsWith("machinometry:") && unit.endsWith("/s"))
            unit = unit.substring(0, unit.length() - 2);
        if (!Screen.hasShiftDown()) {
            event.getToolTip().add(new TranslationTextComponent("machinometry.help.expand",
                    new TranslationTextComponent("key.keyboard.left.shift").withStyle(TextFormatting.AQUA))
                    .withStyle(TextFormatting.GRAY));
            return;
        }
        event.getToolTip().add(new TranslationTextComponent(prefix + ".mount").withStyle(TextFormatting.AQUA));
        event.getToolTip().add(new TranslationTextComponent(prefix + ".scope"));
        if (!unit.isEmpty()) event.getToolTip().add(new TranslationTextComponent("machinometry.help.unit", unit));
        event.getToolTip().add(new TranslationTextComponent("machinometry.help.configure",
                Minecraft.getInstance().options.keyUse.getTranslatedKeyMessage()).withStyle(TextFormatting.GRAY));
    }
}
