package com.nstut.machinometry.api;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

/** Render only on the two long sides, leaving both transport ports unobstructed. */
final class InlineRenderer<T extends InlineMeter> implements BlockEntityRenderer<T, InlineRenderer.State> {
    private final net.minecraft.client.gui.Font font;

    InlineRenderer(BlockEntityRendererProvider.Context context) { font = context.font(); }
    @Override public int getViewDistance() { return DialDetail.SOLID; }

    static final class State extends BlockEntityRenderState {
        Direction output;
        String label;
        int color;
        boolean scene;
        double dx, dz;
    }
    @Override public State createRenderState() { return new State(); }

    @Override public void extractRenderState(T entity, State state, float partial, net.minecraft.world.phys.Vec3 camera,
            ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(entity, state, partial, camera, overlay);
        state.scene = entity.getLevel() != net.minecraft.client.Minecraft.getInstance().level;
        state.dx = camera.x - entity.getBlockPos().getX() - .5;
        state.dz = camera.z - entity.getBlockPos().getZ() - .5;
        state.output = entity.getBlockState().getValue(ProbeBlock.FACING);
        state.label = entity.displayRate();
        state.color = entity.displayColor();
    }

    @Override public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        Direction output = state.output;
        String label = state.label;
        int tint = state.color;
        Direction side = output.getAxis().isVertical() ? Direction.EAST : output.getClockWise();
        for (int i = 0; i < 2; i++, side = side.getOpposite()) {
            if (!state.scene && !DialDetail.sideVisible(state.dx, state.dz, side.getStepX(), side.getStepZ())) continue;
            poses.pushPose();
            poses.translate(0.5, 0.5, 0.5);
            poses.mulPose(Axis.YP.rotationDegrees(-side.toYRot()));
            poses.translate(0, 0, DialDetail.SIDE_DEPTH);
            String arrow = output == Direction.UP ? "↑" : output == Direction.DOWN ? "↓" : i == 0 ? "→" : "←";
            for (int row = 0; row < 2; row++) {
                String text = row == 0 ? label : arrow;
                int width = font.width(text);
                float size = Math.min(row == 0 ? .018f : .019f, .55f / Math.max(1, width));
                poses.pushPose();
                poses.translate(0, row == 0 ? .081 : -.074, 0);
                poses.scale(size, -size, size);
                collector.submitText(poses, -width * .5f, -4, net.minecraft.network.chat.Component.literal(text)
                        .getVisualOrderText(), false, net.minecraft.client.gui.Font.DisplayMode.NORMAL, state.lightCoords,
                        tint, 0, 0);
                poses.popPose();
            }
            poses.popPose();
        }
    }
}
