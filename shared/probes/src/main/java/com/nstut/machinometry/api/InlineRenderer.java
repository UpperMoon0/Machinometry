package com.nstut.machinometry.api;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.Direction;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

/** Render only on the two long sides, leaving both transport ports unobstructed. */
final class InlineRenderer<T extends InlineMeter> implements BlockEntityRenderer<T> {
    private final net.minecraft.client.gui.Font font;

    InlineRenderer(BlockEntityRendererProvider.Context context) { font = context.getFont(); }
    @Override public int getViewDistance() { return DialDetail.SOLID; }

    @Override public void render(T entity, float partial, PoseStack poses,
            MultiBufferSource buffers, int light, int overlay) {
        var client = net.minecraft.client.Minecraft.getInstance();
        var camera = client.gameRenderer.getMainCamera().getPosition();
        boolean scene = entity.getLevel() != client.level;
        double dx = camera.x - entity.getBlockPos().getX() - .5;
        double dz = camera.z - entity.getBlockPos().getZ() - .5;
        Direction output = entity.getBlockState().getValue(ProbeBlock.FACING);
        String label = entity.displayRate();
        int tint = entity.displayColor();
        Direction side = output.getAxis().isVertical() ? Direction.EAST : output.getClockWise();
        for (int i = 0; i < 2; i++, side = side.getOpposite()) {
            if (!scene && !DialDetail.sideVisible(dx, dz, side.getStepX(), side.getStepZ())) continue;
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
                font.drawInBatch(text, -width * .5f, -4, tint, false,
                        poses.last().pose(), buffers, net.minecraft.client.gui.Font.DisplayMode.NORMAL, 0, light);
                poses.popPose();
            }
            poses.popPose();
        }
    }
}
