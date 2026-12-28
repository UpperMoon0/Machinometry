package com.nstut.machinometry.api;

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

public class ProbeBlockEntity extends TileEntity implements ITickableTileEntity, ComputerReadings.Source {
    private Reading current = Reading.unavailable();
    private final History history = new History(60);
    private WeakReference<TileEntity> lastTarget = new WeakReference<>(null);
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

    public ProbeBlockEntity() { this(MachinometryForge.TYPE.get()); }
    protected ProbeBlockEntity(TileEntityType<?> type) { super(type); }

    @Override public void tick() {
        if (level != null && !level.isClientSide && getBlockState().getBlock() instanceof ProbeBlock)
            tick((ProbeBlock) getBlockState().getBlock(), getBlockState());
    }

    @Override public java.util.Map<String, Object> computerReading() {
        return ComputerReadings.probe(instrument(), current, history, threshold);
    }

    public Reading reading() { return current; }

    /** Server-side samples in the current uninterrupted series. */
    public int sampleCount() { return history.size(); }

    private Instrument instrument() { return ((ProbeBlock) getBlockState().getBlock()).instrument; }

    void tick(ProbeBlock block, BlockState state) {
        ServerWorld server = (ServerWorld) level;
        long now = server.getGameTime();
        if (Math.floorMod(now + worldPosition.hashCode(), block.interval) != 0) return;
        Direction face = state.getValue(block.facing());
        BlockPos target = sourcePos != null ? sourcePos : worldPosition.relative(face.getOpposite());
        boolean loaded = (sourcePos == null || inRange(target)) && server.hasChunkAt(target);
        TileEntity machine = loaded ? server.getBlockEntity(target) : null;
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

    protected Reading sample(ProbeBlock block, ServerWorld server, BlockPos target, Direction face) {
        return block.provider.sample(server, target, face);
    }

    public ITextComponent display() {
        if (!current.available()) return new TranslationTextComponent("machinometry.unavailable");
        String amount = current.value().toPlainString();
        if (current.capacity().signum() > 0) amount += " / " + current.capacity().toPlainString();
        return new StringTextComponent(amount + " " + instrument().unitFor(current.capacity().signum() > 0 ? current.capacity() : current.value()));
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

    public void inspect(PlayerEntity player) {
        if (player.getMainHandItem().getItem() == net.minecraft.item.Items.COMPASS
                && player.abilities.mayBuild && !instrument().id().startsWith("machinometry:")) {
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
            player.displayClientMessage(new TranslationTextComponent(key), true);
            return;
        }
        if (player.isShiftKeyDown()) {
            threshold = (threshold + 10) % 110;
            setChanged();
        }
        player.displayClientMessage(new TranslationTextComponent("machinometry.inspect", display(),
                history.size() == 0 ? "—" : history.summary(), threshold,
                sourcePos == null ? "" : " @ " + sourcePos.getX() + ", " + sourcePos.getY() + ", " + sourcePos.getZ()), true);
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

    void saveConfig(CompoundNBT tag) {
        tag.putInt("Threshold", threshold);
        if (!identity.isEmpty()) tag.putString("PanelId", identity);
        if (sourcePos != null) {
            tag.putString("SourceId", sourceId);
            tag.putInt("SourceX", sourcePos.getX());
            tag.putInt("SourceY", sourcePos.getY());
            tag.putInt("SourceZ", sourcePos.getZ());
        }
    }
    void read(CompoundNBT tag) {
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
