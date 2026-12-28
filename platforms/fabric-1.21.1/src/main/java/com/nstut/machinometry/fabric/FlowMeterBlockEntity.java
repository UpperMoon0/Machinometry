package com.nstut.machinometry.fabric;

import com.nstut.machinometry.core.InstrumentKind;
import com.nstut.machinometry.core.RedstoneControl;
import com.nstut.machinometry.core.MeasurementFormatter;
import com.nstut.machinometry.core.RateTracker;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import team.reborn.energy.api.EnergyStorage;

import java.util.Collections;
import java.util.Iterator;

final class FlowMeterBlockEntity extends com.nstut.machinometry.api.InlineMeter implements com.nstut.machinometry.api.ComputerReadings.Source, com.nstut.machinometry.core.RedstoneControl.Target {
    @Override public com.nstut.machinometry.core.RedstoneControl control() { return control; }

    @Override public java.util.Map<String, Object> computerReading() {
        java.util.Map<String, Object> reading = com.nstut.machinometry.api.ComputerReadings.flow(kind(), rateTracker, true, control.window());
        reading.put("outputFace", outputDirection().toString());
        reading.put("inputFace", outputDirection().getOpposite().toString());
        return control.annotate(reading);
    }

    final RedstoneControl control;
    @Override public net.minecraft.nbt.CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) { return displayTag(); }

    private final RateTracker rateTracker = new RateTracker();
    private final Storage<ItemVariant> itemInput = new ItemProxy(true);
    private final Storage<ItemVariant> itemOutput = new ItemProxy(false);
    private final Storage<FluidVariant> fluidInput = new FluidProxy(true);
    private final Storage<FluidVariant> fluidOutput = new FluidProxy(false);
    private final EnergyStorage energyInput = new EnergyProxy(true);
    private final EnergyStorage energyOutput = new EnergyProxy(false);

    FlowMeterBlockEntity(BlockPos pos, BlockState state) {
        super(FabricContent.FLOW_METER_BLOCK_ENTITY, pos, state);
        control = RedstoneControl.flow(kind().name(), true);
    }

    private InstrumentKind kind() { return FabricContent.kindOf(getBlockState().getBlock()); }
    private Direction outputDirection() { return getBlockState().getValue(com.nstut.machinometry.api.ProbeBlock.FACING); }
    private Direction inputDirection() { return outputDirection().getOpposite(); }

    static void serverTick(Level level, BlockPos pos, BlockState state, FlowMeterBlockEntity blockEntity) {
        blockEntity.rateTracker.tick(level.getGameTime());
        if (blockEntity.updateControl(level.getGameTime())) {
            InstrumentOutput.changed(level, blockEntity);
        }
        blockEntity.publishRate(blockEntity.rateTracker, blockEntity.control, blockEntity.kind(), true);
    }

    boolean updateControl(long time) {
        return control.flowSample(rateTracker, time);
    }

    String readout() {
        return MeasurementFormatter.flow(kind(), rateTracker, MeasurementFormatter.fabricUnit(kind()), control.window());
    }

    Storage<ItemVariant> itemStorage(Direction side) {
        if (kind() != InstrumentKind.ITEM_FLOW || side == null) return null;
        if (side == inputDirection()) return itemInput;
        if (side == outputDirection()) return itemOutput;
        return null;
    }

    Storage<FluidVariant> fluidStorage(Direction side) {
        if (kind() != InstrumentKind.FLUID_FLOW || side == null) return null;
        if (side == inputDirection()) return fluidInput;
        if (side == outputDirection()) return fluidOutput;
        return null;
    }

    EnergyStorage energyStorage(Direction side) {
        if (kind() != InstrumentKind.ENERGY_FLOW || side == null) return null;
        if (side == inputDirection()) return energyInput;
        if (side == outputDirection()) return energyOutput;
        return null;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, net.minecraft.core.HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        tag.putLong("TotalTransferred", rateTracker.total());
        tag.putString("RedstoneControl", control.save());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, net.minecraft.core.HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        if (!tag.contains("TotalTransferred") && readDisplay(tag.getString("RateLabel"), tag.getInt("RateColor"))) return;
        rateTracker.restoreTotal(tag.getLong("TotalTransferred"));
        rateTracker.resetRates();
        control.load(tag.getString("RedstoneControl"), 0);
    }

    private void record(long amount) {
        if (amount <= 0) return;
        rateTracker.recordCommitted(amount, level.getGameTime());
        setChanged();
    }

    private void recordOnCommit(TransactionContext transaction, long amount) {
        if (amount <= 0) return;
        pending.updateSnapshots(transaction);
        pendingAmount = amount > Long.MAX_VALUE - pendingAmount ? Long.MAX_VALUE : pendingAmount + amount;
    }

    private long pendingAmount;
    private final net.fabricmc.fabric.api.transfer.v1.transaction.base.SnapshotParticipant<Long> pending =
            new net.fabricmc.fabric.api.transfer.v1.transaction.base.SnapshotParticipant<>() {
                @Override protected Long createSnapshot() { return pendingAmount; }
                @Override protected void readSnapshot(Long snapshot) { pendingAmount = snapshot; }
                @Override protected void onFinalCommit() {
                    long moved = pendingAmount;
                    pendingAmount = 0;
                    record(moved);
                }
            };

    // A sided lookup may return a new wrapper on every call. Bind to the actual
    // endpoint, not wrapper identity. Invalidate retained views on rotation,
    // replacement or unloading before invoking any downstream code.
    private <T> Iterator<StorageView<T>> views(Storage<T> target, boolean input, T blank) {
        if (target == null || level == null || isRemoved()) return Collections.emptyIterator();
        Level world = level;
        Direction facing = outputDirection();
        BlockPos pos = worldPosition.relative(input ? facing : facing.getOpposite());
        if (!world.hasChunkAt(pos)) return Collections.emptyIterator();
        BlockEntity endpoint = world.getBlockEntity(pos);
        BlockState state = world.getBlockState(pos);
        Iterator<StorageView<T>> source = target.iterator();

        return new Iterator<>() {
            private boolean valid() {
                return level == world && !isRemoved() && world.hasChunkAt(worldPosition)
                        && world.hasChunkAt(pos) && outputDirection() == facing
                        && world.getBlockEntity(worldPosition) == FlowMeterBlockEntity.this
                        && world.getBlockEntity(pos) == endpoint
                        && (endpoint == null ? world.getBlockState(pos) == state : !endpoint.isRemoved());
            }

            // Validation itself can trigger an external lookup. Always clear
            // the recursion guard, including when the provider throws.
            private <V> V guarded(V fallback, java.util.function.Supplier<V> callback) {
                if (forwarding) return fallback;
                forwarding = true;
                try {
                    return valid() ? callback.get() : fallback;
                } finally {
                    forwarding = false;
                }
            }

            @Override public boolean hasNext() { return guarded(false, source::hasNext); }

            @Override public StorageView<T> next() {
                StorageView<T> view = guarded(null, source::next);
                if (view == null) throw new java.util.NoSuchElementException();
                return new StorageView<>() {
                    @Override public boolean isResourceBlank() { return guarded(true, view::isResourceBlank); }
                    @Override public T getResource() { return guarded(blank, view::getResource); }
                    @Override public long getAmount() { return guarded(0L, view::getAmount); }
                    @Override public long getCapacity() { return guarded(0L, view::getCapacity); }

                    @Override public long extract(T resource, long maxAmount, TransactionContext transaction) {
                        if (input) return 0;
                        return guarded(0L, () -> {
                            long amount = view.extract(resource, maxAmount, transaction);
                            recordOnCommit(transaction, amount);
                            return amount;
                        });
                    }
                };
            }
        };
    }

    private Storage<ItemVariant> itemTarget(boolean inputSide) {
        if (level == null) return null;
        Direction direction = inputSide ? outputDirection() : inputDirection();
        BlockPos pos = worldPosition.relative(direction);
        if (isRemoved() || !level.hasChunkAt(pos) || level.getBlockEntity(pos) instanceof FlowMeterBlockEntity) return null;
        return ItemStorage.SIDED.find(level, worldPosition.relative(direction), direction.getOpposite());
    }

    private Storage<FluidVariant> fluidTarget(boolean inputSide) {
        if (level == null) return null;
        Direction direction = inputSide ? outputDirection() : inputDirection();
        BlockPos pos = worldPosition.relative(direction);
        if (isRemoved() || !level.hasChunkAt(pos) || level.getBlockEntity(pos) instanceof FlowMeterBlockEntity) return null;
        return FluidStorage.SIDED.find(level, worldPosition.relative(direction), direction.getOpposite());
    }

    private EnergyStorage energyTarget(boolean inputSide) {
        if (level == null) return null;
        Direction direction = inputSide ? outputDirection() : inputDirection();
        BlockPos pos = worldPosition.relative(direction);
        if (isRemoved() || !level.hasChunkAt(pos) || level.getBlockEntity(pos) instanceof FlowMeterBlockEntity) return null;
        return EnergyStorage.SIDED.find(level, worldPosition.relative(direction), direction.getOpposite());
    }

    // Server-thread capability forwarding can re-enter via an intervening pipe.
    private boolean forwarding;

    private final class ItemProxy implements Storage<ItemVariant> {
        private final boolean inputSide;
        private ItemProxy(boolean inputSide) { this.inputSide = inputSide; }

        @Override
        public long insert(ItemVariant resource, long maxAmount, TransactionContext transaction) {
            if (forwarding) return 0;
            forwarding = true;
            try {
                if (!inputSide) return 0;
                Storage<ItemVariant> target = itemTarget(true);
                if (target == null) return 0;
                long moved = target.insert(resource, maxAmount, transaction);
                recordOnCommit(transaction, moved);
                return moved;
            } finally {
                forwarding = false;
            }
        }

        @Override
        public long extract(ItemVariant resource, long maxAmount, TransactionContext transaction) {
            if (forwarding) return 0;
            forwarding = true;
            try {
                if (inputSide) return 0;
                Storage<ItemVariant> target = itemTarget(false);
                if (target == null) return 0;
                long moved = target.extract(resource, maxAmount, transaction);
                recordOnCommit(transaction, moved);
                return moved;
            } finally {
                forwarding = false;
            }
        }

        @Override
        public Iterator<StorageView<ItemVariant>> iterator() {
            if (forwarding) return Collections.emptyIterator();
            forwarding = true;
            try {
                Storage<ItemVariant> target = itemTarget(inputSide);
                return views(target, inputSide, ItemVariant.blank());
            } finally {
                forwarding = false;
            }
        }
    }

    private final class FluidProxy implements Storage<FluidVariant> {
        private final boolean inputSide;
        private FluidProxy(boolean inputSide) { this.inputSide = inputSide; }

        @Override
        public long insert(FluidVariant resource, long maxAmount, TransactionContext transaction) {
            if (forwarding) return 0;
            forwarding = true;
            try {
                if (!inputSide) return 0;
                Storage<FluidVariant> target = fluidTarget(true);
                if (target == null) return 0;
                long moved = target.insert(resource, maxAmount, transaction);
                recordOnCommit(transaction, moved);
                return moved;
            } finally {
                forwarding = false;
            }
        }

        @Override
        public long extract(FluidVariant resource, long maxAmount, TransactionContext transaction) {
            if (forwarding) return 0;
            forwarding = true;
            try {
                if (inputSide) return 0;
                Storage<FluidVariant> target = fluidTarget(false);
                if (target == null) return 0;
                long moved = target.extract(resource, maxAmount, transaction);
                recordOnCommit(transaction, moved);
                return moved;
            } finally {
                forwarding = false;
            }
        }

        @Override
        public Iterator<StorageView<FluidVariant>> iterator() {
            if (forwarding) return Collections.emptyIterator();
            forwarding = true;
            try {
                Storage<FluidVariant> target = fluidTarget(inputSide);
                return views(target, inputSide, FluidVariant.blank());
            } finally {
                forwarding = false;
            }
        }
    }

    private final class EnergyProxy implements EnergyStorage {
        private final boolean inputSide;
        private EnergyProxy(boolean inputSide) { this.inputSide = inputSide; }

        @Override
        public long insert(long maxAmount, TransactionContext transaction) {
            if (forwarding) return 0;
            forwarding = true;
            try {
                if (!inputSide) return 0;
                EnergyStorage target = energyTarget(true);
                if (target == null) return 0;
                long moved = target.insert(maxAmount, transaction);
                recordOnCommit(transaction, moved);
                return moved;
            } finally {
                forwarding = false;
            }
        }

        @Override
        public long extract(long maxAmount, TransactionContext transaction) {
            if (forwarding) return 0;
            forwarding = true;
            try {
                if (inputSide) return 0;
                EnergyStorage target = energyTarget(false);
                if (target == null) return 0;
                long moved = target.extract(maxAmount, transaction);
                recordOnCommit(transaction, moved);
                return moved;
            } finally {
                forwarding = false;
            }
        }

        @Override public long getAmount() {
            if (forwarding) return 0;
            forwarding = true;
            try {
                EnergyStorage target = energyTarget(inputSide); return target == null ? 0 : target.getAmount();
            } finally {
                forwarding = false;
            }
        }
        @Override public long getCapacity() {
            if (forwarding) return 0;
            forwarding = true;
            try {
                EnergyStorage target = energyTarget(inputSide); return target == null ? 0 : target.getCapacity();
            } finally {
                forwarding = false;
            }
        }
        @Override public boolean supportsInsertion() {
            if (forwarding) return false;
            forwarding = true;
            try {
                EnergyStorage target = energyTarget(true); return inputSide && target != null && target.supportsInsertion();
            } finally {
                forwarding = false;
            }
        }
        @Override public boolean supportsExtraction() {
            if (forwarding) return false;
            forwarding = true;
            try {
                EnergyStorage target = energyTarget(false); return !inputSide && target != null && target.supportsExtraction();
            } finally {
                forwarding = false;
            }
        }
    }
}
