package com.nstut.machinometry.core;

import net.minecraft.client.gui.screen.inventory.ChestScreen;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "machinometry", value = Dist.CLIENT)
public final class RedstoneClient {
    @SubscribeEvent public static void open(GuiOpenEvent event) {
        if (!(event.getGui() instanceof ChestScreen) || !ModList.get().isLoaded("openui_mc")) return;
        ChestScreen chest = (ChestScreen) event.getGui();
        ITextComponent title = chest.getTitle();
        if (chest.getMenu().getRowCount() == 3 && title instanceof TranslationTextComponent
                && "machinometry.redstone".equals(((TranslationTextComponent) title).getKey()))
            RedstoneScreen.replace(event, chest);
    }
}
