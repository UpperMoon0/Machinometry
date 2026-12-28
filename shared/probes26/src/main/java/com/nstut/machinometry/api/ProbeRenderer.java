package com.nstut.machinometry.api;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.Direction;
import java.util.Set;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

final class ProbeRenderer<T extends ProbeData> implements BlockEntityRenderer<T, ProbeRenderer.State> {
    private final ModelPart needle, distant;
    private final net.minecraft.client.gui.Font font;
    private final RenderType pointer = RenderTypes.entitySolid(
            net.minecraft.resources.Identifier.tryParse("machinometry:textures/block/workshop/alert.png"));

    ProbeRenderer(BlockEntityRendererProvider.Context context) {
        font = context.font();
        needle = pointerModel(Set.of(Direction.values()));
        distant = pointerModel(Set.of(Direction.NORTH));
    }

    private static ModelPart pointerModel(Set<Direction> faces) {
        // At 14 blocks a 0.36-wide vertical shaft can straddle two screen
        // columns without covering either center. Keep the distant face one
        // model pixel wide and let the box builder compute its matching UV.
        float width = faces.size() == 1 ? 1.0f : 0.36f;
        MeshDefinition mesh = new MeshDefinition();
        // At distance the shaft covers the pivot. A second overlapping quad
        // would double the vertex count without changing the silhouette.
        var boxes = CubeListBuilder.create().texOffs(7, 5)
                .addBox(-width / 2, -0.65f, -0.2f, width, 4.65f, 0.24f, faces);
        if (faces.size() > 1) boxes.addBox(-0.48f, -0.48f, -0.32f, 0.96f, 0.96f, 0.24f, faces);
        mesh.getRoot().addOrReplaceChild("needle", boxes, PartPose.ZERO);
        return LayerDefinition.create(mesh, 16, 16).bakeRoot();
    }

    @Override public int getViewDistance() { return DialDetail.VIEW; }

    static final class State extends BlockEntityRenderState {
        Direction facing;
        float fraction;
        String label;
        String[] plate;
        boolean far;
    }

    @Override public boolean shouldRender(T entity, Vec3 camera) {
        // Virtual scenes have their own origin, independent of the player's camera.
        if (entity.getLevel() != net.minecraft.client.Minecraft.getInstance().level) return true;
        var pos = entity.getBlockPos();
        double dx = camera.x - pos.getX() - 0.5;
        double dy = camera.y - pos.getY() - 0.5;
        double dz = camera.z - pos.getZ() - 0.5;
        var facing = entity.getBlockState().getValue(entity instanceof ProbeBlockEntity
                ? ProbeBlock.FACING : net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING);
        return DialDetail.visible(dx, dy, dz, facing.getStepX(), facing.getStepY(), facing.getStepZ());
    }

    @Override public State createRenderState() { return new State(); }

    @Override public void extractRenderState(T entity, State state, float partial, Vec3 camera,
            ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(entity, state, partial, camera, overlay);
        state.fraction = entity instanceof ProbeBlockEntity probe ? probe.needle(partial)
                : ((StorageGauge) entity).needle(partial);
        state.facing = entity.getBlockState().getValue(entity instanceof ProbeBlockEntity
                ? ProbeBlock.FACING : net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING);
        var pos = entity.getBlockPos();
        double distanceSq = entity.getLevel() != net.minecraft.client.Minecraft.getInstance().level
                ? 0 : camera.distanceToSqr(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5);
        state.far = distanceSq >= DialDetail.SOLID * DialDetail.SOLID;
        state.plate = state.fraction < 0 && distanceSq < DialDetail.LEGEND * DialDetail.LEGEND
                ? DialDetail.nameplate(entity.getBlockState().getBlock().getName().getString()) : null;
        state.label = entity instanceof ProbeBlockEntity probe && distanceSq < DialDetail.LEGEND * DialDetail.LEGEND
                ? probe.legend() : "";
    }

    @Override public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.fraction < 0 && state.plate == null) return;
        poses.pushPose();
        poses.translate(0.5, 0.5, 0.5);
        switch (state.facing) {
            case SOUTH -> poses.mulPose(Axis.YP.rotationDegrees(180));
            case EAST -> poses.mulPose(Axis.YP.rotationDegrees(-90));
            case WEST -> poses.mulPose(Axis.YP.rotationDegrees(90));
            case UP -> poses.mulPose(Axis.XP.rotationDegrees(90));
            case DOWN -> poses.mulPose(Axis.XP.rotationDegrees(-90));
            default -> {}
        }
        poses.translate(0, 0, -0.385);
        if (state.fraction < 0) {
            int vertical = state.facing.getStepY();
            if (vertical != 0) poses.mulPose(Axis.ZP.rotationDegrees(
                    DialDetail.plateRotation(camera.yRot, vertical)));
            String[] words = state.plate;
            for (int i = 0; i < words.length; i++) {
                poses.pushPose();
                poses.translate(0, words.length == 1 ? 0 : 0.068 - i * 0.136, 0);
                poses.mulPose(Axis.YP.rotationDegrees(180));
                int width = font.width(words[i]);
                float size = Math.min(0.013f, 0.46f / Math.max(1, width));
                poses.scale(size, -size, size);
                collector.submitText(poses, -width * 0.5f, -4, net.minecraft.network.chat.Component.literal(words[i])
                        .getVisualOrderText(), false, net.minecraft.client.gui.Font.DisplayMode.NORMAL, state.lightCoords,
                        0xFFFFEACA, 0, 0);
                poses.popPose();
            }
            poses.popPose();
            return;
        }
        if (!state.label.isEmpty()) {
            poses.pushPose();
            poses.translate(0, -0.169, 0.005);
            poses.mulPose(Axis.YP.rotationDegrees(180));
            int width = font.width(state.label);
            float size = Math.min(0.010f, 0.43f / Math.max(1, width));
            poses.scale(size, -size, size);
            collector.submitText(poses, -width * 0.5f, -4, net.minecraft.network.chat.Component.literal(state.label)
                    .getVisualOrderText(), false, net.minecraft.client.gui.Font.DisplayMode.NORMAL, state.lightCoords,
                    0xFFFFEACA, 0, 0);
            poses.popPose();
        }
        poses.mulPose(Axis.ZP.rotationDegrees(240 * state.fraction - 120));
        collector.submitModelPart(state.far ? distant : needle, poses, pointer, state.lightCoords, 0, null);
        poses.popPose();
    }
}
