package com.nstut.machinometry.fabric;

import com.nstut.machinometry.core.RedstoneControl;
import com.nstut.machinometry.core.RedstoneMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Server-side controls shared by the six Fabric instruments. */
final class InstrumentOutput {
    private InstrumentOutput() {}

    private static RedstoneControl control(BlockEntity entity) {
        if (entity == null || entity.isRemoved()) return null;
        if (entity instanceof FlowMeterBlockEntity meter) return meter.control;
        if (entity instanceof GaugeBlockEntity gauge) return gauge.control;
        return null;
    }

    static int signal(BlockGetter level, BlockPos pos) {
        RedstoneControl control = control(level.getBlockEntity(pos));
        return control == null ? 0 : control.signal();
    }

    static int power(BlockGetter level, BlockPos pos, Direction query) {
        RedstoneControl control = control(level.getBlockEntity(pos));
        return control == null ? 0 : control.power(query.getOpposite().getSerializedName());
    }

    static void changed(Level level, BlockEntity entity) {
        // setChanged dirties persisted latches and updates comparators on every supported version.
        entity.setChanged();
        InstrumentBlock.notifyOutputs(level, entity.getBlockPos(), entity.getBlockState().getBlock());
    }

    private static void refresh(Level level, BlockEntity entity) {
        boolean notify = entity instanceof FlowMeterBlockEntity meter
                ? meter.updateControl(level.getGameTime())
                : ((GaugeBlockEntity) entity).updateControl(level.getGameTime());
        if (notify) changed(level, entity);
    }

    static String interact(Level level, BlockPos pos, Player player, String paperName) {
        BlockEntity entity = level.getBlockEntity(pos);
        RedstoneControl control = control(entity);
        if (control == null) return null;
        boolean canEdit = !player.isSpectator() && player.mayBuild() && level.mayInteract(player, pos);
        if (paperName != null) {
            if (!canEdit) return null;
            if (paperName.isEmpty()) {
                RedstoneMenu.open(player, entity, control);
                return null;
            }
            String feedback = control.configure(paperName);
            refresh(level, entity);
            return feedback;
        }
        if (player.isShiftKeyDown() && canEdit) {
            control.cycle();
            refresh(level, entity);
        }
        String value = entity instanceof FlowMeterBlockEntity meter
                ? meter.readout() : ((GaugeBlockEntity) entity).readout();
        return value + " | " + control.describe();
    }
}
