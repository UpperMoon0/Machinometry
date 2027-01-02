package com.nstut.machinometry.api;

import com.nstut.machinometry.core.RedstoneControl;
import com.nstut.machinometry.core.MountSelection;
import java.lang.ref.WeakReference;
import java.math.BigDecimal;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.ITickableTileEntity;
import net.minecraft.tileentity.TileEntityType;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.server.ServerWorld;
import net.minecraft.block.BlockState;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SUpdateTileEntityPacket;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.text.*;
import com.nstut.machinometry.forge.MachinometryForge;

public class ProbeBlockEntity extends TileEntity implements MountSelection.Panel, ITickableTileEntity, ComputerReadings.Source, com.nstut.machinometry.core.RedstoneControl.Target {
    private final MountSelection mount = new MountSelection();
    @Override public MountSelection mount() { return mount; }
    private final History.Face faceText = new History.Face();
    private final ProbeModes.Selection mode = new ProbeModes.Selection();

    public ProbeBlock activeProbe() {
        ProbeBlock housing = (ProbeBlock) getBlockState().getBlock();
        return ProbeBlock.MODES.resolve(housing.instrument.id(), mode.id(), housing);
    }

    public String cycleMode() {
        if (isOffset()) return "Select the reading before linking an offset panel";
        if (!mode.advance(ProbeBlock.MODES, instrument().id(), control)) return "Single reading";
        mountChanged();
        setChanged();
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
    public boolean canBind(BlockPos target, Direction face) {
        return tryBind(target, face, false);
    }

    public boolean bind(BlockPos target, Direction face) {
        return tryBind(target, face, true);
    }

    private boolean tryBind(BlockPos target, Direction face, boolean commit) {
        if (control.isFlow() || face == null || level == null || level.isClientSide
                || !MountSelection.within(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), target.getX(), target.getY(), target.getZ())
                || !level.hasChunkAt(target)) return false;
        TileEntity machine = level.getBlockEntity(target);
        if (machine == null || machine instanceof RedstoneControl.Target) return false;
        ProbeBlock block = activeProbe();
        if (!block.acceptsTarget((net.minecraft.world.server.ServerWorld) level, target, face)) return false;
        Object identity = block.sampleIdentity((net.minecraft.world.server.ServerWorld) level, target, face);
        if (identity == null) return false;
        if (!commit) return true;
        mount.select(target.getX(), target.getY(), target.getZ(), face.ordinal(),
                level.getBlockState(target).getBlock().getRegistryName().toString(), identity,
                identity == machine ? HostIdentity.bind(machine) : "");
        mount.trackChunk(level.getChunkAt(target));
        if (identity instanceof MountSelection.Part) machine.setChanged();
        mountChanged();
        setChanged();
        return true;
    }

    @Override public com.nstut.machinometry.core.RedstoneControl control() { return control; }

    private long sampleTick = Long.MIN_VALUE;
    private int sampleInterval;
    private boolean targetLoaded;
    private Reading current = Reading.unavailable();
    private final History history = new History(60);
    private WeakReference<TileEntity> lastTarget = new WeakReference<>(null);
    private Direction lastFace;
    protected final RedstoneControl control = createControl();
    protected RedstoneControl createControl() { return RedstoneControl.probe(); }
    private int powerMask;

    int power(Direction side) {
        return (powerMask & (1 << side.getOpposite().ordinal())) != 0 ? 15 : 0;
    }

    protected boolean sampleOutput(long gameTime, boolean newSample) {
        return newSample ? control.sample(current.value(), current.scale(instrument()), current.available(), gameTime)
                : control.tick(gameTime);
    }

    private String legend = "";
    String legend() { return faceText.text.isEmpty() ? legend : faceText.text; }
    private boolean initialized;
    int signal;
    float previous = -1;
    private float needleTarget = -1;
    // Server time synchronizations can jump by more than the whole sweep on a slow client.
    private int sweepTicks;

    public ProbeBlockEntity() { this(MachinometryForge.TYPE.get()); }
    protected ProbeBlockEntity(TileEntityType<?> type) { super(type); }

    @Override public void tick() {
        if (level == null) return;
        if (level.isClientSide) {
            if (sweepTicks < 5) sweepTicks++;
        } else if (getBlockState().getBlock() instanceof ProbeBlock)
            tick((ProbeBlock) getBlockState().getBlock(), getBlockState());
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


    void tick(ProbeBlock block, BlockState state) {
        ServerWorld server = (ServerWorld) level;
        long now = server.getGameTime();
        if (!initialized && mode.recover(ProbeBlock.MODES, block.instrument.id(), control)) setChanged();
        ProbeBlock reader = mode.id().isEmpty() ? block : activeProbe();
        boolean due = resample || Math.floorMod(now + worldPosition.hashCode(), reader.interval) == 0;
        resample = false;
        boolean changed = false;
        if (due) {
            Direction face = state.getValue(block.facing());
            BlockPos target = worldPosition.relative(face.getOpposite());
            boolean offset = !control.isFlow() && isOffset();
            if (offset) {
                target = new BlockPos(mount.x(), mount.y(), mount.z());
                face = Direction.values()[mount.face()];
            }
            boolean loaded = !control.isFlow() && (!offset || mount.reachable(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ()))
                    && server.hasChunkAt(target);
            TileEntity machine = loaded ? server.getBlockEntity(target) : null;
            if (!offset && machine instanceof RedstoneControl.Target) loaded = false;
            if (offset) {
                if (loaded) mount.trackChunk(level.getChunkAt(target));
                if (!loaded) mount.unloaded();
                else if (!mount.matches(machine == null || machine instanceof RedstoneControl.Target ? null
                        : reader.sampleIdentity(server, target, face),
                        server.getBlockState(target).getBlock().getRegistryName().toString(), HostIdentity.read(machine))) {
                    loaded = false;
                    machine = null;
                    setChanged();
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
            targetLoaded = loaded || (!control.isFlow() && server.hasChunkAt(target));
            if (control.isFlow()) history.add(next);
            else history.add(next, now, sampleInterval);
            changed = !current.equals(next) || displayedWindow != control.window();
            displayedWindow = control.window();
            current = next;
            if (faceText.pinned || !faceText.text.isEmpty()) changed |= faceText.refresh(history, instrument(), now);
            if (!initialized) {
                block.onFirstSample(server, worldPosition);
                // The mount may have refitted itself or been replaced during neighbor updates.
                state = server.getBlockState(worldPosition);
                if (state.getBlock() != block || server.getBlockEntity(worldPosition) != this) return;
            }
        }
        boolean outputChanged = sampleOutput(now, due);
        if (!outputChanged && (!due || (initialized && !changed))) return;
        if (outputChanged) setChanged();
        boolean notifyComparator = !initialized || signal != control.signal();
        signal = control.signal();
        int mask = 0;
        if (control.powered()) {
            for (Direction face : Direction.values())
                if (control.power(face.getSerializedName()) != 0) mask |= 1 << face.ordinal();
        }
        boolean notifyPower = !initialized || mask != powerMask;
        powerMask = mask;
        initialized |= due;
        boolean alarmChanged = control.powered() != state.getValue(ProbeBlock.POWERED);
        if (alarmChanged) {
            server.setBlockAndUpdate(worldPosition, state.setValue(ProbeBlock.POWERED, control.powered()));
        } else if (notifyPower) {
            server.updateNeighborsAt(worldPosition, block);
        }
        if (notifyComparator) server.updateNeighbourForOutputSignal(worldPosition, block);
        if (changed || alarmChanged || notifyPower || notifyComparator)
            server.sendBlockUpdated(worldPosition, state, getBlockState(), 2);
    }

    protected Reading sample(ProbeBlock block, ServerWorld server, BlockPos target, Direction face) {
        return block.sampleTracked(server, target, face, history);
    }

    public ITextComponent display() {
        if (!current.available()) return new TranslationTextComponent(current.warming() ? "machinometry.warming" : "machinometry.unavailable");
        return new StringTextComponent(DialDetail.fullReading(current, instrument()));
    }

    void configure(PlayerEntity player, String name) {
        if (!player.abilities.mayBuild) return;
        if (name.isEmpty() && !control.isFlow() && player.getMainHandItem().getItem() == net.minecraft.item.Items.COMPASS) {
            if (!player.isSpectator() && level.mayInteract(player, worldPosition))
                player.displayClientMessage(new StringTextComponent(cycleMode()), true);
            return;
        }
        if (name.isEmpty() && !control.isFlow() && player.getMainHandItem().getItem() == net.minecraft.item.Items.CLOCK) {
            if (!player.isSpectator() && level.mayInteract(player, worldPosition))
                player.displayClientMessage(new StringTextComponent(history.inspection(instrument())), true);
            return;
        }
        if (name.isEmpty()) {
            com.nstut.machinometry.core.RedstoneMenu.open(player, this, control);
            return;
        }
        if (player.isSpectator() || !level.mayInteract(player, worldPosition)) return;
        String message = control.isFlow() ? null : faceText.configure(name, instrument());
        if (message == null) message = control.configure(name);
        setChanged();
        player.displayClientMessage(new StringTextComponent(message), true);
    }

    @Override public CompoundNBT save(CompoundNBT tag) {
        saveConfig(tag);
        return super.save(tag);
    }

    @Override public void load(BlockState state, CompoundNBT tag) {
        super.load(state, tag);
        read(tag);
    }

    @Override public CompoundNBT getUpdateTag() { return super.save(sync()); }

    @Override public SUpdateTileEntityPacket getUpdatePacket() {
        return new SUpdateTileEntityPacket(worldPosition, 0, sync());
    }

    @Override public void onDataPacket(NetworkManager network, SUpdateTileEntityPacket packet) {
        read(packet.getTag());
    }

    CompoundNBT sync() {
        CompoundNBT tag = new CompoundNBT();
        if (!faceText.text.isEmpty()) tag.putString("FaceMetric", faceText.text);
        if (!mode.id().isEmpty()) tag.putString("ProbeMode", mode.id());
        tag.putInt("PowerMask", powerMask);
        tag.putInt("Signal", signal);
        tag.putBoolean("Available", current.available());
        tag.putBoolean("Warming", current.warming());
        if (control.isFlow()) {
            tag.putInt("RateWindow", displayedWindow);
            tag.putBoolean("RateAlarm", control.powered());
        }
        if (current.available()) {
            tag.putString("Value", current.value().toString());
            tag.putString("Capacity", current.capacity().toString());
        }
        return tag;
    }

    /** Position the pointer in a tutorial world without changing the measurement or its history. */
    public void setPonderReading(Reading reading) {
        if (level == null || !level.isClientSide) return;
        // WorkshopReading supplies per-second rates independently of the saved dial settings.
        if (control.isFlow()) displayedWindow = 20;
        current = reading;
        updatePointer();
        previous = needleTarget;
    }

    private void updatePointer() {
        Instrument dial = instrument();
        needleTarget = current.needle(dial);
        legend = DialDetail.legend(current, dial);
    }

    float needle(float partial) {
        float target = needleTarget;
        if (previous < 0 || target < 0) return target;
        float t = Math.max(0, Math.min(1, (sweepTicks + partial) / 5f));
        return previous + (target - previous) * t * t * (3 - 2 * t);
    }

    void saveConfig(CompoundNBT tag) {
        if (faceText.pinned) tag.putString("PinnedMetric", "1");
        mode.save(tag::putString);
        if (isOffset()) tag.putString("OffsetMount", mount.save());
        tag.putInt("Threshold", control.percent());
        tag.putString("RedstoneControl", control.save());
    }
    void read(CompoundNBT tag) {
        faceText.pinned = "1".equals(tag.getString("PinnedMetric"));
        faceText.text = tag.getString("FaceMetric");
        mode.load(tag::getString);
        if (!control.isFlow()) mount.load(tag.getString("OffsetMount"));
        if (tag.contains("RedstoneControl") || tag.contains("Threshold"))
            control.load(tag.getString("RedstoneControl"), tag.contains("Threshold") ? tag.getInt("Threshold") : 100);
        if (level != null && level.isClientSide && tag.contains("Available")) {
            powerMask = tag.getInt("PowerMask");
            signal = tag.getInt("Signal");
            previous = needle(0);
            sweepTicks = 0;
            displayedWindow = tag.getInt("RateWindow");
            displayAlarm = tag.getBoolean("RateAlarm");
            current = tag.getBoolean("Available")
                    ? Reading.of(new BigDecimal(tag.getString("Value")), new BigDecimal(tag.getString("Capacity")))
                    : tag.getBoolean("Warming") ? Reading.warmingUp() : Reading.unavailable();
            updatePointer();
        }
    }
}
