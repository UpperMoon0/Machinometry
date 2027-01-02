package com.nstut.machinometry.api;

import com.nstut.machinometry.core.RedstoneControl;
import java.lang.ref.WeakReference;
import java.math.BigDecimal;
import net.minecraft.world.level.block.entity.BlockEntity;
import com.nstut.machinometry.core.MountSelection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;

public final class ProbeBlockEntity extends ProbeData implements ReadingPanel.Source, OffsetPanel, ComputerReadings.Source, com.nstut.machinometry.core.RedstoneControl.Target {
    private final MountSelection mount = new MountSelection();
    @Override public MountSelection mount() { return mount; }
    private final History.Face faceText = new History.Face();
    private final ProbeModes.Selection mode = new ProbeModes.Selection();

    public ProbeBlock activeProbe() {
        ProbeBlock housing = (ProbeBlock) getBlockState().getBlock();
        return ProbeBlock.MODES.resolve(housing.instrument.id(), mode.id(), housing);
    }

    @Override public String readingId() { return instrument().id(); }
    @Override public String[] choices() { return ProbeBlock.MODES.choices(readingId()); }
    @Override public boolean locked() { return isOffset(); }
    @Override public boolean pinned() { return faceText.pinned; }
    @Override public String statistics() { return history.statistics(instrument().unit()); }
    @Override public String chart() { return history.chart(readingId(), instrument().unit()); }
    @Override public String inspection() { return history.inspection(instrument()); }

    @Override public void selectReading(String id, boolean pin) {
        if (!readingId().equals(id)) {
            if (isOffset() || !mode.select(ProbeBlock.MODES, readingId(), id, control)) return;
            mountChanged();
            faceText.text = "";
        }
        faceText.configure(pin ? "diagnostic" : "live", instrument());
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

    @Override public com.nstut.machinometry.core.RedstoneControl control() { return control; }

    private long sampleTick = Long.MIN_VALUE;
    private int sampleInterval;
    private boolean targetLoaded;
    private Reading current = Reading.unavailable();
    private final History history = new History(60);
    private WeakReference<BlockEntity> lastTarget = new WeakReference<>(null);
    private Direction lastFace;
    private final RedstoneControl control = RedstoneControl.probe();
    private int powerMask;

    int power(Direction side) {
        return (powerMask & (1 << side.getOpposite().ordinal())) != 0 ? 15 : 0;
    }

    private boolean sampleOutput(long gameTime, boolean newSample) {
        return newSample ? control.sample(current.value(), current.scale(instrument()), current.available(), gameTime)
                : control.tick(gameTime);
    }

    private String legend = "";
    String legend() { return faceText.text.isEmpty() ? legend : faceText.text; }
    private boolean initialized;
    int signal;
    float previous = -1;
    private float needleTarget = -1;
    long changedAt;

    public ProbeBlockEntity(BlockPos pos, BlockState state) {
        super(pos, state);
    }

    @Override public java.util.Map<String, Object> computerReading() {
        return control.annotate(ComputerReadings.probe(instrument(), current, history, control.percent(),
                sampleTick, sampleInterval, targetLoaded));
    }

    public Reading reading() { return current; }

    /** Server-side samples in the current uninterrupted series. */
    public int sampleCount() { return history.size(); }

    private Instrument instrument() { return activeProbe().instrument; }

    void tick(ProbeBlock block, BlockState state) {
        ServerLevel server = (ServerLevel) level;
        long now = server.getGameTime();
        if (!initialized && mode.recover(ProbeBlock.MODES, block.instrument.id(), control)) setChanged();
        ProbeBlock reader = mode.id().isEmpty() ? block : activeProbe();
        boolean due = resample || Math.floorMod(now + worldPosition.hashCode(), reader.interval) == 0;
        resample = false;
        boolean changed = false;
        if (due) {
            Direction face = state.getValue(ProbeBlock.FACING);
            BlockPos target = samplePosition(worldPosition.relative(face.getOpposite()));
            face = sampleSide(face);
            boolean loaded = canSample(target);
            BlockEntity machine = loaded ? server.getBlockEntity(target) : null;
            if (lastFace != face || lastTarget.get() != machine) {
                history.add(Reading.unavailable());
                lastFace = face;
                lastTarget = new WeakReference<>(machine);
            }
            Reading next = loaded
                    ? reader.sampleTracked(server, target, face, history) : Reading.unavailable();
            sampleTick = now;
            sampleInterval = reader.interval;
            targetLoaded = loaded || server.hasChunkAt(target);
            history.add(next, now, sampleInterval);
            changed = !current.equals(next);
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
        if (control.powered() != state.getValue(ProbeBlock.POWERED)) {
            server.setBlockAndUpdate(worldPosition, state.setValue(ProbeBlock.POWERED, control.powered()));
        } else if (notifyPower) {
            server.updateNeighborsAt(worldPosition, block);
        }
        if (notifyComparator) server.updateNeighbourForOutputSignal(worldPosition, block);
        if (changed || notifyPower || notifyComparator)
            server.sendBlockUpdated(worldPosition, state, getBlockState(), 2);
    }

    public Component display() {
        if (!current.available()) return Component.translatable(current.warming() ? "machinometry.warming" : "machinometry.unavailable");
        return Component.literal(DialDetail.fullReading(current, instrument()));
    }


    void configure(Player player, String name) {
        String message = com.nstut.machinometry.core.RedstoneMenu.interact(player, this, control, name);
        if (message == null) return;
        if (name != null && !name.isEmpty()) setChanged();
        player.displayClientMessage(Component.literal(message), true);
    }

    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    CompoundTag sync() {
        CompoundTag tag = new CompoundTag();
        if (!faceText.text.isEmpty()) tag.putString("FaceMetric", faceText.text);
        if (!mode.id().isEmpty()) tag.putString("ProbeMode", mode.id());
        tag.putInt("PowerMask", powerMask);
        tag.putInt("Signal", signal);
        tag.putBoolean("Available", current.available());
        tag.putBoolean("Warming", current.warming());
        if (current.available()) {
            tag.putString("Value", current.value().toString());
            tag.putString("Capacity", current.capacity().toString());
        }
        return tag;
    }

    /** Position the pointer in a tutorial world without changing the measurement or its history. */
    public void setPonderReading(Reading reading) {
        if (level == null || !level.isClientSide) return;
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
        float t = Math.max(0, Math.min(1, (level.getGameTime() - changedAt + partial) / 5f));
        return previous + (target - previous) * t * t * (3 - 2 * t);
    }

    void saveConfig(CompoundTag tag) {
        if (faceText.pinned) tag.putString("PinnedMetric", "1");
        mode.save(tag::putString);
        if (isOffset()) tag.putString("OffsetMount", mount.save());
        tag.putInt("Threshold", control.percent());
        tag.putString("RedstoneControl", control.save());
    }
    void read(CompoundTag tag) {
        faceText.pinned = "1".equals(tag.getString("PinnedMetric"));
        faceText.text = tag.getString("FaceMetric");
        mode.load(tag::getString);
        mount.load(tag.getString("OffsetMount"));
        if (tag.contains("RedstoneControl") || tag.contains("Threshold"))
            control.load(tag.getString("RedstoneControl"), tag.contains("Threshold") ? tag.getInt("Threshold") : 100);
        if (level != null && level.isClientSide && tag.contains("Available")) {
            powerMask = tag.getInt("PowerMask");
            signal = tag.getInt("Signal");
            previous = needle(0);
            changedAt = level.getGameTime();
            current = tag.getBoolean("Available")
                    ? Reading.of(new BigDecimal(tag.getString("Value")), new BigDecimal(tag.getString("Capacity")))
                    : tag.getBoolean("Warming") ? Reading.warmingUp() : Reading.unavailable();
            updatePointer();
        }
    }
}
