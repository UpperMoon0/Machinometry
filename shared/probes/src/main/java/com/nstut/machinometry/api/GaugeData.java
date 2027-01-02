package com.nstut.machinometry.api;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Version-specific storage and update tag access. */
abstract class GaugeData extends ProbeData implements OffsetPanel {
    GaugeData(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    final History.Face faceText = new History.Face();
    abstract void receiveDisplay(int fill, String label);

    @Override void saveConfig(CompoundTag tag) {
        if (faceText.pinned) tag.putString("PinnedMetric", "1");
        if (isOffset()) tag.putString("OffsetMount", mount().save());
    }

    @Override void read(CompoundTag tag) {
        faceText.pinned = "1".equals(tag.getString("PinnedMetric"));
        mount().load(tag.getString("OffsetMount"));
        if (level != null && level.isClientSide && tag.contains("Fill")) {
            receiveDisplay(tag.getInt("Fill"), tag.getString("GaugeLabel"));
        }
    }
}
