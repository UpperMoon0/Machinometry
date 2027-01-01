package com.nstut.machinometry.api;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Version-specific storage and update tag access. */
abstract class GaugeData extends ProbeData implements OffsetPanel {
    GaugeData(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    abstract void receiveDisplay(int fill, String label);

    @Override void saveConfig(net.minecraft.world.level.storage.ValueOutput tag) {
        if (isOffset()) tag.putString("OffsetMount", mount().save());
    }

    @Override void read(net.minecraft.world.level.storage.ValueInput tag) {
        mount().load(tag.getStringOr("OffsetMount", ""));
        if (level != null && level.isClientSide() && tag.getInt("Fill").isPresent()) {
            receiveDisplay(tag.getIntOr("Fill", -1), tag.getStringOr("GaugeLabel", ""));
        }
    }
}
