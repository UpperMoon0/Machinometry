package com.nstut.machinometry.api;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.*;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import net.minecraft.world.*;

public class ProbeBlock extends Block {
    /** Structural check for a prospective offset link. Never sample a rate or mutate a network here.
     * A stopped or still warming machine may be compatible without a current reading. */
    public boolean acceptsTarget(net.minecraft.world.WorldServer level, net.minecraft.util.math.BlockPos target, net.minecraft.util.EnumFacing face) {
        return true;
    }

    /** Override for multipart hosts. Return the stable part instance on this face, or null when absent. */
    public Object sampleIdentity(net.minecraft.world.WorldServer level, net.minecraft.util.math.BlockPos target, net.minecraft.util.EnumFacing face) {
        return level.getTileEntity(target);
    }


    public static final PropertyDirection FACING = PropertyDirection.create("facing");
    /** Readers with mutable filters can mark a new time series before returning their value. */
    public Reading sampleTracked(net.minecraft.world.WorldServer world, net.minecraft.util.math.BlockPos pos, net.minecraft.util.EnumFacing face, History history) {
        return provider.sample(world, pos, face);
    }

    static final ProbeModes<ProbeBlock> MODES = new ProbeModes<>();

    /** Secondary IDs remain available for saved worlds and as measurement providers. */
    public boolean primaryMode() { return !ProbeModes.secondary(instrument.id()); }

    final Instrument instrument;
    final Provider provider;
    final int interval;

    public ProbeBlock(Instrument instrument, Provider provider) { this(instrument, provider, 10); }

    public ProbeBlock(Instrument instrument, Provider provider, int interval) {
        super(Material.IRON);
        if (interval < 1) throw new IllegalArgumentException("Invalid interval");
        this.instrument = instrument;
        this.provider = provider;
        this.interval = interval;
        MODES.register(instrument.id(), this);
        setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH));
        setHardness(2);
        setSoundType(SoundType.METAL);
    }

    @Override protected BlockStateContainer createBlockState() { return new BlockStateContainer(this, FACING); }
    @Override public int getMetaFromState(IBlockState state) { return state.getValue(FACING).getIndex(); }
    @Override public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(FACING, EnumFacing.byIndex(meta));
    }
    @Override public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing side, float x,
            float y, float z, int meta, EntityLivingBase player, EnumHand hand) {
        return getDefaultState().withProperty(FACING, side);
    }
    @Override public IBlockState withRotation(IBlockState state, Rotation rotation) {
        return state.withProperty(FACING, rotation.rotate(state.getValue(FACING)));
    }
    @Override public IBlockState withMirror(IBlockState state, Mirror mirror) {
        return state.withProperty(FACING, mirror.mirror(state.getValue(FACING)));
    }
    @Override public boolean hasTileEntity(IBlockState state) { return true; }
    @Override public TileEntity createTileEntity(World world, IBlockState state) { return new ProbeBlockEntity(); }
    @Override public boolean isFullCube(IBlockState state) { return false; }
    @Override public boolean isOpaqueCube(IBlockState state) { return false; }
    protected boolean inline() { return false; }
    private static final class Parts {
        final AxisAlignedBB[] boxes;
        final AxisAlignedBB bounds;

        Parts(int[][] parts) {
            boxes = new AxisAlignedBB[parts.length];
            AxisAlignedBB joined = null;
            for (int i = 0; i < parts.length; i++) {
                int[] c = parts[i];
                boxes[i] = new AxisAlignedBB(c[0]/16d, c[1]/16d, c[2]/16d, c[3]/16d, c[4]/16d, c[5]/16d);
                joined = joined == null ? boxes[i] : joined.union(boxes[i]);
            }
            bounds = joined;
        }
    }

    private static final Housing.Cache<Parts> SHAPES = new Housing.Cache<>(Parts::new);

    private Parts parts(IBlockState state) {
        return SHAPES.get(instrument.id(), state.getValue(FACING).name());
    }

    // The legacy outline only accepts a single box. Use the union for that outline
    // but keep actual collisions and targeting exact, including the recessed edges.
    @Override public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return parts(state).bounds;
    }

    @Override public void addCollisionBoxToList(IBlockState state, World world, BlockPos pos, AxisAlignedBB area,
            java.util.List<AxisAlignedBB> result, net.minecraft.entity.Entity entity, boolean actual) {
        for (AxisAlignedBB box : parts(state).boxes) addCollisionBoxToList(pos, area, result, box);
    }

    @Override public RayTraceResult collisionRayTrace(IBlockState state, World world, BlockPos pos, Vec3d from, Vec3d to) {
        RayTraceResult nearest = null;
        for (AxisAlignedBB box : parts(state).boxes) {
            RayTraceResult hit = rayTrace(pos, from, to, box);
            if (hit != null && (nearest == null || from.squareDistanceTo(hit.hitVec) < from.squareDistanceTo(nearest.hitVec)))
                nearest = hit;
        }
        return nearest;
    }

    @Override public boolean canProvidePower(IBlockState state) { return true; }
    @Override public boolean hasComparatorInputOverride(IBlockState state) { return true; }
    @Override public int getComparatorInputOverride(IBlockState state, World world, BlockPos pos) {
        TileEntity meter = world.getTileEntity(pos);
        return meter instanceof ProbeBlockEntity ? ((ProbeBlockEntity) meter).signal : 0;
    }
    @Override public int getWeakPower(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing side) {
        TileEntity meter = world.getTileEntity(pos);
        return meter instanceof ProbeBlockEntity ? ((ProbeBlockEntity) meter).power(side) : 0;
    }
    @Override public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player,
            EnumHand hand, EnumFacing side, float x, float y, float z) {
        net.minecraft.item.ItemStack stack = player.getHeldItem(hand);
        if (hand != EnumHand.MAIN_HAND || reservedItem(stack))
            return false;
        TileEntity meter = world.getTileEntity(pos);
        if (!world.isRemote && meter instanceof ProbeBlockEntity) {
            ProbeBlockEntity probe = (ProbeBlockEntity) meter;
            probe.configure(player, stack.getItem() == net.minecraft.init.Items.PAPER && stack.hasDisplayName() ? stack.getDisplayName() : "");
        }
        return true;
    }
    @Override public void breakBlock(World world, BlockPos pos, IBlockState state) {
        super.breakBlock(world, pos, state);
        world.notifyNeighborsOfStateChange(pos, this, false);
        world.updateComparatorOutputLevel(pos, this);
    }
    private static boolean reservedItem(net.minecraft.item.ItemStack stack) {
        return stack.getItem() instanceof com.nstut.machinometry.forge.GaugeConfigurator
                || "create:display_link".equals(String.valueOf(stack.getItem().getRegistryName()));
    }
}
