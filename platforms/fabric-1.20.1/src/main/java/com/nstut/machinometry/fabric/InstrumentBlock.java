package com.nstut.machinometry.fabric;

import com.nstut.machinometry.core.InstrumentKind;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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

final class InstrumentBlock extends BaseEntityBlock {
    private final InstrumentKind kind;

    InstrumentBlock(InstrumentKind kind) {
        super(BlockBehaviour.Properties.copy(Blocks.IRON_BLOCK).strength(2.0f, 6.0f).noOcclusion());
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

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return kind.isFlowMeter() ? new FlowMeterBlockEntity(pos, state) : new GaugeBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        if (kind.isFlowMeter()) {
            return createTickerHelper(type, FabricContent.FLOW_METER_BLOCK_ENTITY, FlowMeterBlockEntity::serverTick);
        }
        return createTickerHelper(type, FabricContent.GAUGE_BLOCK_ENTITY, GaugeBlockEntity::serverTick);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND || com.nstut.machinometry.core.RedstoneMenu.reservedItem(stack)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            String paper = stack.isEmpty() ? null : stack.getItem() == net.minecraft.world.item.Items.PAPER && stack.hasCustomHoverName() ? stack.getHoverName().getString() : "";
            inspect(level, pos, player, paper);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void inspect(Level level, BlockPos pos, Player player, String paper) {
        String message = InstrumentOutput.interact(level, pos, player, paper);
        if (message != null) player.displayClientMessage(Component.literal(message), false);
    }

    static void notifyOutputs(Level level, BlockPos pos, Block block) {
        level.updateNeighborsAt(pos, block);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        super.onRemove(state, level, pos, replacement, moving);
        if (!level.isClientSide && !replacement.is(this)) level.updateNeighbourForOutputSignal(pos, this);
    }

    @Override public boolean isSignalSource(BlockState state) { return true; }

    @Override
    public int getSignal(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos, Direction side) {
        return InstrumentOutput.power(level, pos, side);
    }

    @Override public boolean hasAnalogOutputSignal(BlockState state) { return true; }

    @Override
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return InstrumentOutput.signal(level, pos);
    }
}
