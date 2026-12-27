package com.nstut.machinometry.api;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

abstract class ProbeData extends BlockEntity {
    ProbeData(BlockPos pos, BlockState state) { super(ProbeTypes.type, pos, state); }
    ProbeData(net.minecraft.world.level.block.entity.BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }
    abstract CompoundTag sync();
    abstract void read(CompoundTag tag);
    abstract void saveConfig(CompoundTag tag);

    @Override public CompoundTag getUpdateTag() { return sync(); }

    @Override protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        saveConfig(tag);
    }

    @Override public void load(CompoundTag tag) {
        super.load(tag);
        read(tag);
    }
}
