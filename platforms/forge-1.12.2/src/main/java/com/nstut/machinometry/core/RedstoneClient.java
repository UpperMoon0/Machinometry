package com.nstut.machinometry.core;

import net.minecraft.client.gui.inventory.GuiChest;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.inventory.IInventory;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;

@Mod.EventBusSubscriber(modid = "machinometry", value = Side.CLIENT)
public final class RedstoneClient {
    @SubscribeEvent public static void open(GuiOpenEvent event) {
        if (!(event.getGui() instanceof GuiChest) || !Loader.isModLoaded("openui_mc")) return;
        GuiChest chest = (GuiChest) event.getGui();
        if (!(chest.inventorySlots instanceof ContainerChest)) return;
        ContainerChest menu = (ContainerChest) chest.inventorySlots;
        IInventory contents = menu.getLowerChestInventory();
        String title = new TextComponentTranslation("machinometry.redstone").getUnformattedText();
        if (contents.getSizeInventory() == 27 && (title + "\u00a7r").equals(contents.getName()))
            RedstoneScreen.replace(event, menu);
    }
}
