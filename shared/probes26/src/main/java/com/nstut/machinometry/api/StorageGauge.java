package com.nstut.machinometry.api;

import com.nstut.machinometry.core.GaugeReading;
import com.nstut.machinometry.core.MountSelection;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Visual state for the original three gauges. The server keeps native amounts. */
public abstract class StorageGauge extends ProbeData implements OffsetPanel {
    private final MountSelection mount = new MountSelection();
    @Override public MountSelection mount() { return mount; }

    /** Check only for the handler. Previewing a port must never enumerate its contents. */
    protected abstract boolean supportsPort(BlockPos target, net.minecraft.core.Direction face);

    protected GaugeReading reading = GaugeReading.unavailable();
    protected int sampleDelay;
    protected boolean targetLoaded;
    protected long sampleTick = Long.MIN_VALUE;

    @Override public void mountChanged() {
        reading = GaugeReading.unavailable();
        sampleDelay = 0;
        targetLoaded = false;
        sampleTick = Long.MIN_VALUE;
        publishGauge(reading);
    }

    private int fill = -1;
    private float previous = -1;
    private long changedAt;

    protected StorageGauge(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    protected final void publishGauge(GaugeReading reading) {
        int next = reading.available() && reading.capacity() > 0
                ? (int) Math.round(4096 * reading.fillFraction()) : -1;
        if (fill == next) return;
        fill = next;
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }

    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override CompoundTag sync() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Fill", fill);
        return tag;
    }

    @Override void saveConfig(net.minecraft.world.level.storage.ValueOutput tag) {
        if (isOffset()) tag.putString("OffsetMount", mount.save());
    }

    @Override void read(net.minecraft.world.level.storage.ValueInput tag) {
        mount.load(tag.getStringOr("OffsetMount", ""));
        if (level != null && level.isClientSide() && tag.getInt("Fill").isPresent()) {
            previous = needle(0);
            changedAt = level.getGameTime();
            fill = tag.getIntOr("Fill", -1);
        }
    }

    float needle(float partial) {
        if (fill < 0) return -1;
        float target = fill / 4096f;
        if (previous < 0) return target;
        float t = Math.max(0, Math.min(1, (level.getGameTime() - changedAt + partial) / 5f));
        return previous + (target - previous) * t * t * (3 - 2 * t);
    }
}
