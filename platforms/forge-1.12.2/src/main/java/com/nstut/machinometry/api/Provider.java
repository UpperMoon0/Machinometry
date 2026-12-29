package com.nstut.machinometry.api;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.WorldServer;

/** Called on the logical server. Side points from the loaded target toward the dial. */
@FunctionalInterface
public interface Provider {
    Reading sample(WorldServer world, BlockPos target, EnumFacing side);
}
