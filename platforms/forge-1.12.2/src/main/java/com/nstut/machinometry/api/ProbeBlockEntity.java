package com.nstut.machinometry.api;

import com.nstut.machinometry.core.RedstoneControl;
import com.nstut.machinometry.core.MountSelection;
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

public class ProbeBlockEntity extends TileEntity implements MountSelection.Panel, ITickable, ComputerReadings.Source, com.nstut.machinometry.core.RedstoneControl.Target {
    private final MountSelection mount = new MountSelection();
    private boolean offsetVisual;
    @Override public boolean isOffset() {
        return world != null && world.isRemote ? offsetVisual : MountSelection.Panel.super.isOffset();
    }
    @Override public MountSelection mount() { return mount; }
    private final History.Face faceText = new History.Face();
    private final ProbeModes.Selection mode = new ProbeModes.Selection();

    public ProbeBlock activeProbe() {
        ProbeBlock housing = (ProbeBlock) world.getBlockState(pos).getBlock();
        return ProbeBlock.MODES.resolve(housing.instrument.id(), mode.id(), housing);
    }

    public String cycleMode() {
        if (isOffset()) return "Select the reading before linking an offset panel";
        if (!mode.advance(ProbeBlock.MODES, instrument().id(), control)) return "Single reading";
        mountChanged();
        markDirty();
        String id = instrument().id();
        return "Mode: " + id.substring(id.indexOf(':') + 1).replace('_', ' ') + " [" + instrument().unit() + "]";
    }

    private boolean resample;
    @Override public void mountChanged() {
        initialized = false;
        lastFace = null;
        current = Reading.unavailable();
        history.add(current);
        sampleTick = Long.MIN_VALUE;
        targetLoaded = false;
        resample = true;
    }

    /** Check the same machine and port as bind without changing any saved selection. */
    public boolean canBind(BlockPos target, EnumFacing face) {
        return tryBind(target, face, false);
    }

    public boolean bind(BlockPos target, EnumFacing face) {
        return tryBind(target, face, true);
    }

    private boolean tryBind(BlockPos target, EnumFacing face, boolean commit) {
        if (control.isFlow() || face == null || world == null || world.isRemote
                || !MountSelection.within(pos.getX(), pos.getY(), pos.getZ(), target.getX(), target.getY(), target.getZ())
                || !world.isBlockLoaded(target)) return false;
        TileEntity machine = world.getTileEntity(target);
        if (machine == null || machine instanceof RedstoneControl.Target) return false;
        ProbeBlock block = activeProbe();
        if (!block.acceptsTarget((net.minecraft.world.WorldServer) world, target, face)) return false;
        Object identity = block.sampleIdentity((net.minecraft.world.WorldServer) world, target, face);
        if (identity == null) return false;
        if (!commit) return true;
        mount.select(target.getX(), target.getY(), target.getZ(), face.ordinal(),
                world.getBlockState(target).getBlock().getRegistryName().toString(), identity,
                identity == machine ? HostIdentity.bind(machine) : "");
        mount.trackChunk(world.getChunkProvider().getLoadedChunk(target.getX() >> 4, target.getZ() >> 4));
        if (identity instanceof MountSelection.Part) machine.markDirty();
        mountChanged();
        markDirty();
        return true;
    }

    @Override public com.nstut.machinometry.core.RedstoneControl control() { return control; }

    private long sampleTick = Long.MIN_VALUE;
    private int sampleInterval;
    private boolean targetLoaded;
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
    String legend() { return faceText.text.isEmpty() ? legend : faceText.text; }
    private boolean initialized;
    boolean powered;
    int signal;
    float previous = -1;
    private float needleTarget = -1;
    // Server time synchronizations can jump by more than the whole sweep on a slow client.
    private int sweepTicks;


    @Override public void update() {
        if (world == null) return;
        if (world.isRemote) {
            if (sweepTicks < 5) sweepTicks++;
        } else if (world.getBlockState(pos).getBlock() instanceof ProbeBlock)
            tick((ProbeBlock) world.getBlockState(pos).getBlock(), world.getBlockState(pos));
    }

    @Override public java.util.Map<String, Object> computerReading() {
        return control.annotate(ComputerReadings.probe(instrument(), current, history, control.percent(),
                sampleTick, sampleInterval, targetLoaded));
    }

    public Reading reading() { return current; }

    /** Server-side samples in the current uninterrupted series. */
    public int sampleCount() { return history.size(); }

    private int displayedWindow = 1;
    private boolean displayAlarm;

    private Instrument instrument() {
        Instrument dial = activeProbe().instrument;
        if (!control.isFlow() || displayedWindow != 1) return dial;
        return new Instrument(dial.id(), dial.unit().replace("/s", "/t"), dial.fullScale());
    }

    int rateColor() {
        if (displayAlarm) return 0xFFFF8666;
        if (!current.available()) return 0xFFFFCC63;
        return current.value().signum() == 0 ? 0xFFCEDAEA : 0xFF68FFE0;
    }


    void tick(ProbeBlock block, IBlockState state) {
        WorldServer server = (WorldServer) world;
        long now = server.getTotalWorldTime();
        if (!initialized && mode.recover(ProbeBlock.MODES, block.instrument.id(), control)) markDirty();
        ProbeBlock reader = mode.id().isEmpty() ? block : activeProbe();
        boolean due = resample || Math.floorMod(now + pos.hashCode(), reader.interval) == 0;
        resample = false;
        boolean changed = false;
        if (due) {
            EnumFacing face = state.getValue(ProbeBlock.FACING);
            BlockPos target = pos.offset(face.getOpposite());
            boolean offset = !control.isFlow() && isOffset();
            if (offset) {
                target = new BlockPos(mount.x(), mount.y(), mount.z());
                face = EnumFacing.values()[mount.face()];
            }
            boolean loaded = !control.isFlow() && (!offset || mount.reachable(pos.getX(), pos.getY(), pos.getZ()))
                    && server.isBlockLoaded(target);
            TileEntity machine = loaded ? server.getTileEntity(target) : null;
            if (!offset && machine instanceof RedstoneControl.Target) loaded = false;
            if (offset) {
                if (loaded) mount.trackChunk(world.getChunkProvider().getLoadedChunk(target.getX() >> 4, target.getZ() >> 4));
                if (!loaded) mount.unloaded();
                else if (!mount.matches(machine == null || machine instanceof RedstoneControl.Target ? null
                        : reader.sampleIdentity(server, target, face),
                        server.getBlockState(target).getBlock().getRegistryName().toString(), HostIdentity.read(machine))) {
                    loaded = false;
                    machine = null;
                    markDirty();
                }
            }
            if (lastFace != face || lastTarget.get() != machine) {
                history.add(Reading.unavailable());
                lastFace = face;
                lastTarget = new WeakReference<>(machine);
            }
            Reading next = control.isFlow() || loaded
                    ? sample(reader, server, target, face) : Reading.unavailable();
            sampleTick = now;
            sampleInterval = reader.interval;
            targetLoaded = loaded || (!control.isFlow() && server.isBlockLoaded(target));
            if (control.isFlow()) history.add(next);
            else history.add(next, now, sampleInterval);
            changed = !current.equals(next) || displayedWindow != control.window();
            displayedWindow = control.window();
            current = next;
            if (faceText.pinned || !faceText.text.isEmpty()) changed |= faceText.refresh(history, instrument(), now);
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
        boolean alarmChanged = powered != control.powered();
        powered = control.powered();
        if (notifyPower) server.notifyNeighborsOfStateChange(pos, block, false);
        if (notifyComparator) server.updateComparatorOutputLevel(pos, block);
        if (changed || alarmChanged || notifyPower || notifyComparator)
            server.notifyBlockUpdate(pos, state, world.getBlockState(pos), 2);
    }

    protected Reading sample(ProbeBlock block, WorldServer server, BlockPos target, EnumFacing face) {
        return block.sampleTracked(server, target, face, history);
    }

    public ITextComponent display() {
        if (!current.available()) return new TextComponentTranslation(current.warming() ? "machinometry.warming" : "machinometry.unavailable");
        return new TextComponentString(DialDetail.fullReading(current, instrument()));
    }

    void configure(EntityPlayer player, String name) {
        if (!player.capabilities.allowEdit) return;
        if (name.isEmpty() && !control.isFlow() && player.getHeldItemMainhand().getItem() == net.minecraft.init.Items.COMPASS) {
            if (!player.isSpectator() && world.isBlockModifiable(player, pos))
                player.sendStatusMessage(new TextComponentString(cycleMode()), true);
            return;
        }
        if (name.isEmpty() && !control.isFlow() && player.getHeldItemMainhand().getItem() == net.minecraft.init.Items.CLOCK) {
            if (!player.isSpectator() && world.isBlockModifiable(player, pos))
                player.sendStatusMessage(new TextComponentString(history.inspection(instrument())), true);
            return;
        }
        if (name.isEmpty()) {
            com.nstut.machinometry.core.RedstoneMenu.open(player, this, control);
            return;
        }
        if (player.isSpectator() || !world.isBlockModifiable(player, pos)) return;
        String message = control.isFlow() ? null : faceText.configure(name, instrument());
        if (message == null) message = control.configure(name);
        markDirty();
        player.sendStatusMessage(new TextComponentString(message), true);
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
        if (!faceText.text.isEmpty()) tag.setString("FaceMetric", faceText.text);
        if (!mode.id().isEmpty()) tag.setString("ProbeMode", mode.id());
        tag.setBoolean("OffsetVisual", isOffset());
        tag.setInteger("PowerMask", powerMask);
        tag.setInteger("Signal", signal);
        tag.setBoolean("Available", current.available());
        tag.setBoolean("Warming", current.warming());
        tag.setBoolean("Powered", powered);
        if (control.isFlow()) {
            tag.setInteger("RateWindow", displayedWindow);
            tag.setBoolean("RateAlarm", control.powered());
        }
        if (current.available()) {
            tag.setString("Value", current.value().toString());
            tag.setString("Capacity", current.capacity().toString());
        }
        return tag;
    }

    float needle(float partial) {
        float target = needleTarget;
        if (previous < 0 || target < 0) return target;
        float t = Math.max(0, Math.min(1, (sweepTicks + partial) / 5f));
        return previous + (target - previous) * t * t * (3 - 2 * t);
    }

    void saveConfig(NBTTagCompound tag) {
        if (faceText.pinned) tag.setString("PinnedMetric", "1");
        mode.save(tag::setString);
        if (isOffset()) tag.setString("OffsetMount", mount.save());
        tag.setInteger("Threshold", control.percent());
        tag.setString("RedstoneControl", control.save());
    }
    void read(NBTTagCompound tag) {
        faceText.pinned = "1".equals(tag.getString("PinnedMetric"));
        faceText.text = tag.getString("FaceMetric");
        mode.load(tag::getString);
        if (!control.isFlow()) mount.load(tag.getString("OffsetMount"));
        if (tag.hasKey("RedstoneControl") || tag.hasKey("Threshold"))
            control.load(tag.getString("RedstoneControl"), tag.hasKey("Threshold") ? tag.getInteger("Threshold") : 100);
        if (world != null && world.isRemote && tag.hasKey("Available")) {
            if (offsetVisual != tag.getBoolean("OffsetVisual")) {
                offsetVisual = !offsetVisual;
                world.markBlockRangeForRenderUpdate(pos, pos);
            }
            powered = tag.getBoolean("Powered");
            powerMask = tag.getInteger("PowerMask");
            signal = tag.getInteger("Signal");
            previous = needle(0);
            sweepTicks = 0;
            displayedWindow = tag.getInteger("RateWindow");
            displayAlarm = tag.getBoolean("RateAlarm");
            current = tag.getBoolean("Available")
                    ? Reading.of(new BigDecimal(tag.getString("Value")), new BigDecimal(tag.getString("Capacity")))
                    : tag.getBoolean("Warming") ? Reading.warmingUp() : Reading.unavailable();
            Instrument dial = instrument();
            needleTarget = current.needle(dial);
            legend = DialDetail.legend(current, dial);
        }
    }
}
