package com.nstut.machinometry.api;

import java.lang.ref.WeakReference;
import java.math.BigDecimal;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;

public final class ProbeBlockEntity extends ProbeData implements ComputerReadings.Source {
    private Reading current = Reading.unavailable();
    private final History history = new History(60);
    private WeakReference<BlockEntity> lastTarget = new WeakReference<>(null);
    private Direction lastFace;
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
    int signal;
    float previous = -1;
    private float needleTarget = -1;
    long changedAt;

    public ProbeBlockEntity(BlockPos pos, BlockState state) {
        super(pos, state);
    }

    @Override public java.util.Map<String, Object> computerReading() {
        return ComputerReadings.probe(instrument(), current, history, threshold);
    }

    public Reading reading() { return current; }

    /** Server-side samples in the current uninterrupted series. */
    public int sampleCount() { return history.size(); }

    private Instrument instrument() { return ((ProbeBlock) getBlockState().getBlock()).instrument; }

    void tick(ProbeBlock block, BlockState state) {
        ServerLevel server = (ServerLevel) level;
        long now = server.getGameTime();
        if (Math.floorMod(now + worldPosition.hashCode(), block.interval) != 0) return;
        Direction face = state.getValue(ProbeBlock.FACING);
        BlockPos target = sourcePos != null ? sourcePos : worldPosition.relative(face.getOpposite());
        boolean loaded = (sourcePos == null || inRange(target)) && server.hasChunkAt(target);
        BlockEntity machine = loaded ? server.getBlockEntity(target) : null;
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
                    ? block.provider.sample(server, target, face) : Reading.unavailable();
            lastLocalPoll = now;
        }
        history.add(next);
        boolean changed = !current.equals(next);
        current = next;
        boolean alarm = next.alarm(block.instrument, threshold);
        if (alarm != state.getValue(ProbeBlock.POWERED)) {
            server.setBlockAndUpdate(worldPosition, state.setValue(ProbeBlock.POWERED, alarm));
        }
        if (!initialized || changed) {
            if (!initialized) block.onFirstSample(server, worldPosition);
            int output = next.signal(block.instrument);
            if (!initialized || signal != output) {
                signal = output;
                server.updateNeighbourForOutputSignal(worldPosition, block);
            }
            initialized = true;
            if (changed) server.sendBlockUpdated(worldPosition, state, getBlockState(), 2);
        }
    }

    public Component display() {
        if (!current.available()) return Component.translatable("machinometry.unavailable");
        String amount = current.value().toPlainString();
        if (current.capacity().signum() > 0) amount += " / " + current.capacity().toPlainString();
        return Component.literal(amount + " " + instrument().unitFor(current.capacity().signum() > 0 ? current.capacity() : current.value()));
    }

    /** Bind a receiver to one installed local instrument. Never traverse a chain. */
    public boolean mirrorFrom(ProbeBlockEntity source) {
        if (source == null || level == null || level.isClientSide || source.level != level
                || source.sourcePos != null || sourcePos != null) return false;
        BlockPos p = source.worldPosition;
        if (!inRange(p) || !level.hasChunkAt(p) || level.getBlockEntity(p) != source
                || !level.hasChunkAt(worldPosition) || level.getBlockEntity(worldPosition) != this
                || instrument().id().startsWith("machinometry:")
                || !instrument().id().equals(source.instrument().id())) return false;
        if (source.identity.isEmpty()) {
            source.identity = java.util.UUID.randomUUID().toString();
            source.setChanged();
        }
        lastLocalPoll = Long.MIN_VALUE;
        identity = "";
        sourceId = source.identity;
        sourcePos = p;
        history.add(Reading.unavailable());
        setChanged();
        return true;
    }

    private boolean inRange(BlockPos p) {
        return PanelLink.withinRange((long) p.getX() - worldPosition.getX(),
                (long) p.getY() - worldPosition.getY(), (long) p.getZ() - worldPosition.getZ());
    }

    void inspect(Player player) {
        if (player.getMainHandItem().getItem() == net.minecraft.world.item.Items.COMPASS
                && player.mayBuild() && !instrument().id().startsWith("machinometry:")) {
            String key;
            if (sourcePos != null) {
                PanelLink.cancel(player);
                lastLocalPoll = Long.MIN_VALUE;
                sourcePos = null;
                sourceId = "";
                history.add(Reading.unavailable());
                setChanged();
                key = "machinometry.local";
            } else {
                ProbeBlockEntity first = (ProbeBlockEntity) PanelLink.select(player, this, level.getGameTime());
                if (first == null) key = "machinometry.select";
                else if (first == this) key = "machinometry.cancel";
                else key = mirrorFrom(first) ? "machinometry.link" : "machinometry.reject";
            }
            player.displayClientMessage(Component.translatable(key), true);
            return;
        }
        if (player.isShiftKeyDown()) {
            threshold = (threshold + 10) % 110;
            setChanged();
        }
        player.displayClientMessage(Component.translatable("machinometry.inspect", display(),
                history.size() == 0 ? "—" : history.summary(), threshold,
                sourcePos == null ? "" : " @ " + sourcePos.getX() + ", " + sourcePos.getY() + ", " + sourcePos.getZ()), true);
    }

    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    CompoundTag sync() {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("Available", current.available());
        if (current.available()) {
            tag.putString("Value", current.value().toString());
            tag.putString("Capacity", current.capacity().toString());
        }
        return tag;
    }

    float needle(float partial) {
        float target = needleTarget;
        if (previous < 0 || target < 0) return target;
        float t = Math.max(0, Math.min(1, (level.getGameTime() - changedAt + partial) / 5f));
        return previous + (target - previous) * t * t * (3 - 2 * t);
    }

    void saveConfig(CompoundTag tag) {
        tag.putInt("Threshold", threshold);
        if (!identity.isEmpty()) tag.putString("PanelId", identity);
        if (sourcePos != null) {
            tag.putString("SourceId", sourceId);
            tag.putInt("SourceX", sourcePos.getX());
            tag.putInt("SourceY", sourcePos.getY());
            tag.putInt("SourceZ", sourcePos.getZ());
        }
    }
    void read(CompoundTag tag) {
        if (tag.contains("Threshold")) threshold = Math.max(0, Math.min(100, tag.getInt("Threshold")));
        lastLocalPoll = Long.MIN_VALUE;
        identity = tag.getString("PanelId");
        sourceId = tag.getString("SourceId");
        sourcePos = sourceId.isEmpty() ? null : new BlockPos(tag.getInt("SourceX"),
                tag.getInt("SourceY"), tag.getInt("SourceZ"));
        if (level != null && level.isClientSide && tag.contains("Available")) {
            previous = needle(0);
            changedAt = level.getGameTime();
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
