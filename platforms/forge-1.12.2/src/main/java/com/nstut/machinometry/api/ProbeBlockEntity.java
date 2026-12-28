package com.nstut.machinometry.api;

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
    // Compare the source's weak handle, never retain the machine itself.
    private WeakReference<?> mirroredTarget;
    private long lastLocalPoll = Long.MIN_VALUE;
    private String identity = "";
    private String sourceId = "";
    private BlockPos sourcePos;
    private int threshold = 100;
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
        return ComputerReadings.probe(instrument(), current, history, threshold);
    }

    public Reading reading() { return current; }

    /** Server-side samples in the current uninterrupted series. */
    public int sampleCount() { return history.size(); }

    private Instrument instrument() { return ((ProbeBlock) world.getBlockState(pos).getBlock()).instrument; }

    void tick(ProbeBlock block, IBlockState state) {
        WorldServer server = (WorldServer) world;
        long now = server.getTotalWorldTime();
        if (Math.floorMod(now + pos.hashCode(), block.interval) != 0) return;
        EnumFacing face = state.getValue(ProbeBlock.FACING);
        BlockPos target = sourcePos != null ? sourcePos : pos.offset(face.getOpposite());
        boolean loaded = (sourcePos == null || inRange(target)) && server.isBlockLoaded(target);
        TileEntity machine = loaded ? server.getTileEntity(target) : null;
        if (lastFace != face || lastTarget.get() != machine) {
            history.add(Reading.unavailable());
            lastFace = face;
            lastTarget = new WeakReference<>(machine);
        }
        Reading next;
        if (sourcePos != null) {
            ProbeBlockEntity source = machine instanceof ProbeBlockEntity ? (ProbeBlockEntity) machine : null;
            WeakReference<?> observed = source == null ? null : source.lastTarget;
            if (mirroredTarget != observed) {
                history.add(Reading.unavailable());
                mirroredTarget = observed;
            }
            next = source != null && source.sourcePos == null && sourceId.equals(source.identity)
                    && PanelLink.fresh(source.lastLocalPoll, now, block.interval)
                    && instrument().id().equals(source.instrument().id())
                    ? source.reading() : Reading.unavailable();
        } else {
            next = loaded
                    ? sample(block, server, target, face) : Reading.unavailable();
            lastLocalPoll = now;
        }
        history.add(next);
        boolean changed = !current.equals(next);
        boolean alarm = next.alarm(block.instrument, threshold);
        boolean notifyPower = !initialized || powered != alarm;
        if (!changed && !notifyPower) return;
        int output = changed ? next.signal(block.instrument) : signal;
        boolean notifyComparator = !initialized || signal != output;
        // A loaded circuit can retain the old signal even when the target vanished.
        // Publish both values before callbacks can query this tile again.
        initialized = true;
        current = next;
        powered = alarm;
        signal = output;
        if (notifyPower) server.notifyNeighborsOfStateChange(pos, block, false);
        if (notifyComparator) server.updateComparatorOutputLevel(pos, block);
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

    /** Bind a receiver to one installed local instrument. Never traverse a chain. */
    public boolean mirrorFrom(ProbeBlockEntity source) {
        if (source == null || world == null || world.isRemote || source.world != world
                || source.sourcePos != null || sourcePos != null) return false;
        BlockPos p = source.pos;
        if (!inRange(p) || !world.isBlockLoaded(p) || world.getTileEntity(p) != source
                || !world.isBlockLoaded(pos) || world.getTileEntity(pos) != this
                || instrument().id().startsWith("machinometry:")
                || !instrument().id().equals(source.instrument().id())) return false;
        if (source.identity.isEmpty()) {
            source.identity = java.util.UUID.randomUUID().toString();
            source.markDirty();
        }
        lastLocalPoll = Long.MIN_VALUE;
        identity = "";
        sourceId = source.identity;
        sourcePos = p;
        history.add(Reading.unavailable());
        markDirty();
        return true;
    }

    private boolean inRange(BlockPos p) {
        return PanelLink.withinRange((long) p.getX() - pos.getX(),
                (long) p.getY() - pos.getY(), (long) p.getZ() - pos.getZ());
    }

    public void inspect(EntityPlayer player) {
        if (player.getHeldItemMainhand().getItem() == net.minecraft.init.Items.COMPASS
                && player.capabilities.allowEdit && !instrument().id().startsWith("machinometry:")) {
            String key;
            if (sourcePos != null) {
                PanelLink.cancel(player);
                lastLocalPoll = Long.MIN_VALUE;
                sourcePos = null;
                sourceId = "";
                history.add(Reading.unavailable());
                markDirty();
                key = "machinometry.local";
            } else {
                ProbeBlockEntity first = (ProbeBlockEntity) PanelLink.select(player, this, world.getTotalWorldTime());
                if (first == null) key = "machinometry.select";
                else if (first == this) key = "machinometry.cancel";
                else key = mirrorFrom(first) ? "machinometry.link" : "machinometry.reject";
            }
            player.sendStatusMessage(new TextComponentTranslation(key), true);
            return;
        }
        if (player.isSneaking()) {
            threshold = (threshold + 10) % 110;
            markDirty();
        }
        player.sendStatusMessage(new TextComponentTranslation("machinometry.inspect", display(),
                history.size() == 0 ? "—" : history.summary(), threshold,
                sourcePos == null ? "" : " @ " + sourcePos.getX() + ", " + sourcePos.getY() + ", " + sourcePos.getZ()), true);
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
        tag.setInteger("Threshold", threshold);
        if (!identity.isEmpty()) tag.setString("PanelId", identity);
        if (sourcePos != null) {
            tag.setString("SourceId", sourceId);
            tag.setInteger("SourceX", sourcePos.getX());
            tag.setInteger("SourceY", sourcePos.getY());
            tag.setInteger("SourceZ", sourcePos.getZ());
        }
    }
    void read(NBTTagCompound tag) {
        if (tag.hasKey("Threshold")) threshold = Math.max(0, Math.min(100, tag.getInteger("Threshold")));
        lastLocalPoll = Long.MIN_VALUE;
        identity = tag.getString("PanelId");
        sourceId = tag.getString("SourceId");
        sourcePos = sourceId.isEmpty() ? null : new BlockPos(tag.getInteger("SourceX"),
                tag.getInteger("SourceY"), tag.getInteger("SourceZ"));
        if (world != null && world.isRemote && tag.hasKey("Available")) {
            powered = tag.getBoolean("Powered");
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
