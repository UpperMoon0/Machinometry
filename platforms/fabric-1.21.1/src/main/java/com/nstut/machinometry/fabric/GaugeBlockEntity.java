package com.nstut.machinometry.fabric;

import com.nstut.machinometry.core.GaugeReading;
import com.nstut.machinometry.core.InstrumentKind;
import com.nstut.machinometry.core.RedstoneControl;
import com.nstut.machinometry.core.MeasurementFormatter;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import team.reborn.energy.api.EnergyStorage;

final class GaugeBlockEntity extends com.nstut.machinometry.api.StorageGauge implements com.nstut.machinometry.api.ComputerReadings.Source, com.nstut.machinometry.core.RedstoneControl.Target {
    @Override public com.nstut.machinometry.core.RedstoneControl control() { return control; }

    @Override public java.util.Map<String, Object> computerReading() {
        return control.annotate(com.nstut.machinometry.api.ComputerReadings.storage(kind(), MeasurementFormatter.fabricUnit(kind()),
            reading.available(), reading.amount(), reading.capacity(), control.signal(), sampleTick, targetLoaded));
    }

    final RedstoneControl control = RedstoneControl.gauge();
    private GaugeReading reading = GaugeReading.unavailable();
    private int sampleDelay;
    private boolean targetLoaded;
    private long sampleTick = Long.MIN_VALUE;

    GaugeBlockEntity(BlockPos pos, BlockState state) {
        super(FabricContent.GAUGE_BLOCK_ENTITY, pos, state);
    }

    GaugeReading reading() { return reading; }

    private InstrumentKind kind() { return FabricContent.kindOf(getBlockState().getBlock()); }
    private Direction targetDirection() { return getBlockState().getValue(com.nstut.machinometry.api.ProbeBlock.FACING).getOpposite(); }
    private Direction targetSide() { return sampleSide(targetDirection().getOpposite()); }

    static void serverTick(Level level, BlockPos pos, BlockState state, GaugeBlockEntity blockEntity) {
        if (blockEntity.sampleDelay++ % 5 == 0) {
            GaugeReading next = blockEntity.sample();
            blockEntity.sampleTick = level.getGameTime();
            if (!next.equals(blockEntity.reading)) {
                blockEntity.reading = next;
                blockEntity.publishGauge(next);
            }
        }
        // Expire pulses at tick resolution without polling the target more often.
        if (blockEntity.updateControl(level.getGameTime())) {
            InstrumentOutput.changed(level, blockEntity);
        }
    }

    boolean updateControl(long time) {
        return control.sample(reading.amount(), reading.capacity(), reading.available(), time);
    }

    @Override
    protected void saveAdditional(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        tag.putString("RedstoneControl", control.save());
    }

    @Override
    public void loadAdditional(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        control.load(tag.getString("RedstoneControl"), 0);
    }

    String readout() {
        return MeasurementFormatter.gauge(kind(), reading, MeasurementFormatter.fabricUnit(kind()));
    }

    @Override protected boolean supportsPort(BlockPos target, Direction face) {
        return switch (kind()) {
            case INVENTORY_GAUGE -> ItemStorage.SIDED.find(level, target, face) != null;
            case TANK_GAUGE -> FluidStorage.SIDED.find(level, target, face) != null;
            case ENERGY_GAUGE -> EnergyStorage.SIDED.find(level, target, face) != null;
            default -> false;
        };
    }

    private GaugeReading sample() {
        if (level == null) return GaugeReading.unavailable();
        BlockPos targetPos = samplePosition(worldPosition.relative(targetDirection()));
        targetLoaded = level.hasChunkAt(targetPos);
        if (!canSample(targetPos)) return GaugeReading.unavailable();
        return switch (kind()) {
            case INVENTORY_GAUGE -> reading(ItemStorage.SIDED.find(level, targetPos, targetSide()));
            case TANK_GAUGE -> reading(FluidStorage.SIDED.find(level, targetPos, targetSide()));
            case ENERGY_GAUGE -> {
                EnergyStorage storage = EnergyStorage.SIDED.find(level, targetPos, targetSide());
                yield storage == null ? GaugeReading.unavailable()
                        : new GaugeReading(storage.getAmount(), storage.getCapacity(), true);
            }
            default -> GaugeReading.unavailable();
        };
    }

    private static <T> GaugeReading reading(Storage<T> storage) {
        if (storage == null) return GaugeReading.unavailable();
        ViewTotals totals = new ViewTotals();
        for (StorageView<T> view : storage) {
            if (!totals.add(view.getAmount(), view.getCapacity())) return GaugeReading.unavailable();
        }
        return totals.reading();
    }
}
