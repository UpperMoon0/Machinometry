package com.nstut.machinometry.forge;

import com.nstut.machinometry.api.*;
import com.nstut.machinometry.core.InstrumentKind;
import com.nstut.machinometry.core.RateTracker;
import com.nstut.machinometry.core.RedstoneControl;
import java.math.BigDecimal;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.item.*;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.state.DirectionProperty;
import net.minecraft.state.properties.BlockStateProperties;
import net.minecraft.tileentity.*;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.shapes.ISelectionContext;
import net.minecraft.util.math.shapes.VoxelShape;
import net.minecraft.util.text.*;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.CapabilityEnergy;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.CapabilityFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fml.RegistryObject;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

@Mod("machinometry")
public final class MachinometryForge {
    private static RegistryObject<Item> CONFIGURATOR;
    public static final RegistryObject<TileEntityType<ProbeBlockEntity>> TYPE;
    public static final RegistryObject<TileEntityType<FlowMeterBlockEntity>> FLOW;
    private static final DeferredRegister<TileEntityType<?>> TYPES =
            DeferredRegister.create(ForgeRegistries.TILE_ENTITIES, "machinometry");
    static {
        TYPE = TYPES.register("probe", () -> TileEntityType.Builder.of(ProbeBlockEntity::new,
                ProbeBlock.BLOCKS.stream().filter(block -> !isFlow(block)).toArray(Block[]::new)).build(null));
        FLOW = TYPES.register("flow_meter", () -> TileEntityType.Builder.of(FlowMeterBlockEntity::new,
                ProbeBlock.BLOCKS.stream().filter(MachinometryForge::isFlow).toArray(Block[]::new)).build(null));
    }

    private static boolean isFlow(Block block) {
        return block instanceof Meter && ((Meter) block).kind.isFlowMeter();
    }

    private static final ItemGroup INSTRUMENTS = new ItemGroup("machinometry") {
        @Override public ItemStack makeIcon() {
            return new ItemStack(ProbeBlock.BLOCKS.stream().filter(MachinometryForge::isFlow)
                    .findFirst().orElseThrow(IllegalStateException::new));
        }

        @Override public void fillItemList(net.minecraft.util.NonNullList<ItemStack> items) {
            items.add(new ItemStack(CONFIGURATOR.get()));
            ProbeBlock.BLOCKS.stream().filter(block -> block instanceof Meter)
                    .map(ItemStack::new).forEach(items::add);
            ProbeBlock.BLOCKS.stream().filter(block -> block instanceof ProbeBlock && !(block instanceof Meter)
                    && ((ProbeBlock) block).primaryMode())
                    .sorted(java.util.Comparator.comparing(block -> block.getRegistryName().toString()))
                    .map(ItemStack::new).filter(stack -> !stack.isEmpty()).forEach(items::add);
        }
    };

    public MachinometryForge() {
        if (net.minecraftforge.fml.ModList.get().isLoaded("computercraft")) MeterPeripheral.register();
        DeferredRegister<Block> blocks = DeferredRegister.create(ForgeRegistries.BLOCKS, "machinometry");
        DeferredRegister<Item> items = DeferredRegister.create(ForgeRegistries.ITEMS, "machinometry");
        CONFIGURATOR = items.register("gauge_configurator", GaugeConfigurator::new);
        for (InstrumentKind kind : InstrumentKind.values()) {
            RegistryObject<Meter> block = blocks.register(kind.id(), () -> new Meter(kind));
            items.register(kind.id(), () -> new BlockItem(block.get(), new Item.Properties().tab(ItemGroup.TAB_REDSTONE)));
        }
        blocks.register(FMLJavaModLoadingContext.get().getModEventBus());
        items.register(FMLJavaModLoadingContext.get().getModEventBus());
        TYPES.register(FMLJavaModLoadingContext.get().getModEventBus());
    }

    private static Instrument dial(InstrumentKind kind) {
        String unit = kind.unit() == InstrumentKind.Unit.ITEM ? "items"
                : kind.unit() == InstrumentKind.Unit.FLUID ? "mB" : "FE";
        return new Instrument("machinometry:" + kind.id(), unit + (kind.isFlowMeter() ? "/s" : ""),
                BigDecimal.valueOf(kind.unit() == InstrumentKind.Unit.ITEM ? 64 : 1000));
    }

    private static class Meter extends ProbeBlock {
        @Override public boolean acceptsTarget(ServerWorld level, BlockPos pos, Direction side) {
            TileEntity target = level.getBlockEntity(pos);
            if (target == null) return false;
            switch (kind) {
                case INVENTORY_GAUGE: return target.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, side).isPresent();
                case TANK_GAUGE: return com.nstut.machinometry.api.TankAdapters.supports(level, target,
                        () -> target.getCapability(CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY, side).isPresent());
                case ENERGY_GAUGE: return target.getCapability(CapabilityEnergy.ENERGY, side).isPresent();
                default: return false;
            }
        }

        final InstrumentKind kind;
        Meter(InstrumentKind kind) {
            super(dial(kind), (level, target, side) -> gauge(kind, level, target, side), kind.isFlowMeter() ? 1 : 5);
            this.kind = kind;
        }
        @Override public DirectionProperty facing() { return BlockStateProperties.FACING; }
        @Override public BlockState getStateForPlacement(BlockItemUseContext context) {
            return defaultBlockState().setValue(facing(), context.getClickedFace());
        }
        @Override public TileEntity createTileEntity(BlockState state, IBlockReader world) {
            return kind.isFlowMeter() ? new FlowMeterBlockEntity() : super.createTileEntity(state, world);
        }
    }

    private static Reading gauge(InstrumentKind kind, ServerWorld level, BlockPos pos, Direction side) {
        TileEntity target = level.getBlockEntity(pos);
        if (target == null || target.isRemoved()) return Reading.unavailable();
        switch (kind) {
            case INVENTORY_GAUGE:
                return target.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, side).map(handler -> {
                    long amount = 0, capacity = 0;
                    for (int i = 0; i < handler.getSlots(); i++) {
                        amount += handler.getStackInSlot(i).getCount();
                        capacity += handler.getSlotLimit(i);
                    }
                    return Reading.of(amount, capacity);
                }).orElse(Reading.unavailable());
            case TANK_GAUGE:
                Reading adapted = com.nstut.machinometry.api.TankAdapters.read(level, target);
                if (adapted != null) return adapted;
                return target.getCapability(CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY, side).map(handler -> {
                    long amount = 0, capacity = 0;
                    for (int i = 0; i < handler.getTanks(); i++) {
                        amount += handler.getFluidInTank(i).getAmount();
                        capacity += handler.getTankCapacity(i);
                    }
                    return Reading.of(amount, capacity);
                }).orElse(Reading.unavailable());
            case ENERGY_GAUGE:
                return target.getCapability(CapabilityEnergy.ENERGY, side).map(handler ->
                        Reading.of(handler.getEnergyStored(), handler.getMaxEnergyStored())).orElse(Reading.unavailable());
            default: return Reading.unavailable();
        }
    }

    public static final class FlowMeterBlockEntity extends ProbeBlockEntity implements com.nstut.machinometry.api.ComputerReadings.Source {
        @Override public java.util.Map<String, Object> computerReading() {
            java.util.Map<String, Object> reading = com.nstut.machinometry.api.ComputerReadings.flow(kind(), rateTracker, false, control.window());
            reading.put("outputFace", outputDirection().toString());
            reading.put("inputFace", outputDirection().getOpposite().toString());
            return control.annotate(reading);
        }

        private final RateTracker rateTracker = new RateTracker();
        private boolean scaleResolved;

        @Override protected RedstoneControl createControl() {
            // Legacy tile construction happens before the world is attached.
            return RedstoneControl.flow("", false);
        }

        @Override protected boolean sampleOutput(long gameTime, boolean newSample) {
            if (!scaleResolved) {
                control.flowKind(kind().name(), false);
                scaleResolved = true;
            }
            return control.flowSample(rateTracker, gameTime);
        }
        private final IItemHandler itemInput = new ItemProxy(true);
        private final IItemHandler itemOutput = new ItemProxy(false);
        private final IFluidHandler fluidInput = new FluidProxy(true);
        private final IFluidHandler fluidOutput = new FluidProxy(false);
        private final IEnergyStorage energyInput = new EnergyProxy(true);
        private final IEnergyStorage energyOutput = new EnergyProxy(false);
        private LazyOptional<IItemHandler> itemInputCap = LazyOptional.of(() -> itemInput);
        private LazyOptional<IItemHandler> itemOutputCap = LazyOptional.of(() -> itemOutput);
        private LazyOptional<IFluidHandler> fluidInputCap = LazyOptional.of(() -> fluidInput);
        private LazyOptional<IFluidHandler> fluidOutputCap = LazyOptional.of(() -> fluidOutput);
        private LazyOptional<IEnergyStorage> energyInputCap = LazyOptional.of(() -> energyInput);
        private LazyOptional<IEnergyStorage> energyOutputCap = LazyOptional.of(() -> energyOutput);


        public FlowMeterBlockEntity() { super(FLOW.get()); }
        private InstrumentKind kind() { return ((Meter) getBlockState().getBlock()).kind; }
        private Direction outputDirection() { return getBlockState().getValue(BlockStateProperties.FACING); }
        private Direction inputDirection() { return outputDirection().getOpposite(); }

        private void record(long amount) {
            if (amount <= 0) return;
            rateTracker.recordCommitted(amount, level.getGameTime());
            setChanged();
        }

        @Override public void tick() {
            if (level != null && !level.isClientSide) rateTracker.tick(level.getGameTime());
            super.tick();
        }

        @Override protected Reading sample(ProbeBlock block, ServerWorld server, BlockPos pos, Direction side) {
            int ticks = control.window();
            return rateTracker.ready(ticks) ? Reading.of(rateTracker.reading(ticks)) : Reading.warmingUp();
        }

        @Override public ITextComponent display() {
            String unit = kind().unit() == InstrumentKind.Unit.ITEM ? "items"
                    : kind().unit() == InstrumentKind.Unit.FLUID ? "mB" : "FE";
            return new TranslationTextComponent("machinometry.legacy_flow", super.display(),
                    rateTracker.tenSecondRate(), rateTracker.total())
                    .append(" | " + rateTracker.lastTick() + " " + unit + "/t");
        }

        @Override public CompoundNBT save(CompoundNBT tag) {
            tag.putLong("TotalTransferred", rateTracker.total());
            return super.save(tag);
        }

        @Override public void load(BlockState state, CompoundNBT tag) {
            super.load(state, tag);
            rateTracker.restoreTotal(tag.getLong("TotalTransferred"));
            rateTracker.resetRates();
        }

        @Override protected void reviveCaps() {
            super.reviveCaps();
            itemInputCap = LazyOptional.of(() -> itemInput);
            itemOutputCap = LazyOptional.of(() -> itemOutput);
            fluidInputCap = LazyOptional.of(() -> fluidInput);
            fluidOutputCap = LazyOptional.of(() -> fluidOutput);
            energyInputCap = LazyOptional.of(() -> energyInput);
            energyOutputCap = LazyOptional.of(() -> energyOutput);
        }

        @Override
        public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
            if (side != null) {
                boolean input = side == inputDirection();
                boolean output = side == outputDirection();
                InstrumentKind kind = kind();
                if (kind == InstrumentKind.ITEM_FLOW && capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY) {
                    if (input) return itemInputCap.cast();
                    if (output) return itemOutputCap.cast();
                }
                if (kind == InstrumentKind.FLUID_FLOW && capability == CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY) {
                    if (input) return fluidInputCap.cast();
                    if (output) return fluidOutputCap.cast();
                }
                if (kind == InstrumentKind.ENERGY_FLOW && capability == CapabilityEnergy.ENERGY) {
                    if (input) return energyInputCap.cast();
                    if (output) return energyOutputCap.cast();
                }
            }
            return super.getCapability(capability, side);
        }

        @Override
        public void invalidateCaps() {
            super.invalidateCaps();
            itemInputCap.invalidate(); itemOutputCap.invalidate();
            fluidInputCap.invalidate(); fluidOutputCap.invalidate();
            energyInputCap.invalidate(); energyOutputCap.invalidate();
        }

        private <T> T neighbor(Capability<T> capability, Direction direction) {
            BlockPos adjacent = worldPosition.relative(direction);
            if (level == null || isRemoved() || !level.hasChunkAt(adjacent)) return null;
            TileEntity blockEntity = level.getBlockEntity(adjacent);
            if (blockEntity == null || blockEntity instanceof FlowMeterBlockEntity) return null;
            return blockEntity.getCapability(capability, direction.getOpposite()).orElse(null);
        }

        // Server-thread capability forwarding can re-enter via an intervening pipe.
        private boolean forwarding;

        private final class ItemProxy implements IItemHandler {
            private final boolean inputSide;
            private ItemProxy(boolean inputSide) { this.inputSide = inputSide; }
            private IItemHandler target() { return neighbor(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, inputSide ? outputDirection() : inputDirection()); }
            @Override public int getSlots() {
                if (forwarding) return 0;
                forwarding = true;
                try {
                    IItemHandler h = target(); return h == null ? 0 : h.getSlots();
                } finally {
                    forwarding = false;
                }
            }
            @Override public ItemStack getStackInSlot(int slot) {
                if (forwarding) return ItemStack.EMPTY;
                forwarding = true;
                try {
                    IItemHandler h = target(); return h == null || slot < 0 || slot >= h.getSlots() ? ItemStack.EMPTY : h.getStackInSlot(slot);
                } finally {
                    forwarding = false;
                }
            }
            @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                if (forwarding) return stack;
                forwarding = true;
                try {
                    if (!inputSide) return stack;
                    IItemHandler h = target();
                    if (h == null || slot < 0 || slot >= h.getSlots()) return stack;
                    ItemStack remainder = h.insertItem(slot, stack, simulate);
                    if (!simulate) record(stack.getCount() - remainder.getCount());
                    return remainder;
                } finally {
                    forwarding = false;
                }
            }
            @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
                if (forwarding) return ItemStack.EMPTY;
                forwarding = true;
                try {
                    if (inputSide) return ItemStack.EMPTY;
                    IItemHandler h = target();
                    if (h == null || slot < 0 || slot >= h.getSlots()) return ItemStack.EMPTY;
                    ItemStack extracted = h.extractItem(slot, amount, simulate);
                    if (!simulate) record(extracted.getCount());
                    return extracted;
                } finally {
                    forwarding = false;
                }
            }
            @Override public int getSlotLimit(int slot) {
                if (forwarding) return 0;
                forwarding = true;
                try {
                    IItemHandler h = target(); return h == null || slot < 0 || slot >= h.getSlots() ? 0 : h.getSlotLimit(slot);
                } finally {
                    forwarding = false;
                }
            }
            @Override public boolean isItemValid(int slot, ItemStack stack) {
                if (forwarding) return false;
                forwarding = true;
                try {
                    IItemHandler h = target(); return inputSide && h != null && slot >= 0 && slot < h.getSlots() && h.isItemValid(slot, stack);
                } finally {
                    forwarding = false;
                }
            }
        }

        private final class FluidProxy implements IFluidHandler {
            private final boolean inputSide;
            private FluidProxy(boolean inputSide) { this.inputSide = inputSide; }
            private IFluidHandler target() { return neighbor(CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY, inputSide ? outputDirection() : inputDirection()); }
            @Override public int getTanks() {
                if (forwarding) return 0;
                forwarding = true;
                try {
                    IFluidHandler h = target(); return h == null ? 0 : h.getTanks();
                } finally {
                    forwarding = false;
                }
            }
            @Override public FluidStack getFluidInTank(int tank) {
                if (forwarding) return FluidStack.EMPTY;
                forwarding = true;
                try {
                    IFluidHandler h = target(); return h == null || tank < 0 || tank >= h.getTanks() ? FluidStack.EMPTY : h.getFluidInTank(tank);
                } finally {
                    forwarding = false;
                }
            }
            @Override public int getTankCapacity(int tank) {
                if (forwarding) return 0;
                forwarding = true;
                try {
                    IFluidHandler h = target(); return h == null || tank < 0 || tank >= h.getTanks() ? 0 : h.getTankCapacity(tank);
                } finally {
                    forwarding = false;
                }
            }
            @Override public boolean isFluidValid(int tank, FluidStack stack) {
                if (forwarding) return false;
                forwarding = true;
                try {
                    IFluidHandler h = target(); return inputSide && h != null && tank >= 0 && tank < h.getTanks() && h.isFluidValid(tank, stack);
                } finally {
                    forwarding = false;
                }
            }
            @Override public int fill(FluidStack resource, FluidAction action) {
                if (forwarding) return 0;
                forwarding = true;
                try {
                    if (!inputSide) return 0;
                    IFluidHandler h = target(); if (h == null) return 0;
                    int moved = h.fill(resource, action); if (action.execute()) record(moved); return moved;
                } finally {
                    forwarding = false;
                }
            }
            @Override public FluidStack drain(FluidStack resource, FluidAction action) {
                if (forwarding) return FluidStack.EMPTY;
                forwarding = true;
                try {
                    if (inputSide) return FluidStack.EMPTY;
                    IFluidHandler h = target(); if (h == null) return FluidStack.EMPTY;
                    FluidStack moved = h.drain(resource, action); if (action.execute()) record(moved.getAmount()); return moved;
                } finally {
                    forwarding = false;
                }
            }
            @Override public FluidStack drain(int maxDrain, FluidAction action) {
                if (forwarding) return FluidStack.EMPTY;
                forwarding = true;
                try {
                    if (inputSide) return FluidStack.EMPTY;
                    IFluidHandler h = target(); if (h == null) return FluidStack.EMPTY;
                    FluidStack moved = h.drain(maxDrain, action); if (action.execute()) record(moved.getAmount()); return moved;
                } finally {
                    forwarding = false;
                }
            }
        }

        private final class EnergyProxy implements IEnergyStorage {
            private final boolean inputSide;
            private EnergyProxy(boolean inputSide) { this.inputSide = inputSide; }
            private IEnergyStorage target() { return neighbor(CapabilityEnergy.ENERGY, inputSide ? outputDirection() : inputDirection()); }
            @Override public int receiveEnergy(int maxReceive, boolean simulate) {
                if (forwarding) return 0;
                forwarding = true;
                try {
                    if (!inputSide) return 0;
                    IEnergyStorage h = target(); if (h == null) return 0;
                    int moved = h.receiveEnergy(maxReceive, simulate); if (!simulate) record(moved); return moved;
                } finally {
                    forwarding = false;
                }
            }
            @Override public int extractEnergy(int maxExtract, boolean simulate) {
                if (forwarding) return 0;
                forwarding = true;
                try {
                    if (inputSide) return 0;
                    IEnergyStorage h = target(); if (h == null) return 0;
                    int moved = h.extractEnergy(maxExtract, simulate); if (!simulate) record(moved); return moved;
                } finally {
                    forwarding = false;
                }
            }
            @Override public int getEnergyStored() {
                if (forwarding) return 0;
                forwarding = true;
                try {
                    IEnergyStorage h = target(); return h == null ? 0 : h.getEnergyStored();
                } finally {
                    forwarding = false;
                }
            }
            @Override public int getMaxEnergyStored() {
                if (forwarding) return 0;
                forwarding = true;
                try {
                    IEnergyStorage h = target(); return h == null ? 0 : h.getMaxEnergyStored();
                } finally {
                    forwarding = false;
                }
            }
            @Override public boolean canExtract() {
                if (forwarding) return false;
                forwarding = true;
                try {
                    IEnergyStorage h = target(); return !inputSide && h != null && h.canExtract();
                } finally {
                    forwarding = false;
                }
            }
            @Override public boolean canReceive() {
                if (forwarding) return false;
                forwarding = true;
                try {
                    IEnergyStorage h = target(); return inputSide && h != null && h.canReceive();
                } finally {
                    forwarding = false;
                }
            }
        }
    }

}
