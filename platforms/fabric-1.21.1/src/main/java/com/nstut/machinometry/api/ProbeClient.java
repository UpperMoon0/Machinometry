package com.nstut.machinometry.api;

import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;

public final class ProbeClient implements ClientModInitializer {
    public void onInitializeClient() {
        net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback.EVENT.register(
                (stack, context, flag, lines) -> InstrumentHelp.append(stack, lines,
                        net.minecraft.client.gui.screens.Screen.hasShiftDown(), true));
        if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("ponder")) {
            com.nstut.machinometry.ponder.WorkshopScenes.register();
        }
        BlockEntityRenderers.register(ProbeTypes.type, ProbeRenderer<ProbeBlockEntity>::new);
        BlockEntityRenderers.register(ProbeTypes.gauge, ProbeRenderer::new);
        BlockEntityRenderers.register(ProbeTypes.flow, InlineRenderer::new);
    }
}
