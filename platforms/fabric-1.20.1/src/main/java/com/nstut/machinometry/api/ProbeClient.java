package com.nstut.machinometry.api;

import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;

public final class ProbeClient implements ClientModInitializer {
    public void onInitializeClient() {
        if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("ponder")) {
            com.nstut.machinometry.ponder.WorkshopScenes.register();
        }
        BlockEntityRenderers.register(ProbeTypes.type, ProbeRenderer<ProbeBlockEntity>::new);
        BlockEntityRenderers.register(ProbeTypes.gauge, ProbeRenderer::new);
        BlockEntityRenderers.register(ProbeTypes.flow, InlineRenderer::new);
    }
}
