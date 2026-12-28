package com.nstut.machinometry.fabric;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;

public final class MachinometryFabric implements ModInitializer {
    public static final String MOD_ID = "machinometry";

    @Override
    public void onInitialize() {
        FabricContent.register();
        net.minecraft.core.Registry.register(net.minecraft.core.registries.BuiltInRegistries.BLOCK_ENTITY_TYPE,
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(MOD_ID, "probe"), com.nstut.machinometry.api.ProbeTypes.create());
        if (FabricLoader.getInstance().isModLoaded("computercraft")) ComputerPeripheral.register();
    }
}
