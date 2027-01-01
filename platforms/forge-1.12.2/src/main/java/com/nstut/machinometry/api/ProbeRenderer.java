package com.nstut.machinometry.api;

import com.nstut.machinometry.forge.MachinometryForge;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;

@Mod.EventBusSubscriber(modid = "machinometry", value = Side.CLIENT)
public final class ProbeRenderer extends TileEntitySpecialRenderer<ProbeBlockEntity> {
    private static final ResourceLocation ALERT =
            new ResourceLocation("machinometry", "textures/block/workshop/alert.png");

    @SubscribeEvent public static void models(ModelRegistryEvent event) {
        ModelLoader.setCustomModelResourceLocation(MachinometryForge.CONFIGURATOR, 0,
                new ModelResourceLocation(MachinometryForge.CONFIGURATOR.getRegistryName(), "inventory"));
        for (Block block : MachinometryForge.METERS) {
            ModelLoader.setCustomModelResourceLocation(Item.getItemFromBlock(block), 0,
                    new ModelResourceLocation(block.getRegistryName(), "inventory"));
        }
        ClientRegistry.bindTileEntitySpecialRenderer(ProbeBlockEntity.class, new ProbeRenderer());
    }

    @Override public void render(ProbeBlockEntity entity, double x, double y, double z, float partial,
                                 int destroyStage, float alpha) {
        float fraction = entity.needle(partial);
        net.minecraft.block.state.IBlockState state = entity.getWorld().getBlockState(entity.getPos());
        if (!(state.getBlock() instanceof ProbeBlock)) return;
        // The dispatcher supplies coordinates relative to the interpolated view entity.
        net.minecraft.util.math.Vec3d offset = net.minecraft.client.renderer.ActiveRenderInfo.getCameraPosition();
        double dx = offset.x - x - .5, dy = offset.y - y - .5, dz = offset.z - z - .5;
        net.minecraft.util.EnumFacing face = state.getValue(ProbeBlock.FACING);
        if (entity.control().isFlow()) {
            if (dx * dx + dy * dy + dz * dz > DialDetail.SOLID * DialDetail.SOLID) return;
            net.minecraft.util.EnumFacing side = face.getYOffset() != 0 ? net.minecraft.util.EnumFacing.EAST : face.rotateY();
            String label = entity.legend().isEmpty() ? "..." : entity.legend();
            for (int i = 0; i < 2; i++, side = side.getOpposite()) {
                if (!DialDetail.sideVisible(dx, dz, side.getXOffset(), side.getZOffset())) continue;
                String arrow = face == net.minecraft.util.EnumFacing.UP ? "↑" : face == net.minecraft.util.EnumFacing.DOWN ? "↓" : i == 0 ? "→" : "←";
                String text = label + " " + arrow;
                int width = Minecraft.getMinecraft().fontRenderer.getStringWidth(text);
                float size = Math.min(.018f, .55f / width);
                GlStateManager.pushMatrix();
                GlStateManager.translate(x + .5, y + .5, z + .5);
                GlStateManager.rotate(-side.getHorizontalAngle(), 0, 1, 0);
                GlStateManager.translate(0, 0, DialDetail.SIDE_DEPTH);
                GlStateManager.scale(size, -size, size);
                GlStateManager.disableLighting();
                Minecraft.getMinecraft().fontRenderer.drawString(text, -width / 2, -4, entity.rateColor());
                GlStateManager.enableLighting();
                GlStateManager.popMatrix();
            }
            return;
        }
        if (!DialDetail.visible(dx, dy, dz, face.getXOffset(), face.getYOffset(), face.getZOffset())) return;
        if (fraction < 0 && dx * dx + dy * dy + dz * dz >= DialDetail.LEGEND * DialDetail.LEGEND) return;
        GlStateManager.pushMatrix();
        GlStateManager.translate(x + 0.5, y + 0.5, z + 0.5);
        switch (face) {
            case SOUTH: GlStateManager.rotate(180, 0, 1, 0); break;
            case EAST: GlStateManager.rotate(-90, 0, 1, 0); break;
            case WEST: GlStateManager.rotate(90, 0, 1, 0); break;
            case UP: GlStateManager.rotate(90, 1, 0, 0); break;
            case DOWN: GlStateManager.rotate(-90, 1, 0, 0); break;
            default: break;
        }
        GlStateManager.disableLighting();
        // Inline port faces reach the block boundary. Gauge faces are recessed two pixels.
        GlStateManager.translate(0, 0, ((ProbeBlock) state.getBlock()).inline() ? -0.505 : -0.385);
        GlStateManager.rotate(180, 0, 1, 0);
        int ink = DialDetail.ink(((ProbeBlock) state.getBlock()).instrument.id().startsWith("machinometry:"));
        if (fraction < 0) {
            if (dx * dx + dy * dy + dz * dz < DialDetail.LEGEND * DialDetail.LEGEND) {
                if (face.getYOffset() != 0) GlStateManager.rotate(DialDetail.plateRotation(
                        Minecraft.getMinecraft().getRenderManager().playerViewY, -face.getYOffset()), 0, 0, 1);
                String[] words = DialDetail.nameplate(entity.reading().warming()
                        ? entity.display().getUnformattedText() : entity.activeProbe().getLocalizedName());
                for (int i = 0; i < words.length; i++) {
                    GlStateManager.pushMatrix();
                    int width = Minecraft.getMinecraft().fontRenderer.getStringWidth(words[i]);
                    float scale = DialDetail.nameplateScale(width);
                    GlStateManager.translate(0, words.length == 1 ? 0 : 0.068 - i * 0.136, 0);
                    GlStateManager.scale(scale, -scale, scale);
                    Minecraft.getMinecraft().fontRenderer.drawString(words[i], -width / 2, -4, ink);
                    GlStateManager.popMatrix();
                }
            }
            GlStateManager.color(1, 1, 1, 1);
            GlStateManager.enableLighting();
            GlStateManager.popMatrix();
            return;
        }
        if (entity.powered) {
            // The Create alarm window sits above the dial. Other windows are below.
            GlStateManager.pushMatrix();
            GlStateManager.scale(1f / 16, -1f / 16, 1f / 16);
            GlStateManager.color(1, 1, 1, 1);
            bindTexture(ALERT);
            boolean crown = "machinometry_create".equals(state.getBlock().getRegistryName().getNamespace());
            Gui.drawModalRectWithCustomSizedTexture(-2, crown ? -7 : 6, 6, 7, 4, 1, 16, 16);
            GlStateManager.popMatrix();
        }
        if (dx * dx + dy * dy + dz * dz < DialDetail.LEGEND * DialDetail.LEGEND && !entity.legend().isEmpty()) {
            GlStateManager.pushMatrix();
            int width = Minecraft.getMinecraft().fontRenderer.getStringWidth(entity.legend());
            float scale = DialDetail.legendScale(width);
            GlStateManager.translate(0, -0.169, 0);
            GlStateManager.scale(scale, -scale, scale);
            Minecraft.getMinecraft().fontRenderer.drawString(entity.legend(), -width / 2, -4, ink);
            GlStateManager.popMatrix();
        }
        GlStateManager.rotate(120 - 240 * fraction, 0, 0, 1);
        GlStateManager.scale(0.005, -0.005, 0.005);
        Gui.drawRect(-2, -50, 2, 3, 0xffeb4428);
        Gui.drawRect(-5, -5, 5, 5, 0xffe8c884);
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.enableLighting();
        GlStateManager.popMatrix();
    }
}
