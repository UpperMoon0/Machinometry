package com.nstut.machinometry.api;

import com.nstut.machinometry.core.RedstoneControl;
import java.lang.ref.WeakReference;
import java.math.BigDecimal;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ITickable;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.text.*;

public class ProbeBlockEntity extends TileEntity implements ITickable, ComputerReadings.Source {
    private Reading current = Reading.unavailable();
    private final History history = new History(60);
    private WeakReference<TileEntity> lastTarget = new WeakReference<>(null);
    private EnumFacing lastFace;
    protected final RedstoneControl control = createControl();
    protected RedstoneControl createControl() { return RedstoneControl.probe(); }
    private int powerMask;

    int power(EnumFacing side) {
        return (powerMask & (1 << side.getOpposite().ordinal())) != 0 ? 15 : 0;
    }

    protected boolean sampleOutput(long gameTime, boolean newSample) {
        return newSample ? control.sample(current.value(), current.scale(instrument()), current.available(), gameTime)
                : control.tick(gameTime);
    }

    private String legend = "";
    String legend() { return legend; }
    private boolean initialized;
    boolean powered;
    int signal;
    float previous = -1;
    private float needleTarget = -1;
    long changedAt;


    @Override public void update() {
        if (world != null && !world.isRemote && world.getBlockState(pos).getBlock() instanceof ProbeBlock)
            tick((ProbeBlock) world.getBlockState(pos).getBlock(), world.getBlockState(pos));
    }

    @Override public java.util.Map<String, Object> computerReading() {
        return control.annotate(ComputerReadings.probe(instrument(), current, history, control.percent()));
    }

    public Reading reading() { return current; }

    /** Server-side samples in the current uninterrupted series. */
    public int sampleCount() { return history.size(); }

    private Instrument instrument() { return ((ProbeBlock) world.getBlockState(pos).getBlock()).instrument; }

    void tick(ProbeBlock block, IBlockState state) {
        WorldServer server = (WorldServer) world;
        long now = server.getTotalWorldTime();
        boolean due = Math.floorMod(now + pos.hashCode(), block.interval) == 0;
        boolean changed = false;
        if (due) {
            EnumFacing face = state.getValue(ProbeBlock.FACING);
            BlockPos target = pos.offset(face.getOpposite());
            boolean loaded = server.isBlockLoaded(target);
            TileEntity machine = loaded ? server.getTileEntity(target) : null;
            if (lastFace != face || lastTarget.get() != machine) {
                history.add(Reading.unavailable());
                lastFace = face;
                lastTarget = new WeakReference<>(machine);
            }
            Reading next = loaded
                    ? sample(block, server, target, face) : Reading.unavailable();
            history.add(next);
            changed = !current.equals(next);
            current = next;
        }
        boolean outputChanged = sampleOutput(now, due);
        if (!outputChanged && (!due || (initialized && !changed))) return;
        if (outputChanged) markDirty();
        boolean notifyComparator = !initialized || signal != control.signal();
        signal = control.signal();
        int mask = 0;
        if (control.powered()) {
            for (EnumFacing face : EnumFacing.values())
                if (control.power(face.getName()) != 0) mask |= 1 << face.ordinal();
        }
        boolean notifyPower = !initialized || mask != powerMask;
        powerMask = mask;
        initialized |= due;
        powered = control.powered();
        if (notifyPower) server.notifyNeighborsOfStateChange(pos, block, false);
        if (notifyComparator) server.updateComparatorOutputLevel(pos, block);
        if (changed || notifyPower || notifyComparator)
            server.notifyBlockUpdate(pos, state, world.getBlockState(pos), 2);
    }

    protected Reading sample(ProbeBlock block, WorldServer server, BlockPos target, EnumFacing face) {
        return block.provider.sample(server, target, face);
    }

    public ITextComponent display() {
        if (!current.available()) return new TextComponentTranslation("machinometry.unavailable");
        String amount = current.value().toPlainString();
        if (current.capacity().signum() > 0) amount += " / " + current.capacity().toPlainString();
        return new TextComponentString(amount + " " + instrument().unitFor(current.capacity().signum() > 0 ? current.capacity() : current.value()));
    }

    void configure(EntityPlayer player, String name) {
        if (!player.capabilities.allowEdit) return;
        if (name.isEmpty()) {
            com.nstut.machinometry.core.RedstoneMenu.open(player, this, control);
            return;
        }
        String message = control.configure(name);
        markDirty();
        player.sendStatusMessage(new TextComponentString(message), true);
    }

    public void inspect(EntityPlayer player) {
        if (player.isSneaking() && player.capabilities.allowEdit) {
            control.cycle();
            markDirty();
        }
        player.sendStatusMessage(new TextComponentTranslation("machinometry.inspect", display(),
                history.size() == 0 ? "—" : history.summary(), control.describe()), true);
    }

    @Override public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        saveConfig(tag);
        return super.writeToNBT(tag);
    }

    @Override public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        read(tag);
    }

    @Override public NBTTagCompound getUpdateTag() { return super.writeToNBT(sync()); }

    @Override public SPacketUpdateTileEntity getUpdatePacket() {
        return new SPacketUpdateTileEntity(pos, 0, sync());
    }

    @Override public void onDataPacket(NetworkManager network, SPacketUpdateTileEntity packet) {
        read(packet.getNbtCompound());
    }

    NBTTagCompound sync() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("PowerMask", powerMask);
        tag.setInteger("Signal", signal);
        tag.setBoolean("Available", current.available());
        tag.setBoolean("Powered", powered);
        if (current.available()) {
            tag.setString("Value", current.value().toString());
            tag.setString("Capacity", current.capacity().toString());
        }
        return tag;
    }

    float needle(float partial) {
        float target = needleTarget;
        if (previous < 0 || target < 0) return target;
        float t = Math.max(0, Math.min(1, (world.getTotalWorldTime() - changedAt + partial) / 5f));
        return previous + (target - previous) * t * t * (3 - 2 * t);
    }

    void saveConfig(NBTTagCompound tag) {
        tag.setInteger("Threshold", control.percent());
        tag.setString("RedstoneControl", control.save());
    }
    void read(NBTTagCompound tag) {
        if (tag.hasKey("RedstoneControl") || tag.hasKey("Threshold"))
            control.load(tag.getString("RedstoneControl"), tag.hasKey("Threshold") ? tag.getInteger("Threshold") : 100);
        if (world != null && world.isRemote && tag.hasKey("Available")) {
            powered = tag.getBoolean("Powered");
            powerMask = tag.getInteger("PowerMask");
            signal = tag.getInteger("Signal");
            previous = needle(0);
            changedAt = world.getTotalWorldTime();
            current = tag.getBoolean("Available")
                    ? Reading.of(new BigDecimal(tag.getString("Value")), new BigDecimal(tag.getString("Capacity")))
                    : Reading.unavailable();
            needleTarget = current.needle(instrument());
            String unit = instrument().unitFor(current.value());
            if (!current.available()) legend = "";
            else {
                String number = current.value().toPlainString();
                if (number.length() > 7) number = current.value()
                        .round(new java.math.MathContext(3)).stripTrailingZeros().toString();
                legend = number + " " + unit;
            }
        }
    }
}
