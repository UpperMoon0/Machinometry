package com.nstut.machinometry.forge;

import com.nstut.machinometry.api.ComputerReadings;
import com.nstut.machinometry.computer.ReadingPeripheral;
import dan200.computercraft.api.peripheral.IPeripheral;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.AttachCapabilitiesEvent;

/** Attach a separate read-only peripheral without taking over the meter's transport faces. */
final class ComputerCraftBridge implements ICapabilityProvider {
    private static final ResourceLocation ID = new ResourceLocation("machinometry", "peripheral");
    private static final Capability<IPeripheral> PERIPHERAL = CapabilityManager.get(new CapabilityToken<>() {});
    private final LazyOptional<IPeripheral> peripheral;

    static void register() {
        MinecraftForge.EVENT_BUS.addGenericListener(BlockEntity.class, ComputerCraftBridge::attach);
    }

    private static void attach(AttachCapabilitiesEvent<BlockEntity> event) {
        if (!(event.getObject() instanceof ComputerReadings.Source)) return;
        var provider = new ComputerCraftBridge(event.getObject());
        event.addCapability(ID, provider);
        event.addListener(provider.peripheral::invalidate);
    }

    private ComputerCraftBridge(BlockEntity instrument) {
        peripheral = LazyOptional.of(() -> new ReadingPeripheral(instrument));
    }

    @Override public <T> LazyOptional<T> getCapability(Capability<T> capability, Direction side) {
        return PERIPHERAL.orEmpty(capability, peripheral);
    }
}
