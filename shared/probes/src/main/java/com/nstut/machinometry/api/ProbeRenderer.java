package com.nstut.machinometry.api;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.Material;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import java.util.Set;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

final class ProbeRenderer<T extends ProbeData> implements BlockEntityRenderer<T> {
    private final ModelPart needle, distant;
    private final net.minecraft.client.gui.Font font;
    // Use the fixed block sheet buffer so unrelated machine renderers cannot
    // force a draw for each individual pointer.
    private final Material pointer = new Material(TextureAtlas.LOCATION_BLOCKS,
            net.minecraft.resources.ResourceLocation.tryParse("machinometry:block/workshop/alert"));

    ProbeRenderer(BlockEntityRendererProvider.Context context) {
        font = context.getFont();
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

    @Override public void render(T entity, float partial, PoseStack poses,
            MultiBufferSource buffers, int light, int overlay) {
        float fraction = entity instanceof ProbeBlockEntity probe ? probe.needle(partial)
                : ((StorageGauge) entity).needle(partial);
        var camera = net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        var pos = entity.getBlockPos();
        double distanceSq = entity.getLevel() != net.minecraft.client.Minecraft.getInstance().level
                ? 0 : camera.distanceToSqr(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5);
        if (fraction < 0 && distanceSq >= DialDetail.LEGEND * DialDetail.LEGEND) return;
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
        if (fraction < 0) {
            int vertical = entity.getBlockState().getValue(facing).getStepY();
            if (vertical != 0) poses.mulPose(Axis.ZP.rotationDegrees(
                    DialDetail.plateRotation(net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getYRot(), vertical)));
            String[] words = DialDetail.nameplate(entity.getBlockState().getBlock().getName().getString());
            for (int i = 0; i < words.length; i++) {
                poses.pushPose();
                poses.translate(0, words.length == 1 ? 0 : 0.068 - i * 0.136, 0);
                poses.mulPose(Axis.YP.rotationDegrees(180));
                int width = font.width(words[i]);
                float size = Math.min(0.013f, 0.46f / Math.max(1, width));
                poses.scale(size, -size, size);
                font.drawInBatch(words[i], -width * 0.5f, -4, 0xFFFFEACA, false,
                        poses.last().pose(), buffers, net.minecraft.client.gui.Font.DisplayMode.NORMAL, 0, light);
                poses.popPose();
            }
            poses.popPose();
            return;
        }
        if (entity instanceof ProbeBlockEntity probe && !probe.legend().isEmpty()
                && distanceSq < DialDetail.LEGEND * DialDetail.LEGEND) {
            poses.pushPose();
            poses.translate(0, -0.169, 0.005);
            poses.mulPose(Axis.YP.rotationDegrees(180));
            int width = font.width(probe.legend());
            float size = Math.min(0.010f, 0.43f / Math.max(1, width));
            poses.scale(size, -size, size);
            font.drawInBatch(probe.legend(), -width * 0.5f, -4, 0xFFFFEACA, false,
                    poses.last().pose(), buffers, net.minecraft.client.gui.Font.DisplayMode.NORMAL, 0, light);
            poses.popPose();
        }
        poses.mulPose(Axis.ZP.rotationDegrees(240 * fraction - 120));
        // Keep animation at all distances. Beyond twelve blocks one front quad
        // represents the entire moving assembly.
        var model = distanceSq < DialDetail.SOLID * DialDetail.SOLID ? needle : distant;
        model.render(poses, pointer.sprite().wrap(buffers.getBuffer(Sheets.solidBlockSheet())), light, overlay);
        poses.popPose();
    }
}
