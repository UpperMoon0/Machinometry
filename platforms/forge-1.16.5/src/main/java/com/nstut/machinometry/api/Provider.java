package com.nstut.machinometry.api;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.Direction;
import net.minecraft.world.server.ServerWorld;

/** Called on the logical server. Side points from the loaded target toward the dial. */
@FunctionalInterface
public interface Provider {
    Reading sample(ServerWorld level, BlockPos target, Direction side);
}
