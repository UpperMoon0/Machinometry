package com.nstut.machinometry.neoforge;

import com.nstut.machinometry.core.GaugeReading;
import com.nstut.machinometry.core.InstrumentKind;
import com.nstut.machinometry.core.MeasurementFormatter;
import com.nstut.machinometry.core.RateTracker;
import com.nstut.machinometry.core.RedstoneControl;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import com.nstut.machinometry.api.ProbeTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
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
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.resource.Resource;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.function.Supplier;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@Mod(MachinometryNeoForge.MOD_ID)
public final class MachinometryNeoForge {
    public static final String MOD_ID = "machinometry";

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, MOD_ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MOD_ID);

    private static final Supplier<Item> CONFIGURATOR = ITEMS.register("gauge_configurator",
            () -> new com.nstut.machinometry.core.GaugeConfigurator(new Item.Properties().stacksTo(1).setId(ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MOD_ID, "gauge_configurator")))));
    public static final Supplier<Block> ITEM_FLOW_METER = registerBlock(InstrumentKind.ITEM_FLOW);
    public static final Supplier<Block> FLUID_FLOW_METER = registerBlock(InstrumentKind.FLUID_FLOW);
    public static final Supplier<Block> ENERGY_FLOW_METER = registerBlock(InstrumentKind.ENERGY_FLOW);
    public static final Supplier<Block> INVENTORY_GAUGE = registerBlock(InstrumentKind.INVENTORY_GAUGE);
    public static final Supplier<Block> TANK_GAUGE = registerBlock(InstrumentKind.TANK_GAUGE);
    public static final Supplier<Block> ENERGY_GAUGE = registerBlock(InstrumentKind.ENERGY_GAUGE);

    public static final Supplier<BlockEntityType<FlowMeterBlockEntity>> FLOW_METER_BLOCK_ENTITY = BLOCK_ENTITIES.register(
            "flow_meter",
            () -> new BlockEntityType<>(FlowMeterBlockEntity::new,
                    ITEM_FLOW_METER.get(), FLUID_FLOW_METER.get(), ENERGY_FLOW_METER.get()));
    public static final Supplier<BlockEntityType<GaugeBlockEntity>> GAUGE_BLOCK_ENTITY = BLOCK_ENTITIES.register(
            "gauge",
            () -> new BlockEntityType<>(GaugeBlockEntity::new,
                    INVENTORY_GAUGE.get(), TANK_GAUGE.get(), ENERGY_GAUGE.get()));

    public MachinometryNeoForge(IEventBus bus) {
        bus.addListener(MachinometryNeoForge::capabilities);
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
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        if (net.neoforged.fml.ModList.get().isLoaded("computercraft")) {
            ComputerCraftBridge.register(event);
        }
        var type = FLOW_METER_BLOCK_ENTITY.get();
        event.registerBlockEntity(Capabilities.Item.BLOCK, type, (meter, side) ->
                meter.port(InstrumentKind.ITEM_FLOW, side, meter.itemInput, meter.itemOutput));
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, type, (meter, side) ->
                meter.port(InstrumentKind.FLUID_FLOW, side, meter.fluidInput, meter.fluidOutput));
        event.registerBlockEntity(Capabilities.Energy.BLOCK, type, (meter, side) ->
                meter.port(InstrumentKind.ENERGY_FLOW, side, meter.energyInput, meter.energyOutput));
    }

    private static Supplier<Block> registerBlock(InstrumentKind kind) {
        Identifier id = Identifier.fromNamespaceAndPath(MOD_ID, kind.id());
        Supplier<Block> block = BLOCKS.register(kind.id(), () -> new InstrumentBlock(kind,
                BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).strength(2.0f, 6.0f).noOcclusion().setId(ResourceKey.create(Registries.BLOCK, id))));
        ITEMS.register(kind.id(), () -> new BlockItem(block.get(), new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix()));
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
        level.updateNeighborsAt(pos, state.getBlock(), null);
        level.updateNeighbourForOutputSignal(pos, state.getBlock());
    }

    public static final class InstrumentBlock extends Block implements net.minecraft.world.level.block.EntityBlock {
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
            if (level.isClientSide()) return null;
            if (kind.isFlowMeter()) {
                return type == FLOW_METER_BLOCK_ENTITY.get() ? (l,p,s,e) -> FlowMeterBlockEntity.serverTick(l,p,s,(FlowMeterBlockEntity)e) : null;
            }
            return type == GAUGE_BLOCK_ENTITY.get() ? (l,p,s,e) -> GaugeBlockEntity.serverTick(l,p,s,(GaugeBlockEntity)e) : null;
        }

        @Override
        public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            ItemStack stack = player.getMainHandItem();
            if (com.nstut.machinometry.core.RedstoneMenu.reservedItem(stack)) return InteractionResult.PASS;
            if (!level.isClientSide() && level.getBlockEntity(pos) instanceof ControlledInstrument meter) {
                BlockEntity entity = (BlockEntity) meter;
                RedstoneControl control = meter.control();
                var custom = stack.getItem() == net.minecraft.world.item.Items.PAPER
                        ? stack.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME) : null;
                String name = custom == null ? "" : custom.getString();
                String message = com.nstut.machinometry.core.RedstoneMenu.interact(player, entity, control, name);
                if (message != null) {
                    if (meter.sampleOutput(level.getGameTime())) publishOutput(level, pos, state, entity);
                    player.sendSystemMessage(Component.literal(message));
                }
            }
            return InteractionResult.SUCCESS;
        }

        @Override
        protected void affectNeighborsAfterRemoval(BlockState state, net.minecraft.server.level.ServerLevel level,
                BlockPos pos, boolean moving) {
            super.affectNeighborsAfterRemoval(state, level, pos, moving);
            level.updateNeighbourForOutputSignal(pos, this);
        }

        @Override public boolean isSignalSource(BlockState state) { return true; }

        @Override
        public int getSignal(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos, Direction side) {
            return level.getBlockEntity(pos) instanceof ControlledInstrument meter
                    ? meter.control().power(side.getOpposite().getSerializedName()) : 0;
        }

        @Override public boolean hasAnalogOutputSignal(BlockState state) { return true; }

        @Override
        public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction side) {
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

        @Override public net.minecraft.nbt.CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) { return displayTag(); }

        private final RateTracker rateTracker = new RateTracker();
        private final RedstoneControl control;

        @Override public RedstoneControl control() { return control; }
        @Override public boolean sampleOutput(long time) { return control.flowSample(rateTracker, time); }

        private final ResourcePort<ItemResource> itemInput = new ResourcePort<>(true, Capabilities.Item.BLOCK, ItemResource.EMPTY);
        private final ResourcePort<ItemResource> itemOutput = new ResourcePort<>(false, Capabilities.Item.BLOCK, ItemResource.EMPTY);
        private final ResourcePort<FluidResource> fluidInput = new ResourcePort<>(true, Capabilities.Fluid.BLOCK, FluidResource.EMPTY);
        private final ResourcePort<FluidResource> fluidOutput = new ResourcePort<>(false, Capabilities.Fluid.BLOCK, FluidResource.EMPTY);
        private final EnergyPort energyInput = new EnergyPort(true);
        private final EnergyPort energyOutput = new EnergyPort(false);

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
        protected void saveAdditional(net.minecraft.world.level.storage.ValueOutput tag) {
            super.saveAdditional(tag);
            tag.putLong("TotalTransferred", rateTracker.total());
            tag.putString("RedstoneControl", control.save());
        }

        @Override
        protected void loadAdditional(net.minecraft.world.level.storage.ValueInput tag) {
            super.loadAdditional(tag);
            if (tag.getLong("TotalTransferred").isEmpty() && readDisplay(tag.getStringOr("RateLabel", ""), tag.getIntOr("RateColor", 0))) return;
            rateTracker.restoreTotal(tag.getLongOr("TotalTransferred", 0L));
            rateTracker.resetRates();
            control.load(tag.getStringOr("RedstoneControl", ""), 0);
        }

        private <T> T port(InstrumentKind expected, Direction side, T input, T output) {
            if (side == null || kind() != expected || isRemoved()) return null;
            return side == inputDirection() ? input : side == outputDirection() ? output : null;
        }

        private <T> T neighbor(BlockCapability<T, Direction> capability, Direction direction) {
            BlockPos pos = worldPosition.relative(direction);
            if (level == null || isRemoved() || !level.hasChunkAt(pos)) return null;
            // Adjacent proxies could call back into each other indefinitely.
            if (level.getBlockEntity(pos) instanceof FlowMeterBlockEntity) return null;
            return level.getCapability(capability, pos, direction.getOpposite());
        }

        // Server-thread capability forwarding can re-enter via an intervening pipe.
        private boolean forwarding;


        private long pending;
        private final SnapshotJournal<Long> journal = new SnapshotJournal<>() {
            @Override protected Long createSnapshot() { return pending; }
            @Override protected void revertToSnapshot(Long saved) { pending = saved; }
            @Override protected void onRootCommit(Long initial) {
                long accepted = pending;
                pending = 0;
                record(accepted);
            }
        };

        private int track(int moved, TransactionContext tx) {
            if (moved > 0) {
                journal.updateSnapshots(tx);
                pending = Math.min(Long.MAX_VALUE - moved, pending) + moved;
            }
            return moved;
        }

        private final class ResourcePort<R extends Resource> implements ResourceHandler<R> {
            private final boolean input;
            private final BlockCapability<ResourceHandler<R>, Direction> capability;
            private final R empty;

            ResourcePort(boolean input, BlockCapability<ResourceHandler<R>, Direction> capability, R empty) {
                this.input = input;
                this.capability = capability;
                this.empty = empty;
            }

            private <V> V query(V absent, java.util.function.Function<ResourceHandler<R>, V> action) {
                if (forwarding) return absent;
                forwarding = true;
                try {
                    var handler = neighbor(capability, input ? outputDirection() : inputDirection());
                    return handler == null ? absent : action.apply(handler);
                } finally {
                    forwarding = false;
                }
            }

            @Override public int size() { return query(0, ResourceHandler::size); }
            @Override public R getResource(int i) { return query(empty, h -> i < h.size() ? h.getResource(i) : empty); }
            @Override public long getAmountAsLong(int i) { return query(0L, h -> i < h.size() ? h.getAmountAsLong(i) : 0L); }
            @Override public long getCapacityAsLong(int i, R r) {
                return query(0L, h -> i < h.size() ? h.getCapacityAsLong(i, r) : 0L);
            }
            @Override public boolean isValid(int i, R r) { return query(false, h -> i < h.size() && h.isValid(i, r)); }
            @Override public int insert(int i, R r, int amount, TransactionContext tx) {
                if (!input) return 0;
                return query(0, h -> i < h.size() ? track(h.insert(i, r, amount, tx), tx) : 0);
            }
            @Override public int extract(int i, R r, int amount, TransactionContext tx) {
                if (input) return 0;
                return query(0, h -> i < h.size() ? track(h.extract(i, r, amount, tx), tx) : 0);
            }
        }

        private final class EnergyPort implements EnergyHandler {
            private final boolean input;
            EnergyPort(boolean input) { this.input = input; }

            private long query(java.util.function.ToLongFunction<EnergyHandler> action) {
                if (forwarding) return 0;
                forwarding = true;
                try {
                    var handler = neighbor(Capabilities.Energy.BLOCK, input ? outputDirection() : inputDirection());
                    return handler == null ? 0 : action.applyAsLong(handler);
                } finally {
                    forwarding = false;
                }
            }

            @Override public long getAmountAsLong() { return query(EnergyHandler::getAmountAsLong); }
            @Override public long getCapacityAsLong() { return query(EnergyHandler::getCapacityAsLong); }
            @Override public int insert(int amount, TransactionContext tx) {
                return input ? (int) query(h -> track(h.insert(amount, tx), tx)) : 0;
            }
            @Override public int extract(int amount, TransactionContext tx) {
                return input ? 0 : (int) query(h -> track(h.extract(amount, tx), tx));
            }
        }
    }

    public static final class GaugeBlockEntity extends com.nstut.machinometry.api.StorageGauge implements ControlledInstrument {
        @Override public java.util.Map<String, Object> computerReading() {
            return control.annotate(com.nstut.machinometry.api.ComputerReadings.storage(kind(), MeasurementFormatter.unit(kind().unit()),
                reading.available(), reading.amount(), reading.capacity(), control.signal(), sampleTick, targetLoaded));
        }

        private final RedstoneControl control = RedstoneControl.gauge();
        private GaugeReading reading = GaugeReading.unavailable();
        private int sampleDelay;
        private boolean targetLoaded;
        private long sampleTick = Long.MIN_VALUE;

        @Override public RedstoneControl control() { return control; }

        @Override public boolean sampleOutput(long time) {
            return control.sample(reading.amount(), reading.capacity(), reading.available(), time);
        }

        @Override protected void saveAdditional(net.minecraft.world.level.storage.ValueOutput tag) {
            super.saveAdditional(tag);
            tag.putString("RedstoneControl", control.save());
        }

        @Override public void loadAdditional(net.minecraft.world.level.storage.ValueInput tag) {
            super.loadAdditional(tag);
            control.load(tag.getStringOr("RedstoneControl", ""), 0);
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
            if (!next.equals(blockEntity.reading)) {
                blockEntity.reading = next;
                blockEntity.publishGauge(next);
            }
            if (blockEntity.sampleOutput(time)) publishOutput(level, pos, state, blockEntity);
        }

        public String readout() { return MeasurementFormatter.gauge(kind(), reading); }

        @Override protected boolean supportsPort(BlockPos target, Direction face) {
            return switch (kind()) {
                case INVENTORY_GAUGE -> level.getCapability(Capabilities.Item.BLOCK, target, face) != null;
                case TANK_GAUGE -> level.getCapability(Capabilities.Fluid.BLOCK, target, face) != null;
                case ENERGY_GAUGE -> level.getCapability(Capabilities.Energy.BLOCK, target, face) != null;
                default -> false;
            };
        }

        private GaugeReading sample() {
            if (level == null) return GaugeReading.unavailable();
            BlockPos target = samplePosition(worldPosition.relative(targetDirection()));
            targetLoaded = level.hasChunkAt(target);
            if (!canSample(target)) return GaugeReading.unavailable();
            return switch (kind()) {
                case INVENTORY_GAUGE -> contents(level.getCapability(Capabilities.Item.BLOCK, target, targetSide()));
                case TANK_GAUGE -> contents(level.getCapability(Capabilities.Fluid.BLOCK, target, targetSide()));
                case ENERGY_GAUGE -> {
                    var energy = level.getCapability(Capabilities.Energy.BLOCK, target, targetSide());
                    yield energy == null ? GaugeReading.unavailable()
                            : new GaugeReading(energy.getAmountAsLong(), energy.getCapacityAsLong(), true);
                }
                default -> GaugeReading.unavailable();
            };
        }

        private static <R extends Resource> GaugeReading contents(ResourceHandler<R> handler) {
            if (handler == null) return GaugeReading.unavailable();
            long amount = 0, capacity = 0;
            for (int i = 0; i < handler.size(); i++) {
                long stored = handler.getAmountAsLong(i);
                long limit = handler.getCapacityAsLong(i, handler.getResource(i));
                if (stored < 0 || limit < 0 || stored > Long.MAX_VALUE - amount || limit > Long.MAX_VALUE - capacity)
                    return GaugeReading.unavailable();
                amount += stored;
                capacity += limit;
            }
            return new GaugeReading(amount, capacity, true);
        }
    }
}
