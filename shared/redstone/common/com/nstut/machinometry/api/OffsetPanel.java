package com.nstut.machinometry.api;

import com.nstut.machinometry.core.MountSelection;
import com.nstut.machinometry.core.RedstoneControl;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Only passive probes implement this. Inline meters must stay in the transfer path. */
public interface OffsetPanel extends MountSelection.Panel {
    default boolean bind(BlockPos target, Direction face) {
        BlockEntity panel = (BlockEntity)this;
        BlockPos pos = panel.getBlockPos();
        if (!(panel.getLevel() instanceof ServerLevel server) || panel.isRemoved() || face == null
                || !MountSelection.within(pos.getX(), pos.getY(), pos.getZ(), target.getX(), target.getY(), target.getZ())
                || !server.hasChunkAt(target)) return false;
        BlockEntity machine = server.getBlockEntity(target);
        if (machine == null || machine.isRemoved() || machine instanceof RedstoneControl.Target) return false;
        Object identity = panel.getBlockState().getBlock() instanceof ProbeBlock probe
                ? probe.sampleIdentity(server, target, face) : machine;
        if (identity == null) return false;
        mount().select(target.getX(), target.getY(), target.getZ(), face.ordinal(),
                BuiltInRegistries.BLOCK.getKey(machine.getBlockState().getBlock()).toString(), identity);
        mountChanged();
        panel.setChanged();
        return true;
    }

    default BlockPos samplePosition(BlockPos direct) {
        return isOffset() ? new BlockPos(mount().x(), mount().y(), mount().z()) : direct;
    }

    default Direction sampleSide(Direction direct) {
        return isOffset() ? Direction.values()[mount().face()] : direct;
    }

    default boolean canSample(BlockPos target) {
        BlockEntity panel = (BlockEntity)this;
        var level = panel.getLevel();
        if (!isOffset()) return level.hasChunkAt(target);
        var pos = panel.getBlockPos();
        if (!mount().reachable(pos.getX(), pos.getY(), pos.getZ())) return false;
        if (!level.hasChunkAt(target)) {
            mount().unloaded();
            return false;
        }
        var machine = level.getBlockEntity(target);
        if (machine != null && (machine.isRemoved() || machine instanceof RedstoneControl.Target)) machine = null;
        Object identity = machine != null && panel.getBlockState().getBlock() instanceof ProbeBlock probe
                ? probe.sampleIdentity((ServerLevel) level, target, Direction.values()[mount().face()]) : machine;
        if (mount().matches(identity, machine == null ? "" :
                BuiltInRegistries.BLOCK.getKey(machine.getBlockState().getBlock()).toString())) return true;
        panel.setChanged();
        return false;
    }
}
