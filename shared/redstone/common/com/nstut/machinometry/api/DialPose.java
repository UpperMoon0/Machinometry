package com.nstut.machinometry.api;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.core.Direction;
import org.joml.Quaternionf;

/** Client rendering only. No world, model or atlas references survive a reload. */
final class DialPose {
    private static final Quaternionf[] MOUNTS = new Quaternionf[6];
    private static final Quaternionf[][] DISTANT = new Quaternionf[6][DialDetail.STEPS + 1];

    static {
        for (Direction face : Direction.values()) {
            Quaternionf mount = switch (face) {
                case SOUTH -> Axis.YP.rotationDegrees(180);
                case EAST -> Axis.YP.rotationDegrees(-90);
                case WEST -> Axis.YP.rotationDegrees(90);
                case UP -> Axis.XP.rotationDegrees(90);
                case DOWN -> Axis.XP.rotationDegrees(-90);
                case NORTH -> new Quaternionf();
            };
            MOUNTS[face.ordinal()] = mount;
            for (int step = 0; step <= DialDetail.STEPS; step++) {
                float angle = 240f * step / DialDetail.STEPS - 120f;
                DISTANT[face.ordinal()][step] = new Quaternionf(mount).mul(Axis.ZP.rotationDegrees(angle));
            }
        }
    }

    private DialPose() {}

    /** A distant dial needs just the combined mount and pointer transform.
     * Nearby text and Ponder use the original continuous local rotation. */
    static void apply(PoseStack poses, Direction face, boolean far, float fraction) {
        poses.translate(.5 + .385 * face.getStepX(), .5 + .385 * face.getStepY(), .5 + .385 * face.getStepZ());
        if (far) poses.mulPose(DISTANT[face.ordinal()][DialDetail.step(fraction)]);
        else if (face != Direction.NORTH) poses.mulPose(MOUNTS[face.ordinal()]);
    }
}
