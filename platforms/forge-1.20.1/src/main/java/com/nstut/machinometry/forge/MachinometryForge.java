package com.nstut.machinometry.forge;

import com.nstut.machinometry.core.GaugeReading;
import com.nstut.machinometry.core.InstrumentKind;
import com.nstut.machinometry.core.MeasurementFormatter;
import com.nstut.machinometry.core.RateTracker;
import com.nstut.machinometry.core.RedstoneControl;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import com.nstut.machinometry.api.ProbeTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@Mod(MachinometryForge.MOD_ID)
public final class MachinometryForge {
    public static final String MOD_ID = "machinometry";

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, MOD_ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, MOD_ID);

    private static final RegistryObject<Item> CONFIGURATOR = ITEMS.register("gauge_configurator",
            () -> new com.nstut.machinometry.core.GaugeConfigurator(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Block> ITEM_FLOW_METER = registerBlock(InstrumentKind.ITEM_FLOW);
    public static final RegistryObject<Block> FLUID_FLOW_METER = registerBlock(InstrumentKind.FLUID_FLOW);
    public static final RegistryObject<Block> ENERGY_FLOW_METER = registerBlock(InstrumentKind.ENERGY_FLOW);
    public static final RegistryObject<Block> INVENTORY_GAUGE = registerBlock(InstrumentKind.INVENTORY_GAUGE);
    public static final RegistryObject<Block> TANK_GAUGE = registerBlock(InstrumentKind.TANK_GAUGE);
    public static final RegistryObject<Block> ENERGY_GAUGE = registerBlock(InstrumentKind.ENERGY_GAUGE);

    public static final RegistryObject<BlockEntityType<FlowMeterBlockEntity>> FLOW_METER_BLOCK_ENTITY = BLOCK_ENTITIES.register(
            "flow_meter",
            () -> BlockEntityType.Builder.of(FlowMeterBlockEntity::new,
                    ITEM_FLOW_METER.get(), FLUID_FLOW_METER.get(), ENERGY_FLOW_METER.get()).build(null));
    public static final RegistryObject<BlockEntityType<GaugeBlockEntity>> GAUGE_BLOCK_ENTITY = BLOCK_ENTITIES.register(
            "gauge",
            () -> BlockEntityType.Builder.of(GaugeBlockEntity::new,
                    INVENTORY_GAUGE.get(), TANK_GAUGE.get(), ENERGY_GAUGE.get()).build(null));

    public MachinometryForge() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        DeferredRegister<CreativeModeTab> tabs = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);
        tabs.register("instruments", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.machinometry"))
                .icon(() -> new ItemStack(ITEM_FLOW_METER.get()))
                .displayItems((parameters, output) -> {
                    output.accept(CONFIGURATOR.get());
                    ProbeTypes.populateTab(output,
                        ITEM_FLOW_METER.get(), FLUID_FLOW_METER.get(), ENERGY_FLOW_METER.get(),
                        INVENTORY_GAUGE.get(), TANK_GAUGE.get(), ENERGY_GAUGE.get());
                })
                .build());
        tabs.register(bus);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register("probe", com.nstut.machinometry.api.ProbeTypes::create);
        BLOCK_ENTITIES.register(bus);
        if (net.minecraftforge.fml.ModList.get().isLoaded("computercraft")) ComputerCraftBridge.register();
    }

    private static RegistryObject<Block> registerBlock(InstrumentKind kind) {
        RegistryObject<Block> block = BLOCKS.register(kind.id(), () -> new InstrumentBlock(kind,
                BlockBehaviour.Properties.copy(Blocks.IRON_BLOCK).strength(2.0f, 6.0f).noOcclusion()));
        ITEMS.register(kind.id(), () -> new BlockItem(block.get(), new Item.Properties()));
        return block;
    }

    private static InstrumentKind kindOf(Block block) {
        if (block == ITEM_FLOW_METER.get()) return InstrumentKind.ITEM_FLOW;
        if (block == FLUID_FLOW_METER.get()) return InstrumentKind.FLUID_FLOW;
        if (block == ENERGY_FLOW_METER.get()) return InstrumentKind.ENERGY_FLOW;
        if (block == INVENTORY_GAUGE.get()) return InstrumentKind.INVENTORY_GAUGE;
        if (block == TANK_GAUGE.get()) return InstrumentKind.TANK_GAUGE;
        if (block == ENERGY_GAUGE.get()) return InstrumentKind.ENERGY_GAUGE;
        throw new IllegalStateException("Unknown Machinometry block: " + block);
    }

    private interface ControlledInstrument extends RedstoneControl.Target, com.nstut.machinometry.api.ComputerReadings.Source {
        RedstoneControl control();
        boolean sampleOutput(long time);
        String readout();
    }

    private static void publishOutput(Level level, BlockPos pos, BlockState state, BlockEntity entity) {
        entity.setChanged();
        level.updateNeighborsAt(pos, state.getBlock());
        level.updateNeighbourForOutputSignal(pos, state.getBlock());
    }

    public static final class InstrumentBlock extends BaseEntityBlock {
        private final InstrumentKind kind;

        private InstrumentBlock(InstrumentKind kind, Properties properties) {
            super(properties);
            this.kind = kind;
            registerDefaultState(stateDefinition.any().setValue(com.nstut.machinometry.api.ProbeBlock.FACING, Direction.NORTH));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(com.nstut.machinometry.api.ProbeBlock.FACING);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            return defaultBlockState().setValue(com.nstut.machinometry.api.ProbeBlock.FACING, context.getClickedFace());
        }

        @Override
        public net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state,
                net.minecraft.world.level.BlockGetter level, BlockPos pos,
                net.minecraft.world.phys.shapes.CollisionContext context) {
            return com.nstut.machinometry.api.ProbeBlock.housing(
                    state.getValue(com.nstut.machinometry.api.ProbeBlock.FACING), kind.registryId());
        }

        @Override
        public RenderShape getRenderShape(BlockState state) {
            return RenderShape.MODEL;
        }

        @Nullable
        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return kind.isFlowMeter() ? new FlowMeterBlockEntity(pos, state) : new GaugeBlockEntity(pos, state);
        }

        @Nullable
        @Override
        public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
            if (level.isClientSide) return null;
            if (kind.isFlowMeter()) {
                return createTickerHelper(type, FLOW_METER_BLOCK_ENTITY.get(), FlowMeterBlockEntity::serverTick);
            }
            return createTickerHelper(type, GAUGE_BLOCK_ENTITY.get(), GaugeBlockEntity::serverTick);
        }

        @Override
        public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
            if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
            ItemStack stack = player.getMainHandItem();
            if (com.nstut.machinometry.core.RedstoneMenu.reservedItem(stack)) return InteractionResult.PASS;
            if (!level.isClientSide && level.getBlockEntity(pos) instanceof ControlledInstrument meter) {
                BlockEntity entity = (BlockEntity) meter;
                RedstoneControl control = meter.control();
                String name = stack.getItem() == net.minecraft.world.item.Items.PAPER && stack.hasCustomHoverName() ? stack.getHoverName().getString() : "";
                String message = com.nstut.machinometry.core.RedstoneMenu.interact(player, entity, control, name);
                if (message != null) {
                    if (meter.sampleOutput(level.getGameTime())) publishOutput(level, pos, state, entity);
                    player.displayClientMessage(Component.literal(message), false);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        @Override
        public void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
            super.onRemove(state, level, pos, replacement, moving);
            if (!level.isClientSide && !replacement.is(this)) level.updateNeighbourForOutputSignal(pos, this);
        }

        @Override public boolean isSignalSource(BlockState state) { return true; }

        @Override
        public int getSignal(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos, Direction side) {
            return level.getBlockEntity(pos) instanceof ControlledInstrument meter
                    ? meter.control().power(side.getOpposite().getSerializedName()) : 0;
        }

        @Override public boolean hasAnalogOutputSignal(BlockState state) { return true; }

        @Override
        public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
            return level.getBlockEntity(pos) instanceof ControlledInstrument meter ? meter.control().signal() : 0;
        }
    }

    public static final class FlowMeterBlockEntity extends com.nstut.machinometry.api.InlineMeter implements ControlledInstrument {
        @Override public java.util.Map<String, Object> computerReading() {
            java.util.Map<String, Object> reading = com.nstut.machinometry.api.ComputerReadings.flow(kind(), rateTracker, false, control.window());
            reading.put("outputFace", outputDirection().toString());
            reading.put("inputFace", outputDirection().getOpposite().toString());
            return control.annotate(reading);
        }

        @Override public net.minecraft.nbt.CompoundTag getUpdateTag() { return displayTag(); }

        private final RateTracker rateTracker = new RateTracker();
        private final RedstoneControl control;

        @Override public RedstoneControl control() { return control; }
        @Override public boolean sampleOutput(long time) { return control.flowSample(rateTracker, time); }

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

        public FlowMeterBlockEntity(BlockPos pos, BlockState state) {
            super(FLOW_METER_BLOCK_ENTITY.get(), pos, state);
            control = RedstoneControl.flow(kind().name(), false);
        }

        private InstrumentKind kind() { return kindOf(getBlockState().getBlock()); }
        private Direction outputDirection() { return getBlockState().getValue(com.nstut.machinometry.api.ProbeBlock.FACING); }
        private Direction inputDirection() { return outputDirection().getOpposite(); }

        private void record(long amount) {
            if (amount <= 0) return;
            rateTracker.recordCommitted(amount, level.getGameTime());
            setChanged();
        }

        public static void serverTick(Level level, BlockPos pos, BlockState state, FlowMeterBlockEntity blockEntity) {
            blockEntity.rateTracker.tick(level.getGameTime());
            if (blockEntity.sampleOutput(level.getGameTime())) publishOutput(level, pos, state, blockEntity);
            blockEntity.publishRate(blockEntity.rateTracker, blockEntity.control, blockEntity.kind(), false);
        }

        public String readout() {
            return MeasurementFormatter.flow(kind(), rateTracker, MeasurementFormatter.unit(kind().unit()), control.window());
        }

        @Override
        protected void saveAdditional(CompoundTag tag) {
            super.saveAdditional(tag);
            tag.putLong("TotalTransferred", rateTracker.total());
            tag.putString("RedstoneControl", control.save());
        }

        @Override
        public void load(CompoundTag tag) {
            super.load(tag);
            if (!tag.contains("TotalTransferred") && readDisplay(tag.getString("RateLabel"), tag.getInt("RateColor"))) return;
            rateTracker.restoreTotal(tag.getLong("TotalTransferred"));
            rateTracker.resetRates();
            control.load(tag.getString("RedstoneControl"), 0);
        }

        @Override
        public <T> LazyOptional<T> getCapability(@NotNull Capability<T> capability, @Nullable Direction side) {
            if (side != null) {
                boolean input = side == inputDirection();
                boolean output = side == outputDirection();
                InstrumentKind kind = kind();
                if (kind == InstrumentKind.ITEM_FLOW && capability == ForgeCapabilities.ITEM_HANDLER) {
                    if (input) return itemInputCap.cast();
                    if (output) return itemOutputCap.cast();
                }
                if (kind == InstrumentKind.FLUID_FLOW && capability == ForgeCapabilities.FLUID_HANDLER) {
                    if (input) return fluidInputCap.cast();
                    if (output) return fluidOutputCap.cast();
                }
                if (kind == InstrumentKind.ENERGY_FLOW && capability == ForgeCapabilities.ENERGY) {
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
            BlockEntity blockEntity = level.getBlockEntity(adjacent);
            if (blockEntity == null || blockEntity instanceof FlowMeterBlockEntity) return null;
            return blockEntity.getCapability(capability, direction.getOpposite()).orElse(null);
        }

        // Server-thread capability forwarding can re-enter via an intervening pipe.
        private boolean forwarding;

        private final class ItemProxy implements IItemHandler {
            private final boolean inputSide;
            private ItemProxy(boolean inputSide) { this.inputSide = inputSide; }
            private IItemHandler target() { return neighbor(ForgeCapabilities.ITEM_HANDLER, inputSide ? outputDirection() : inputDirection()); }
            @Override public int getSlots() {
                if (forwarding) return 0;
                forwarding = true;
                try {
                    IItemHandler h = target(); return h == null ? 0 : h.getSlots();
                } finally {
                    forwarding = false;
                }
            }
            @Override public net.minecraft.world.item.ItemStack getStackInSlot(int slot) {
                if (forwarding) return net.minecraft.world.item.ItemStack.EMPTY;
                forwarding = true;
                try {
                    IItemHandler h = target(); return h == null || slot < 0 || slot >= h.getSlots() ? net.minecraft.world.item.ItemStack.EMPTY : h.getStackInSlot(slot);
                } finally {
                    forwarding = false;
                }
            }
            @Override public net.minecraft.world.item.ItemStack insertItem(int slot, net.minecraft.world.item.ItemStack stack, boolean simulate) {
                if (forwarding) return stack;
                forwarding = true;
                try {
                    if (!inputSide) return stack;
                    IItemHandler h = target();
                    if (h == null || slot < 0 || slot >= h.getSlots()) return stack;
                    net.minecraft.world.item.ItemStack remainder = h.insertItem(slot, stack, simulate);
                    if (!simulate) record(stack.getCount() - remainder.getCount());
                    return remainder;
                } finally {
                    forwarding = false;
                }
            }
            @Override public net.minecraft.world.item.ItemStack extractItem(int slot, int amount, boolean simulate) {
                if (forwarding) return net.minecraft.world.item.ItemStack.EMPTY;
                forwarding = true;
                try {
                    if (inputSide) return net.minecraft.world.item.ItemStack.EMPTY;
                    IItemHandler h = target();
                    if (h == null || slot < 0 || slot >= h.getSlots()) return net.minecraft.world.item.ItemStack.EMPTY;
                    net.minecraft.world.item.ItemStack extracted = h.extractItem(slot, amount, simulate);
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
            @Override public boolean isItemValid(int slot, net.minecraft.world.item.ItemStack stack) {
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
            private IFluidHandler target() { return neighbor(ForgeCapabilities.FLUID_HANDLER, inputSide ? outputDirection() : inputDirection()); }
            @Override public int getTanks() {
                if (forwarding) return 0;
                forwarding = true;
                try {
                    IFluidHandler h = target(); return h == null ? 0 : h.getTanks();
                } finally {
                    forwarding = false;
                }
            }
            @Override public @NotNull FluidStack getFluidInTank(int tank) {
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
            @Override public boolean isFluidValid(int tank, @NotNull FluidStack stack) {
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
            @Override public @NotNull FluidStack drain(FluidStack resource, FluidAction action) {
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
            @Override public @NotNull FluidStack drain(int maxDrain, FluidAction action) {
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
            private IEnergyStorage target() { return neighbor(ForgeCapabilities.ENERGY, inputSide ? outputDirection() : inputDirection()); }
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

    public static final class GaugeBlockEntity extends com.nstut.machinometry.api.StorageGauge implements ControlledInstrument {
        @Override protected String gaugeUnit() { return MeasurementFormatter.unit(kind().unit()); }

        @Override public java.util.Map<String, Object> computerReading() {
            return control.annotate(diagnostics(com.nstut.machinometry.api.ComputerReadings.storage(kind(), gaugeUnit(),
                reading.available(), reading.amount(), reading.capacity(), control.signal(), sampleTick, targetLoaded)));
        }

        private final RedstoneControl control = RedstoneControl.gauge();

        @Override public RedstoneControl control() { return control; }

        @Override public boolean sampleOutput(long time) {
            return control.sample(reading.amount(), reading.capacity(), reading.available(), time);
        }

        @Override protected void saveAdditional(CompoundTag tag) {
            super.saveAdditional(tag);
            tag.putString("RedstoneControl", control.save());
        }

        @Override public void load(CompoundTag tag) {
            super.load(tag);
            control.load(tag.getString("RedstoneControl"), 0);
        }

        public GaugeBlockEntity(BlockPos pos, BlockState state) {
            super(GAUGE_BLOCK_ENTITY.get(), pos, state);
        }

        private InstrumentKind kind() { return kindOf(getBlockState().getBlock()); }
        private Direction targetDirection() { return getBlockState().getValue(com.nstut.machinometry.api.ProbeBlock.FACING).getOpposite(); }
        private Direction targetSide() { return sampleSide(targetDirection().getOpposite()); }

        public static void serverTick(Level level, BlockPos pos, BlockState state, GaugeBlockEntity blockEntity) {
            long time = level.getGameTime();
            if (blockEntity.sampleDelay++ % 5 != 0) {
                if (blockEntity.control.tick(time)) publishOutput(level, pos, state, blockEntity);
                return;
            }
            GaugeReading next = blockEntity.sample();
            blockEntity.sampleTick = level.getGameTime();
            blockEntity.observe(blockEntity.kind(), next);
            if (!next.equals(blockEntity.reading)) {
                blockEntity.reading = next;
                blockEntity.publishGauge(next);
            }
            if (blockEntity.sampleOutput(time)) publishOutput(level, pos, state, blockEntity);
        }

        public String readout() { return MeasurementFormatter.gauge(kind(), reading); }

        @Override protected boolean supportsPort(BlockPos target, Direction face) {
            BlockEntity machine = level.getBlockEntity(target);
            if (machine == null) return false;
            return switch (kind()) {
                case INVENTORY_GAUGE -> machine.getCapability(ForgeCapabilities.ITEM_HANDLER, face).isPresent();
                case TANK_GAUGE -> com.nstut.machinometry.api.TankAdapters.supports(level.getBlockEntity(target))
                        ? com.nstut.machinometry.api.TankAdapters.read(level, level.getBlockEntity(target)).available() : machine.getCapability(ForgeCapabilities.FLUID_HANDLER, face).isPresent();
                case ENERGY_GAUGE -> machine.getCapability(ForgeCapabilities.ENERGY, face).isPresent();
                default -> false;
            };
        }

        private GaugeReading sample() {
            if (level == null) return GaugeReading.unavailable();
            BlockPos targetPos = samplePosition(worldPosition.relative(targetDirection()));
            targetLoaded = level.hasChunkAt(targetPos);
            if (!canSample(targetPos)) return GaugeReading.unavailable();
            if (kind() == com.nstut.machinometry.core.InstrumentKind.TANK_GAUGE) {
                var adapted = com.nstut.machinometry.api.TankAdapters.read(level, level.getBlockEntity(targetPos));
                if (adapted != null) return adapted.available()
                        ? new GaugeReading(adapted.value().longValueExact(), adapted.capacity().longValueExact(), true)
                        : GaugeReading.unavailable();
            }
            BlockEntity target = level.getBlockEntity(targetPos);
            if (target == null) return GaugeReading.unavailable();
            return switch (kind()) {
                case INVENTORY_GAUGE -> target.getCapability(ForgeCapabilities.ITEM_HANDLER, targetSide()).map(handler -> {
                    long amount = 0, capacity = 0;
                    for (int slot = 0; slot < handler.getSlots(); slot++) { amount += handler.getStackInSlot(slot).getCount(); capacity += handler.getSlotLimit(slot); }
                    return new GaugeReading(amount, capacity, true);
                }).orElse(GaugeReading.unavailable());
                case TANK_GAUGE -> target.getCapability(ForgeCapabilities.FLUID_HANDLER, targetSide()).map(handler -> {
                    long amount = 0, capacity = 0;
                    for (int tank = 0; tank < handler.getTanks(); tank++) { amount += handler.getFluidInTank(tank).getAmount(); capacity += handler.getTankCapacity(tank); }
                    return new GaugeReading(amount, capacity, true);
                }).orElse(GaugeReading.unavailable());
                case ENERGY_GAUGE -> target.getCapability(ForgeCapabilities.ENERGY, targetSide()).map(handler ->
                        new GaugeReading(handler.getEnergyStored(), handler.getMaxEnergyStored(), true)).orElse(GaugeReading.unavailable());
                default -> GaugeReading.unavailable();
            };
        }
    }
}
