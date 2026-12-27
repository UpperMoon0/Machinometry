package com.nstut.machinometry.api;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod("machinometry")
public final class MachinometryNeoForge {
    public MachinometryNeoForge(IEventBus bus) {
        DeferredRegister<BlockEntityType<?>> types = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, "machinometry");
        types.register("probe", ProbeTypes::create);
        types.register(bus);
    }
}
