package com.nstut.machinometry.forge;

import com.nstut.machinometry.api.ComputerReadings;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IPeripheral;
import java.util.Collections;
import java.util.Map;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.Direction;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityInject;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.AttachCapabilitiesEvent;

/** One peripheral per instrument, invalidated by Forge with the instrument. */
public final class MeterPeripheral implements IPeripheral {
    @CapabilityInject(IPeripheral.class)
    private static Capability<IPeripheral> peripheral;

    private static final ResourceLocation KEY = new ResourceLocation("machinometry", "peripheral");
    private final TileEntity tile;

    private MeterPeripheral(TileEntity tile) { this.tile = tile; }

    static void register() {
        MinecraftForge.EVENT_BUS.addGenericListener(TileEntity.class, MeterPeripheral::attachToInstrument);
    }

    private static void attachToInstrument(AttachCapabilitiesEvent<TileEntity> event) {
        TileEntity tile = event.getObject();
        if (!(tile instanceof ComputerReadings.Source)) return;
        LazyOptional<IPeripheral> instance = LazyOptional.of(() -> new MeterPeripheral(tile));
        event.addCapability(KEY, new ICapabilityProvider() {
            @Override public <T> LazyOptional<T> getCapability(Capability<T> cap, Direction side) {
                return cap == peripheral ? instance.cast() : LazyOptional.empty();
            }
        });
        event.addListener(instance::invalidate);
    }

    @Override public String getType() { return "machinometry"; }

    @LuaFunction(mainThread = true)
    public final Map<String, Object> getReading() {
        World world = tile.getLevel();
        if (world == null || world.isClientSide || tile.isRemoved() || !world.hasChunkAt(tile.getBlockPos())
                || world.getBlockEntity(tile.getBlockPos()) != tile) return Collections.singletonMap("available", false);
        return ComputerReadings.read(tile);
    }

    @LuaFunction(mainThread = true)
    public final boolean isAvailable() { return Boolean.TRUE.equals(getReading().get("available")); }

    @Override public boolean equals(IPeripheral other) {
        return other instanceof MeterPeripheral && ((MeterPeripheral) other).tile == tile;
    }
}
