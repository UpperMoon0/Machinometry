package com.nstut.machinometry.forge;

import li.cil.oc.api.Driver;
import li.cil.oc.api.Network;
import li.cil.oc.api.driver.DriverBlock;
import li.cil.oc.api.driver.NamedBlock;
import li.cil.oc.api.machine.Arguments;
import li.cil.oc.api.machine.Callback;
import li.cil.oc.api.machine.Context;
import li.cil.oc.api.network.ManagedEnvironment;
import li.cil.oc.api.network.Visibility;
import li.cil.oc.api.prefab.AbstractManagedEnvironment;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** An adjacent OpenComputers Adapter owns the component's node and lifetime. */
public final class MeterDriver implements DriverBlock {
    static void register() { Driver.add(new MeterDriver()); }

    @Override public boolean worksWith(World world, BlockPos pos, EnumFacing side) {
        return MeterSnapshot.find(world, pos) != null;
    }

    @Override public ManagedEnvironment createEnvironment(World world, BlockPos pos, EnumFacing side) {
        TileEntity tile = MeterSnapshot.find(world, pos);
        return tile == null ? null : new Component(tile);
    }

    public static final class Component extends AbstractManagedEnvironment implements NamedBlock {
        private final TileEntity tile;

        private Component(TileEntity tile) {
            this.tile = tile;
            setNode(Network.newNode(this, Visibility.Network).withComponent(preferredName()).create());
        }

        @Override public String preferredName() { return "machinometry"; }
        @Override public int priority() { return 0; }

        @Callback(direct = false, doc = "function():table -- Read the latest instrument sample.")
        public Object[] getReading(Context context, Arguments args) {
            return new Object[]{MeterSnapshot.read(tile)};
        }

        @Callback(direct = false, doc = "function():boolean -- Whether the sample is available.")
        public Object[] isAvailable(Context context, Arguments args) {
            return new Object[]{MeterSnapshot.read(tile).get("available")};
        }
    }
}
