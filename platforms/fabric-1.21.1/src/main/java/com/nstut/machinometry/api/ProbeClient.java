package com.nstut.machinometry.api;

import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;

public final class ProbeClient implements ClientModInitializer {
    public void onInitializeClient() {
        BlockEntityRenderers.register(ProbeTypes.type, ProbeRenderer<ProbeBlockEntity>::new);
        BlockEntityRenderers.register(ProbeTypes.gauge, ProbeRenderer::new);
    }
}
