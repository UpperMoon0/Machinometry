package com.nstut.machinometry.api;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItemUseContext;
import net.minecraft.state.*;
import net.minecraft.state.properties.BlockStateProperties;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import net.minecraft.util.math.shapes.*;
import net.minecraft.world.*;
import net.minecraft.world.server.ServerWorld;

public class ProbeBlock extends Block {
    /** Structural check for a prospective offset link. Never sample a rate or mutate a network here.
     * A stopped or still warming machine may be compatible without a current reading. */
    public boolean acceptsTarget(net.minecraft.world.server.ServerWorld level, net.minecraft.util.math.BlockPos target, net.minecraft.util.Direction face) {
        return true;
    }

    /** Override for multipart hosts. Return the stable part instance on this face, or null when absent. */
    public Object sampleIdentity(net.minecraft.world.server.ServerWorld level, net.minecraft.util.math.BlockPos target, net.minecraft.util.Direction face) {
        return level.getBlockEntity(target);
    }


    public static final java.util.List<Block> BLOCKS = new java.util.ArrayList<>();
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    public DirectionProperty facing() { return FACING; }
    /** Readers with mutable filters can mark a new time series before returning their value. */
    public Reading sampleTracked(net.minecraft.world.server.ServerWorld world, net.minecraft.util.math.BlockPos pos, net.minecraft.util.Direction face, History history) {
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
        super(Properties.of(Material.METAL).strength(2).sound(SoundType.METAL).noOcclusion());
        if (interval < 1) throw new IllegalArgumentException("Invalid interval");
        this.instrument = instrument;
        this.provider = provider;
        this.interval = interval;
        MODES.register(instrument.id(), this);
        registerDefaultState(defaultBlockState().setValue(facing(), Direction.NORTH).setValue(POWERED, false));
        BLOCKS.add(this);
    }

    @Override protected void createBlockStateDefinition(StateContainer.Builder<Block, BlockState> builder) {
        builder.add(facing(), POWERED);
    }

    /** Called once on the first scheduled sample of each loaded probe. Do not load neighbouring chunks. */
    public void onFirstSample(ServerWorld level, BlockPos pos) {}

    @Override public BlockState getStateForPlacement(BlockItemUseContext context) {
        return defaultBlockState().setValue(facing(), context.getClickedFace());
    }

    @Override public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(facing(), rotation.rotate(state.getValue(facing())));
    }

    @Override public BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(facing())));
    }

    @Override public VoxelShape getShape(BlockState state, IBlockReader world, BlockPos pos, ISelectionContext context) {
        return housing(state.getValue(facing()), instrument.id());
    }

    private static final Housing.Cache<VoxelShape> SHAPES = new Housing.Cache<>(parts -> {
        VoxelShape shape = VoxelShapes.empty();
        for (int[] c : parts) {
            shape = VoxelShapes.joinUnoptimized(shape, box(c[0], c[1], c[2], c[3], c[4], c[5]), IBooleanFunction.OR);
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
        switch (face) {
            case NORTH: return box(1,1,2,15,15,16);
            case SOUTH: return box(1,1,0,15,15,14);
            case WEST: return box(2,1,1,16,15,15);
            case EAST: return box(0,1,1,14,15,15);
            case DOWN: return box(1,2,1,15,16,15);
            case UP: return box(1,0,1,15,14,15);
            default: throw new IllegalStateException();
        }
    }

    @Override public boolean hasTileEntity(BlockState state) { return true; }

    @Override public TileEntity createTileEntity(BlockState state, IBlockReader world) {
        return new ProbeBlockEntity();
    }

    @Override public ActionResultType use(BlockState state, World level, BlockPos pos, PlayerEntity player,
            Hand hand, BlockRayTraceResult hit) {
        net.minecraft.item.ItemStack stack = player.getItemInHand(hand);
        if (hand != Hand.MAIN_HAND || reservedItem(stack))
            return ActionResultType.PASS;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof ProbeBlockEntity) {
            ProbeBlockEntity probe = (ProbeBlockEntity) level.getBlockEntity(pos);
            probe.configure(player, stack.getItem() == net.minecraft.item.Items.PAPER && stack.hasCustomHoverName() ? stack.getHoverName().getString() : "");
        }
        return ActionResultType.SUCCESS;
    }

    @Override public void onRemove(BlockState state, World level, BlockPos pos, BlockState replacement, boolean moving) {
        super.onRemove(state, level, pos, replacement, moving);
        if (!level.isClientSide && replacement.getBlock() != this) level.updateNeighbourForOutputSignal(pos, this);
    }

    @Override public boolean isSignalSource(BlockState state) { return true; }
    @Override public int getSignal(BlockState state, IBlockReader level, BlockPos pos, Direction side) {
        return level.getBlockEntity(pos) instanceof ProbeBlockEntity ? ((ProbeBlockEntity) level.getBlockEntity(pos)).power(side) : 0;
    }
    @Override public boolean hasAnalogOutputSignal(BlockState state) { return true; }
    @Override public int getAnalogOutputSignal(BlockState state, World level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof ProbeBlockEntity ? ((ProbeBlockEntity) level.getBlockEntity(pos)).signal : 0;
    }
    private static boolean reservedItem(net.minecraft.item.ItemStack stack) {
        return stack.getItem() instanceof com.nstut.machinometry.forge.GaugeConfigurator
                || "create:display_link".equals(String.valueOf(stack.getItem().getRegistryName()));
    }
}
