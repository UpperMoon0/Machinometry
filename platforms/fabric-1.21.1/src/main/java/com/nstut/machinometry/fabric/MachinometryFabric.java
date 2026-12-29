package com.nstut.machinometry.fabric;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;

public final class MachinometryFabric implements ModInitializer {
    public static final String MOD_ID = "machinometry";

    @Override
    public void onInitialize() {
        com.nstut.machinometry.api.HostIdentity.register(
                net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry.createPersistent(
                        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(MOD_ID, "host_id"),
                        com.mojang.serialization.Codec.STRING));
        FabricContent.register();
        net.minecraft.core.Registry.register(net.minecraft.core.registries.BuiltInRegistries.BLOCK_ENTITY_TYPE,
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(MOD_ID, "probe"), com.nstut.machinometry.api.ProbeTypes.create());
        if (FabricLoader.getInstance().isModLoaded("computercraft")) ComputerPeripheral.register();
    }
}
