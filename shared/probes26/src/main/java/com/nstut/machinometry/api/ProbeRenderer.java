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
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

final class ProbeRenderer<T extends ProbeData> implements BlockEntityRenderer<T, ProbeRenderer.State> {
    private final ModelPart needle;
    private final net.minecraft.client.gui.Font font;
    private final RenderType pointer = RenderTypes.entitySolid(
            net.minecraft.resources.Identifier.tryParse("machinometry:textures/block/workshop/alert.png"));

    ProbeRenderer(BlockEntityRendererProvider.Context context) {
        font = context.font();
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("needle", CubeListBuilder.create().texOffs(7, 5)
                .addBox(-0.18f, -0.65f, -0.2f, 0.36f, 4.65f, 0.24f)
                .addBox(-0.48f, -0.48f, -0.32f, 0.96f, 0.96f, 0.24f), PartPose.ZERO);
        needle = LayerDefinition.create(mesh, 16, 16).bakeRoot();
    }

    @Override public int getViewDistance() { return 32; }

    static final class State extends BlockEntityRenderState {
        Direction facing;
        float fraction;
        String label;
    }

    @Override public State createRenderState() { return new State(); }

    @Override public void extractRenderState(T entity, State state, float partial, Vec3 camera,
            ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(entity, state, partial, camera, overlay);
        state.fraction = entity instanceof ProbeBlockEntity probe ? probe.needle(partial)
                : ((StorageGauge) entity).needle(partial);
        state.facing = entity.getBlockState().getValue(entity instanceof ProbeBlockEntity
                ? ProbeBlock.FACING : net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING);
        state.label = entity instanceof ProbeBlockEntity probe && camera.closerThan(Vec3.atCenterOf(entity.getBlockPos()), 9)
                ? probe.legend() : "";
    }

    @Override public void submit(State state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.fraction < 0) return;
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
        collector.submitModelPart(needle, poses, pointer, state.lightCoords, 0, null);
        poses.popPose();
    }
}
