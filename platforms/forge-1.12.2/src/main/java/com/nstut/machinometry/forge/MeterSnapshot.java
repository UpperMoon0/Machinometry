package com.nstut.machinometry.forge;

import com.nstut.machinometry.api.ComputerReadings;
import java.util.Collections;
import java.util.Map;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

final class MeterSnapshot {
    private MeterSnapshot() {}

    static TileEntity find(World world, BlockPos pos) {
        if (world == null || world.isRemote || !world.isBlockLoaded(pos)) return null;
        TileEntity tile = world.getTileEntity(pos);
        return tile instanceof ComputerReadings.Source && !tile.isInvalid() ? tile : null;
    }

    static Map<String, Object> read(TileEntity tile) {
        // A queued call can outlive the adapter or the block it was attached to.
        if (find(tile.getWorld(), tile.getPos()) != tile) return Collections.singletonMap("available", false);
        return ComputerReadings.read(tile);
    }
}
