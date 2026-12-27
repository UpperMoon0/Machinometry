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
        for (Block block : MachinometryForge.METERS) {
            ModelLoader.setCustomModelResourceLocation(Item.getItemFromBlock(block), 0,
                    new ModelResourceLocation(block.getRegistryName(), "inventory"));
        }
        ClientRegistry.bindTileEntitySpecialRenderer(ProbeBlockEntity.class, new ProbeRenderer());
    }

    @Override public void render(ProbeBlockEntity entity, double x, double y, double z, float partial,
                                 int destroyStage, float alpha) {
        float fraction = entity.needle(partial);
        if (fraction < 0 || x * x + y * y + z * z > 1024) return;
        net.minecraft.block.state.IBlockState state = entity.getWorld().getBlockState(entity.getPos());
        if (!(state.getBlock() instanceof ProbeBlock)) return;
        GlStateManager.pushMatrix();
        GlStateManager.translate(x + 0.5, y + 0.5, z + 0.5);
        switch (state.getValue(ProbeBlock.FACING)) {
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
        if (entity.powered) {
            // Match the housing lamp's four-by-two texel crop exactly.
            GlStateManager.pushMatrix();
            GlStateManager.scale(1f / 16, -1f / 16, 1f / 16);
            GlStateManager.color(1, 1, 1, 1);
            bindTexture(ALERT);
            Gui.drawModalRectWithCustomSizedTexture(-2, 5, 6, 7, 4, 2, 16, 16);
            GlStateManager.popMatrix();
        }
        if (x * x + y * y + z * z < 81 && !entity.legend().isEmpty()) {
            GlStateManager.pushMatrix();
            int width = Minecraft.getMinecraft().fontRenderer.getStringWidth(entity.legend());
            float scale = Math.min(0.010f, 0.43f / Math.max(1, width));
            GlStateManager.translate(0, -0.169, 0);
            GlStateManager.scale(scale, -scale, scale);
            Minecraft.getMinecraft().fontRenderer.drawString(entity.legend(), -width / 2, -4, 0xFFFFEACA);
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
