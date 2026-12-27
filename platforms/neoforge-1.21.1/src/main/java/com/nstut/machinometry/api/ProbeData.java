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

    @Override public CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) { return sync(); }

    @Override protected void saveAdditional(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        saveConfig(tag);
    }

    @Override public void loadAdditional(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        read(tag);
    }
}
