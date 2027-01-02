package com.nstut.machinometry.forge;

import com.nstut.machinometry.api.*;
import com.nstut.machinometry.core.InstrumentKind;
import com.nstut.machinometry.core.RateTracker;
import com.nstut.machinometry.core.RedstoneControl;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.*;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.*;
import net.minecraft.world.*;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.energy.*;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.GameRegistry;
import net.minecraftforge.items.*;

@Mod(modid = "machinometry", name = "Machinometry", version = "0.1.2", acceptedMinecraftVersions = "[1.12.2]")
@Mod.EventBusSubscriber(modid = "machinometry")
public final class MachinometryForge {
    @Mod.EventHandler
    public void computers(net.minecraftforge.fml.common.event.FMLInitializationEvent event) {
        if (net.minecraftforge.fml.common.Loader.isModLoaded("computercraft")) MeterPeripheral.register();
        if (net.minecraftforge.fml.common.Loader.isModLoaded("opencomputers")) MeterDriver.register();
    }

    public static final List<Block> METERS = new ArrayList<>();

    public static final Item CONFIGURATOR = new GaugeConfigurator();
    private static final CreativeTabs INSTRUMENTS = new CreativeTabs("machinometry") {
        @Override public ItemStack createIcon() { return new ItemStack(METERS.get(0)); }

        @Override public void displayAllRelevantItems(NonNullList<ItemStack> items) {
            items.add(new ItemStack(CONFIGURATOR));
            for (Block block : METERS) items.add(new ItemStack(block));
            net.minecraftforge.fml.common.registry.ForgeRegistries.BLOCKS.getValuesCollection().stream()
                    .filter(block -> block instanceof ProbeBlock && !(block instanceof Meter) && ((ProbeBlock) block).primaryMode())
                    .sorted(java.util.Comparator.comparing(block -> block.getRegistryName().toString()))
                    .map(ItemStack::new).filter(stack -> !stack.isEmpty()).forEach(items::add);
        }
    };

    @SubscribeEvent public static void blocks(RegistryEvent.Register<Block> event) {
        GameRegistry.registerTileEntity(ProbeBlockEntity.class, new ResourceLocation("machinometry", "probe"));
        GameRegistry.registerTileEntity(FlowMeterBlockEntity.class, new ResourceLocation("machinometry", "flow"));
        for (InstrumentKind kind : InstrumentKind.values()) {
            Block block = new Meter(kind).setRegistryName("machinometry", kind.id())
                    .setTranslationKey("machinometry." + kind.id()).setCreativeTab(CreativeTabs.REDSTONE);
            event.getRegistry().register(block);
            METERS.add(block);
        }
    }

    @SubscribeEvent public static void items(RegistryEvent.Register<Item> event) {
        event.getRegistry().register(CONFIGURATOR);
        for (Block block : METERS) {
            event.getRegistry().register(new ItemBlock(block).setRegistryName(block.getRegistryName()));
        }
    }

    private static Instrument dial(InstrumentKind kind) {
        String unit = kind.unit() == InstrumentKind.Unit.ITEM ? "items"
                : kind.unit() == InstrumentKind.Unit.FLUID ? "mB" : "FE";
        return new Instrument("machinometry:" + kind.id(), unit + (kind.isFlowMeter() ? "/s" : ""),
                BigDecimal.valueOf(kind.unit() == InstrumentKind.Unit.ITEM ? 64 : 1000));
    }

    private static class Meter extends ProbeBlock {
        @Override public boolean acceptsTarget(WorldServer level, BlockPos pos, EnumFacing side) {
            TileEntity target = level.getTileEntity(pos);
            if (target == null) return false;
            switch (kind) {
                case INVENTORY_GAUGE: return target.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, side) != null;
                case TANK_GAUGE: return target.getCapability(CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY, side) != null;
                case ENERGY_GAUGE: return target.getCapability(CapabilityEnergy.ENERGY, side) != null;
                default: return false;
            }
        }

        final InstrumentKind kind;
        Meter(InstrumentKind kind) {
            super(dial(kind), (level, target, side) -> gauge(kind, level, target, side), kind.isFlowMeter() ? 1 : 5);
            this.kind = kind;
        }
        @Override public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing side,
                float x, float y, float z, int meta, EntityLivingBase player, EnumHand hand) {
            return getDefaultState().withProperty(FACING, side);
        }
        @Override public TileEntity createTileEntity(World world, IBlockState state) {
            return kind.isFlowMeter() ? new FlowMeterBlockEntity() : new ProbeBlockEntity();
        }
        @Override protected boolean inline() { return kind.isFlowMeter(); }
    }

    private static Reading gauge(InstrumentKind kind, WorldServer level, BlockPos pos, EnumFacing side) {
        TileEntity target = level.getTileEntity(pos);
        if (target == null || target.isInvalid()) return Reading.unavailable();
        long amount = 0, capacity = 0;
        switch (kind) {
            case INVENTORY_GAUGE:
                IItemHandler items = target.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, side);
                if (items == null) break;
                for (int i = 0; i < items.getSlots(); i++) {
                    amount += items.getStackInSlot(i).getCount();
                    capacity += items.getSlotLimit(i);
                }
                return Reading.of(amount, capacity);
            case TANK_GAUGE:
                IFluidHandler fluids = target.getCapability(CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY, side);
                if (fluids == null) break;
                for (IFluidTankProperties tank : fluids.getTankProperties()) {
                    FluidStack stored = tank.getContents();
                    amount += stored == null ? 0 : stored.amount;
                    if (tank.getCapacity() < 0) return Reading.unavailable();
                    capacity += tank.getCapacity();
                }
                return Reading.of(amount, capacity);
            case ENERGY_GAUGE:
                IEnergyStorage energy = target.getCapability(CapabilityEnergy.ENERGY, side);
                if (energy != null && energy.getMaxEnergyStored() >= 0) return Reading.of(energy.getEnergyStored(), energy.getMaxEnergyStored());
                break;
            default: break;
        }
        return Reading.unavailable();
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

        private InstrumentKind kind() { return ((Meter) world.getBlockState(pos).getBlock()).kind; }
        private EnumFacing outputDirection() {
            if (world == null || isInvalid() || !world.isBlockLoaded(pos) || world.getTileEntity(pos) != this) return EnumFacing.NORTH;
            return world.getBlockState(pos).getValue(ProbeBlock.FACING);
        }
        private EnumFacing inputDirection() { return outputDirection().getOpposite(); }

        private void record(long amount) {
            if (amount <= 0) return;
            rateTracker.recordCommitted(amount, world.getTotalWorldTime());
            markDirty();
        }

        @Override public void update() {
            if (world != null && !world.isRemote) rateTracker.tick(world.getTotalWorldTime());
            super.update();
        }

        @Override protected Reading sample(ProbeBlock block, WorldServer server, BlockPos pos, EnumFacing side) {
            int ticks = control.window();
            return rateTracker.ready(ticks) ? Reading.of(rateTracker.reading(ticks)) : Reading.warmingUp();
        }

        @Override public ITextComponent display() {
            String unit = kind().unit() == InstrumentKind.Unit.ITEM ? "items"
                    : kind().unit() == InstrumentKind.Unit.FLUID ? "mB" : "FE";
            return new TextComponentTranslation("machinometry.legacy_flow", super.display(),
                    rateTracker.tenSecondRate(), rateTracker.total())
                    .appendText(" | " + rateTracker.lastTick() + " " + unit + "/t");
        }

        @Override public NBTTagCompound writeToNBT(NBTTagCompound tag) {
            tag.setLong("TotalTransferred", rateTracker.total());
            return super.writeToNBT(tag);
        }

        @Override public void readFromNBT(NBTTagCompound tag) {
            super.readFromNBT(tag);
            rateTracker.restoreTotal(tag.getLong("TotalTransferred"));
            rateTracker.resetRates();
        }

        @Override public boolean hasCapability(Capability<?> cap, EnumFacing side) {
            return side != null && world != null && !isInvalid() && world.isBlockLoaded(pos)
                    && world.getBlockState(pos).getBlock() instanceof Meter && getCapability(cap, side) != null
                    || super.hasCapability(cap, side);
        }

        @Override
        public <T> T getCapability(Capability<T> capability, @Nullable EnumFacing side) {
            if (side != null && world != null && !isInvalid() && world.isBlockLoaded(pos) && world.getBlockState(pos).getBlock() instanceof Meter) {
                boolean input = side == inputDirection();
                boolean output = side == outputDirection();
                InstrumentKind kind = kind();
                if (kind == InstrumentKind.ITEM_FLOW && capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY) {
                    if (input) return CapabilityItemHandler.ITEM_HANDLER_CAPABILITY.cast(itemInput);
                    if (output) return CapabilityItemHandler.ITEM_HANDLER_CAPABILITY.cast(itemOutput);
                }
                if (kind == InstrumentKind.FLUID_FLOW && capability == CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY) {
                    if (input) return CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY.cast(fluidInput);
                    if (output) return CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY.cast(fluidOutput);
                }
                if (kind == InstrumentKind.ENERGY_FLOW && capability == CapabilityEnergy.ENERGY) {
                    if (input) return CapabilityEnergy.ENERGY.cast(energyInput);
                    if (output) return CapabilityEnergy.ENERGY.cast(energyOutput);
                }
            }
            return super.getCapability(capability, side);
        }

        private <T> T neighbor(Capability<T> capability, EnumFacing direction) {
            BlockPos adjacent = pos.offset(direction);
            if (world == null || isInvalid() || !world.isBlockLoaded(pos) || world.getTileEntity(pos) != this || !world.isBlockLoaded(adjacent)) return null;
            TileEntity blockEntity = world.getTileEntity(adjacent);
            if (blockEntity == null || blockEntity instanceof FlowMeterBlockEntity) return null;
            return blockEntity.getCapability(capability, direction.getOpposite());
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
                    int offered = stack.getCount();
                    ItemStack remainder = h.insertItem(slot, stack, simulate);
                    if (!simulate) record(offered - remainder.getCount());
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
            @Override public IFluidTankProperties[] getTankProperties() {
                if (forwarding) return new IFluidTankProperties[0];
                forwarding = true;
                try {
                    IFluidHandler h = target();
                    return h == null ? new IFluidTankProperties[0] : h.getTankProperties();
                } finally {
                    forwarding = false;
                }
            }
            @Override public int fill(FluidStack resource, boolean action) {
                if (forwarding) return 0;
                forwarding = true;
                try {
                    if (!inputSide) return 0;
                    IFluidHandler h = target(); if (h == null) return 0;
                    int moved = h.fill(resource, action); if (action) record(moved); return moved;
                } finally {
                    forwarding = false;
                }
            }
            @Override public FluidStack drain(FluidStack resource, boolean action) {
                if (forwarding) return null;
                forwarding = true;
                try {
                    if (inputSide) return null;
                    IFluidHandler h = target(); if (h == null) return null;
                    FluidStack moved = h.drain(resource, action); if (action && moved != null) record(moved.amount); return moved;
                } finally {
                    forwarding = false;
                }
            }
            @Override public FluidStack drain(int maxDrain, boolean action) {
                if (forwarding) return null;
                forwarding = true;
                try {
                    if (inputSide) return null;
                    IFluidHandler h = target(); if (h == null) return null;
                    FluidStack moved = h.drain(maxDrain, action); if (action && moved != null) record(moved.amount); return moved;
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
