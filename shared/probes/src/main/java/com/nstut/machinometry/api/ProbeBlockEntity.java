package com.nstut.machinometry.api;

import com.nstut.machinometry.core.RedstoneControl;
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
        return control.annotate(ComputerReadings.probe(instrument(), current, history, control.percent()));
    }

    public Reading reading() { return current; }

    /** Server-side samples in the current uninterrupted series. */
    public int sampleCount() { return history.size(); }

    private Instrument instrument() { return ((ProbeBlock) getBlockState().getBlock()).instrument; }

    void tick(ProbeBlock block, BlockState state) {
        ServerLevel server = (ServerLevel) level;
        long now = server.getGameTime();
        boolean due = Math.floorMod(now + worldPosition.hashCode(), block.interval) == 0;
        boolean changed = false;
        if (due) {
            Direction face = state.getValue(ProbeBlock.FACING);
            BlockPos target = worldPosition.relative(face.getOpposite());
            boolean loaded = server.hasChunkAt(target);
            BlockEntity machine = loaded ? server.getBlockEntity(target) : null;
            if (lastFace != face || lastTarget.get() != machine) {
                history.add(Reading.unavailable());
                lastFace = face;
                lastTarget = new WeakReference<>(machine);
            }
            Reading next = loaded
                    ? block.provider.sample(server, target, face) : Reading.unavailable();
            history.add(next);
            changed = !current.equals(next);
            current = next;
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
        if (!current.available()) return Component.translatable("machinometry.unavailable");
        String amount = current.value().toPlainString();
        if (current.capacity().signum() > 0) amount += " / " + current.capacity().toPlainString();
        return Component.literal(amount + " " + instrument().unitFor(current.capacity().signum() > 0 ? current.capacity() : current.value()));
    }

    private boolean canConfigure(Player player) {
        return player.mayBuild() && !player.isSpectator() && level != null && level.mayInteract(player, worldPosition);
    }

    void configure(Player player, String name) {
        if (!canConfigure(player)) return;
        if (name.isEmpty()) {
            com.nstut.machinometry.core.RedstoneMenu.open(player, this, control);
            return;
        }
        String message = control.configure(name);
        setChanged();
        player.displayClientMessage(Component.literal(message), true);
    }

    void inspect(Player player) {
        if (player.isShiftKeyDown() && canConfigure(player)) {
            control.cycle();
            setChanged();
        }
        player.displayClientMessage(Component.translatable("machinometry.inspect", display(),
                history.size() == 0 ? "—" : history.summary(), control.describe()), true);
    }

    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    CompoundTag sync() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("PowerMask", powerMask);
        tag.putInt("Signal", signal);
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
        tag.putInt("Threshold", control.percent());
        tag.putString("RedstoneControl", control.save());
    }
    void read(CompoundTag tag) {
        if (tag.contains("RedstoneControl") || tag.contains("Threshold"))
            control.load(tag.getString("RedstoneControl"), tag.contains("Threshold") ? tag.getInt("Threshold") : 100);
        if (level != null && level.isClientSide && tag.contains("Available")) {
            powerMask = tag.getInt("PowerMask");
            signal = tag.getInt("Signal");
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
