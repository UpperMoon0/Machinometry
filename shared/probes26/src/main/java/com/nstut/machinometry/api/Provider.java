package com.nstut.machinometry.api;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

/** Called on the logical server. Side points from the loaded target toward the dial. */
@FunctionalInterface
public interface Provider {
    Reading sample(ServerLevel level, BlockPos target, Direction side);
}
