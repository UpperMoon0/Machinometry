package com.nstut.machinometry.api;

import com.nstut.machinometry.core.InstrumentKind;
import com.nstut.machinometry.core.MeasurementFormatter;
import com.nstut.machinometry.core.RateTracker;
import com.nstut.machinometry.core.RedstoneControl;
import java.math.BigDecimal;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Local committed traffic. The display never queries a neighboring capability. */
public abstract class InlineMeter extends BlockEntity {
    private int interval;
    private BigDecimal previous;
    private long previousTick;
    private String label = "--";
    private int color = 0xFFB0B9C6;

    protected InlineMeter(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    protected final void publishRate(RateTracker rates, RedstoneControl control, InstrumentKind kind, boolean fabric) {
        int ticks = control.window();
        boolean ready = rates.ready(ticks);
        long raw = rates.lastTick();
        int tint = control.powered() ? 0xFFFF8666 : !ready ? 0xFFFFCC63
                : (ticks == 1 ? raw == 0 : rates.reading(ticks).signum() == 0) ? 0xFFCEDAEA : 0xFF68FFE0;
        // Never skip a single-tick burst. Avoid allocating decimal values for unchanged raw traffic.
        if (ticks == interval && color == tint && ready == (previous != null)
                && (!ready || (ticks == 1 && raw == previousTick))) return;
        BigDecimal value = ready ? rates.reading(ticks) : null;
        if (ticks == interval && tint == color && java.util.Objects.equals(previous, value)) return;
        previousTick = raw;
        previous = value;
        interval = ticks;
        String unit = fabric ? MeasurementFormatter.fabricUnit(kind) : MeasurementFormatter.unit(kind.unit());
        String text = value == null ? "..." : MeasurementFormatter.compact(value.doubleValue())
                + " " + unit + (ticks == 1 ? "/t" : "/s");
        if (text.equals(label) && tint == color) return;
        label = text;
        color = tint;
        var state = getBlockState();
        level.sendBlockUpdated(worldPosition, state, state, 2);
    }

    public final String displayRate() { return label; }
    public final int displayColor() { return color; }

    public final void showExample(String example) {
        label = example;
        color = 0xFF68FFE0;
    }

    protected final CompoundTag displayTag() {
        var tag = new CompoundTag();
        tag.putString("RateLabel", label);
        tag.putInt("RateColor", color);
        return tag;
    }

    protected final boolean readDisplay(String text, int tint) {
        if (text.isEmpty()) return false;
        label = text;
        color = tint;
        return true;
    }

    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
