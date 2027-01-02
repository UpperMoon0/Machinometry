package com.nstut.machinometry.api;

import com.nstut.machinometry.core.GaugeReading;
import com.nstut.machinometry.core.MountSelection;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Visual state for the original three gauges. The server keeps native amounts. */
public abstract class StorageGauge extends GaugeData implements ReadingPanel.Source {
    private final MountSelection mount = new MountSelection();
    @Override public MountSelection mount() { return mount; }

    /** Check only for the handler. Previewing a port must never enumerate its contents. */
    protected abstract boolean supportsPort(BlockPos target, net.minecraft.core.Direction face);

    private final History history = new History(60);
    private String measurement = "";
    private java.lang.ref.WeakReference<Object> previousHost = new java.lang.ref.WeakReference<>(null);

    protected final void observe(com.nstut.machinometry.core.InstrumentKind kind, GaugeReading next) {
        if (measurement.isEmpty()) measurement = "machinometry:" + kind.id();
        BlockPos target = samplePosition(getBlockPos().relative(getBlockState().getValue(ProbeBlock.FACING).getOpposite()));
        Object host = next.available() && level.hasChunkAt(target) ? level.getBlockEntity(target) : null;
        if (host != previousHost.get()) {
            history.add(Reading.unavailable());
            previousHost = new java.lang.ref.WeakReference<>(host);
        }
        history.add(next.available() ? Reading.of(next.amount(), next.capacity()) : Reading.unavailable(), sampleTick, 5);
        if (faceText.pinned && next.equals(reading)) publishGauge(next);
    }

    @Override public final String readingId() {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(getBlockState().getBlock()).toString();
    }
    @Override public final boolean pinned() { return faceText.pinned; }
    @Override public final String statistics() { return history.statistics(gaugeUnit()); }
    @Override public final String chart() { return history.chart(readingId(), gaugeUnit()); }
    @Override public final void selectReading(String id, boolean pin) {
        if (!readingId().equals(id)) return;
        faceText.pinned = pin;
        faceText.next = Long.MIN_VALUE;
        publishGauge(reading);
    }

    @Override public final String inspection() { return history.inspection(measurement, gaugeUnit()); }

    protected final java.util.Map<String, Object> diagnostics(java.util.Map<String, Object> out) {
        return ComputerReadings.diagnostic(out, history);
    }

    protected GaugeReading reading = GaugeReading.unavailable();
    protected int sampleDelay;
    protected boolean targetLoaded;
    protected long sampleTick = Long.MIN_VALUE;

    @Override public void mountChanged() {
        history.add(Reading.unavailable());
        reading = GaugeReading.unavailable();
        sampleDelay = 0;
        targetLoaded = false;
        sampleTick = Long.MIN_VALUE;
        publishGauge(reading);
    }

    private GaugeDisplay display = GaugeDisplay.EMPTY;
    // Subclasses built against 0.1.0 supplied only the fill fraction.
    protected String gaugeUnit() { return ""; }
    public final String legend() { return display.legend(); }

    private float previous = -1;
    private long changedAt;

    protected StorageGauge(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    protected final void publishGauge(GaugeReading reading) {
        GaugeDisplay next = GaugeDisplay.of(reading, gaugeUnit());
        if (faceText.pinned || !faceText.text.isEmpty()) {
            faceText.refresh(history, measurement, gaugeUnit(), sampleTick);
            if (next.fill() >= 0 && !faceText.text.isEmpty()) next = new GaugeDisplay(next.fill(), faceText.text);
        }
        if (display.equals(next)) return;
        display = next;
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }

    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override CompoundTag sync() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Fill", display.fill());
        tag.putString("GaugeLabel", display.legend());
        return tag;
    }

    @Override final void receiveDisplay(int fill, String label) {
        if (fill != display.fill()) {
            previous = needle(0);
            changedAt = level.getGameTime();
        }
        display = fill < 0 ? GaugeDisplay.EMPTY : new GaugeDisplay(fill, label);
    }

    float needle(float partial) {
        int fill = display.fill();
        if (fill < 0) return -1;
        float target = fill / 4096f;
        if (previous < 0) return target;
        float t = Math.max(0, Math.min(1, (level.getGameTime() - changedAt + partial) / 5f));
        return previous + (target - previous) * t * t * (3 - 2 * t);
    }
}
