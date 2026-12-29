package com.nstut.machinometry.api;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DialPoseTest {
    @Test void cachedPointersMatchLocalSweepOnEveryMount() {
        for (Direction face : Direction.values()) {
            for (int step = 0; step <= DialDetail.STEPS; step++) {
                float fraction = (float) step / DialDetail.STEPS;
                var local = new PoseStack();
                DialPose.apply(local, face, false, fraction);
                var normal = local.last().normal().transform(0, 0, -1, new org.joml.Vector3f());
                assertTrue(normal.distance(face.getStepX(), face.getStepY(), face.getStepZ()) < 1e-5f,
                        face + " normal " + normal);
                local.mulPose(Axis.ZP.rotationDegrees(240 * fraction - 120));
                var cached = new PoseStack();
                DialPose.apply(cached, face, true, fraction);
                assertTrue(local.last().pose().equals(cached.last().pose(), 1e-5f), face + " pose " + step);
                assertTrue(local.last().normal().equals(cached.last().normal(), 1e-5f), face + " lighting " + step);
            }
        }
    }
}
