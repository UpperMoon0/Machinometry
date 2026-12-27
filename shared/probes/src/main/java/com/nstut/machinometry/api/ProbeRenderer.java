package com.nstut.machinometry.api;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Blocks;

final class ProbeRenderer<T extends ProbeData> implements BlockEntityRenderer<T> {
    private final ModelPart needle;
    private final RenderType red = RenderType.entitySolid(BuiltInRegistries.BLOCK.getKey(Blocks.RED_CONCRETE)
            .withPath("textures/block/red_concrete.png"));

    ProbeRenderer(BlockEntityRendererProvider.Context context) {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("needle", CubeListBuilder.create()
                .addBox(-0.18f, -0.65f, -0.2f, 0.36f, 4.65f, 0.24f)
                .addBox(-0.48f, -0.48f, -0.32f, 0.96f, 0.96f, 0.24f), PartPose.ZERO);
        needle = LayerDefinition.create(mesh, 16, 16).bakeRoot();
    }

    @Override public int getViewDistance() { return 32; }

    @Override public void render(T entity, float partial, PoseStack poses,
            MultiBufferSource buffers, int light, int overlay) {
        float fraction = entity instanceof ProbeBlockEntity probe ? probe.needle(partial)
                : ((StorageGauge) entity).needle(partial);
        if (fraction < 0) return;
        poses.pushPose();
        poses.translate(0.5, 0.5, 0.5);
        var facing = entity instanceof ProbeBlockEntity ? ProbeBlock.FACING
                : net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING;
        switch (entity.getBlockState().getValue(facing)) {
            case SOUTH -> poses.mulPose(Axis.YP.rotationDegrees(180));
            case EAST -> poses.mulPose(Axis.YP.rotationDegrees(-90));
            case WEST -> poses.mulPose(Axis.YP.rotationDegrees(90));
            case UP -> poses.mulPose(Axis.XP.rotationDegrees(90));
            case DOWN -> poses.mulPose(Axis.XP.rotationDegrees(-90));
            default -> {}
        }
        poses.translate(0, 0, -0.385);
        poses.mulPose(Axis.ZP.rotationDegrees(240 * fraction - 120));
        needle.render(poses, buffers.getBuffer(red), light, overlay);
        poses.popPose();
    }
}
