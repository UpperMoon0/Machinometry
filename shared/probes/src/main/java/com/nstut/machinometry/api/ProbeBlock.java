package com.nstut.machinometry.api;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.shapes.*;

public class ProbeBlock extends ProbeBase implements EntityBlock {
    /** Structural check for a prospective offset link. Never sample a rate or mutate a network here.
     * A stopped or still warming machine may be compatible without a current reading. */
    public boolean acceptsTarget(net.minecraft.server.level.ServerLevel level, BlockPos target, Direction face) {
        return true;
    }

    /** Override for multipart hosts. Return the stable part instance on this face, or null when absent. */
    public Object sampleIdentity(net.minecraft.server.level.ServerLevel level, BlockPos target, Direction face) {
        return level.getBlockEntity(target);
    }


    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    /** Readers with mutable filters can mark a new time series before returning their value. */
    public Reading sampleTracked(net.minecraft.server.level.ServerLevel world, BlockPos pos, Direction face, History history) {
        return provider.sample(world, pos, face);
    }

    static final ProbeModes<ProbeBlock> MODES = new ProbeModes<>();

    /** Secondary IDs remain available for saved worlds and as measurement providers. */
    public boolean primaryMode() { return !ProbeModes.secondary(instrument.id()); }

    final Instrument instrument;
    public Instrument instrument() { return instrument; }
    final Provider provider;
    final int interval;

    public ProbeBlock(Instrument instrument, Provider provider) {
        this(instrument, provider, 10);
    }

    public ProbeBlock(Instrument instrument, Provider provider, int interval) {
        super(Properties.of().strength(2).sound(SoundType.METAL).noOcclusion());
        if (interval < 1) throw new IllegalArgumentException("Invalid interval");
        this.instrument = instrument;
        this.provider = provider;
        this.interval = interval;
        MODES.register(instrument.id(), this);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(POWERED, false));
        ProbeTypes.BLOCKS.add(this);
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, POWERED);
    }

    /** Called once on the first scheduled sample of each loaded probe. Do not load neighbouring chunks. */
    public void onFirstSample(ServerLevel level, BlockPos pos) {}

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getClickedFace());
    }

    @Override public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override public BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return housing(state.getValue(FACING), instrument.id());
    }

    private static final Housing.Cache<VoxelShape> SHAPES = new Housing.Cache<>(parts -> {
        VoxelShape shape = Shapes.empty();
        for (int[] c : parts) {
            shape = Shapes.joinUnoptimized(shape, box(c[0], c[1], c[2], c[3], c[4], c[5]), BooleanOp.OR);
        }
        return shape.optimize();
    });

    public static VoxelShape housing(Direction face, String instrumentId) {
        return SHAPES.get(instrumentId, face.name());
    }

    /** Compatibility for callers without an instrument identifier. */
    @Deprecated
    public static VoxelShape housing(Direction face, boolean inline) {
        if (inline && face.getAxis() == Direction.Axis.Y) return box(1,0,1,15,16,15);
        if (inline) return face.getAxis() == Direction.Axis.X
                ? box(0,1,1,16,15,15) : box(1,1,0,15,15,16);
        return switch (face) {
            case NORTH -> box(1,1,2,15,15,16);
            case SOUTH -> box(1,1,0,15,15,14);
            case WEST -> box(2,1,1,16,15,15);
            case EAST -> box(0,1,1,14,15,15);
            case DOWN -> box(1,2,1,15,16,15);
            case UP -> box(1,0,1,15,14,15);
        };
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ProbeBlockEntity(pos, state);
    }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != ProbeTypes.type) return null;
        return (world, pos, current, entity) -> ((ProbeBlockEntity) entity).tick(this, current);
    }

    @Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        super.onRemove(state, level, pos, replacement, moving);
        if (!level.isClientSide && !replacement.is(this)) level.updateNeighbourForOutputSignal(pos, this);
    }

    @Override public boolean isSignalSource(BlockState state) { return true; }
    @Override public int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return level.getBlockEntity(pos) instanceof ProbeBlockEntity probe ? probe.power(side) : 0;
    }
    @Override public boolean hasAnalogOutputSignal(BlockState state) { return true; }
    @Override public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof ProbeBlockEntity probe ? probe.signal : 0;
    }
}
