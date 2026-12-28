package com.nstut.machinometry.api;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.nstut.machinometry.forge.MachinometryForge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.model.ModelRenderer;
import net.minecraft.client.renderer.tileentity.TileEntityRenderer;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.vector.Vector3f;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = "machinometry", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ProbeRenderer<T extends ProbeBlockEntity> extends TileEntityRenderer<T> {
    private final ModelRenderer needle = new ModelRenderer(16, 16, 7, 5);
    private final RenderType pointer = RenderType.entitySolid(
            new ResourceLocation("machinometry", "textures/block/workshop/alert.png"));

    private ProbeRenderer(TileEntityRendererDispatcher dispatcher) {
        super(dispatcher);
        needle.addBox(-0.18f, -0.65f, -0.2f, 0.36f, 4.65f, 0.24f);
        needle.addBox(-0.48f, -0.48f, -0.32f, 0.96f, 0.96f, 0.24f);
    }

    @SubscribeEvent public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            ClientRegistry.bindTileEntityRenderer(MachinometryForge.TYPE.get(), ProbeRenderer::new);
            ClientRegistry.bindTileEntityRenderer(MachinometryForge.FLOW.get(), ProbeRenderer::new);
        });
    }

    @Override public void render(T entity, float partial, MatrixStack poses, IRenderTypeBuffer buffers,
                                 int light, int overlay) {
        float fraction = entity.needle(partial);
        if (!(entity.getBlockState().getBlock() instanceof ProbeBlock)) return;
        ProbeBlock block = (ProbeBlock) entity.getBlockState().getBlock();
        Minecraft client = Minecraft.getInstance();
        net.minecraft.util.math.vector.Vector3d camera = client.gameRenderer.getMainCamera().getPosition();
        double dx = camera.x - entity.getBlockPos().getX() - .5;
        double dy = camera.y - entity.getBlockPos().getY() - .5;
        double dz = camera.z - entity.getBlockPos().getZ() - .5;
        net.minecraft.util.Direction face = entity.getBlockState().getValue(block.facing());
        boolean scene = entity.getLevel() != client.level;
        if (entity.control().isFlow()) {
            if (!scene && dx * dx + dy * dy + dz * dz > DialDetail.SOLID * DialDetail.SOLID) return;
            net.minecraft.util.Direction side = face.getStepY() != 0 ? net.minecraft.util.Direction.EAST : face.getClockWise();
            String label = entity.legend().isEmpty() ? "..." : entity.legend();
            for (int i = 0; i < 2; i++, side = side.getOpposite()) {
                if (!scene && !DialDetail.sideVisible(dx, dz, side.getStepX(), side.getStepZ())) continue;
                String arrow = face.getStepY() > 0 ? "↑" : face.getStepY() < 0 ? "↓" : i == 0 ? "→" : "←";
                String text = label + " " + arrow;
                int width = client.font.width(text);
                float size = Math.min(.018f, .55f / width);
                poses.pushPose();
                poses.translate(.5, .5, .5);
                poses.mulPose(Vector3f.YP.rotationDegrees(-side.toYRot()));
                poses.translate(0, 0, DialDetail.SIDE_DEPTH);
                poses.scale(size, -size, size);
                client.font.drawInBatch(text, -width * .5f, -4, entity.rateColor(), false,
                        poses.last().pose(), buffers, false, 0, light);
                poses.popPose();
            }
            return;
        }
        if (!scene && !DialDetail.visible(dx, dy, dz, face.getStepX(), face.getStepY(), face.getStepZ())) return;
        if (!scene && fraction < 0 && dx * dx + dy * dy + dz * dz >= DialDetail.LEGEND * DialDetail.LEGEND) return;
        poses.pushPose();
        poses.translate(0.5, 0.5, 0.5);
        switch (face) {
            case SOUTH: poses.mulPose(Vector3f.YP.rotationDegrees(180)); break;
            case EAST: poses.mulPose(Vector3f.YP.rotationDegrees(-90)); break;
            case WEST: poses.mulPose(Vector3f.YP.rotationDegrees(90)); break;
            case UP: poses.mulPose(Vector3f.XP.rotationDegrees(90)); break;
            case DOWN: poses.mulPose(Vector3f.XP.rotationDegrees(-90)); break;
            default: break;
        }
        poses.translate(0, 0, entity instanceof MachinometryForge.FlowMeterBlockEntity ? -0.51 : -0.385);
        int ink = DialDetail.ink(block.instrument.id().startsWith("machinometry:"));
        if (fraction < 0) {
            FontRenderer font = client.font;
            int vertical = face.getStepY();
            if (vertical != 0) poses.mulPose(Vector3f.ZP.rotationDegrees(
                    DialDetail.plateRotation(client.gameRenderer.getMainCamera().getYRot(), vertical)));
            String[] words = DialDetail.nameplate(entity.reading().warming()
                    ? entity.display().getString() : entity.getBlockState().getBlock().getName().getString());
            for (int i = 0; i < words.length; i++) {
                poses.pushPose();
                poses.translate(0, words.length == 1 ? 0 : 0.068 - i * 0.136, 0);
                poses.mulPose(Vector3f.YP.rotationDegrees(180));
                int width = font.width(words[i]);
                float size = DialDetail.nameplateScale(width);
                poses.scale(size, -size, size);
                font.drawInBatch(words[i], -width * 0.5f, -4, ink, false,
                        poses.last().pose(), buffers, false, 0, light);
                poses.popPose();
            }
            poses.popPose();
            return;
        }
        if (!entity.legend().isEmpty() && (scene || dx * dx + dy * dy + dz * dz < DialDetail.LEGEND * DialDetail.LEGEND)) {
            FontRenderer font = client.font;
            poses.pushPose();
            poses.translate(0, -0.169, 0.005);
            poses.mulPose(Vector3f.YP.rotationDegrees(180));
            int width = font.width(entity.legend());
            float size = DialDetail.legendScale(width);
            poses.scale(size, -size, size);
            font.drawInBatch(entity.legend(), -width * 0.5f, -4, ink, false,
                    poses.last().pose(), buffers, false, 0, light);
            poses.popPose();
        }
        poses.mulPose(Vector3f.ZP.rotationDegrees(240 * fraction - 120));
        needle.render(poses, buffers.getBuffer(pointer), light, overlay);
        poses.popPose();
    }
}
