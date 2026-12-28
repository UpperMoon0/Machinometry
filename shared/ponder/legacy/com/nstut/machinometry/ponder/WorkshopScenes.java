package com.nstut.machinometry.ponder;

import com.simibubi.create.foundation.ponder.PonderRegistrationHelper;
import com.simibubi.create.foundation.ponder.elements.InputWindowElement;
import com.simibubi.create.foundation.utility.Pointing;
import net.minecraft.block.Blocks;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Direction;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;

/** Create 0.3 bundles the original Ponder API. */
public final class WorkshopScenes {
    public static void register() {
        PonderRegistrationHelper helper = new PonderRegistrationHelper("machinometry");
        for (ResourceLocation id : ForgeRegistries.BLOCKS.getKeys()) {
            if (!Workshop.accepts(id.getNamespace())) continue;
            net.minecraft.block.Block block = ForgeRegistries.BLOCKS.getValue(id);
            ResourceLocation item = new ResourceLocation(Workshop.target(id.getNamespace(), id.getPath()));
            net.minecraft.item.Item target = ForgeRegistries.ITEMS.getValue(item);
            if (target == null && id.getPath().equals("crafter_slots"))
                target = ForgeRegistries.ITEMS.getValue(new ResourceLocation("refinedstorage", "crafter"));
            final net.minecraft.item.Item icon = target;
            boolean inline = id.getPath().endsWith("_flow_meter");
            net.minecraft.block.Block socket = id.getNamespace().endsWith("_mekanism") ? Blocks.CYAN_TERRACOTTA
                    : id.getNamespace().endsWith("_refined_storage") ? Blocks.LIGHT_BLUE_TERRACOTTA
                    : id.getPath().startsWith("energy_") ? Blocks.RED_STAINED_GLASS
                    : item.getPath().equals("barrel") ? Blocks.BARREL : Blocks.BLUE_STAINED_GLASS;
            helper.addStoryBoard(id, "workshop", (scene, util) -> {
                String key = "machinometry.ponder." + id.getNamespace() + "_" + id.getPath();
                scene.title(id.getNamespace() + "_" + id.getPath(), I18n.get(key + ".header"));
                scene.configureBasePlate(0, 0, 5);
                scene.scaleSceneView(1.25f);
                scene.showBasePlate();
                scene.idle(8);
                scene.world.setBlock(util.grid.at(2, 1, 3), socket.defaultBlockState(), false);
                scene.world.showSection(util.select.position(2, 1, 3), Direction.DOWN);
                scene.idle(18);
                if (icon != null) scene.overlay.showControls(new InputWindowElement(
                        util.vector.topOf(2, 1, 3), Pointing.DOWN).withItem(new ItemStack(icon)), 36);
                scene.idle(40);
                scene.overlay.showText(110).text(I18n.get(key + ".text_1"))
                        .pointAt(util.vector.topOf(2, 1, 3));
                scene.idle(28);
                scene.world.setBlock(util.grid.at(2, 1, 2), block.defaultBlockState(), false);
                scene.world.showSection(util.select.position(2, 1, 2), Direction.SOUTH);
                scene.idle(35);
                if (inline) {
                    scene.world.setBlock(util.grid.at(2, 1, 1), socket.defaultBlockState(), false);
                    scene.world.showSection(util.select.position(2, 1, 1), Direction.DOWN);
                }
                scene.idle(52);
                scene.overlay.showControls(new InputWindowElement(
                        util.vector.topOf(2, 1, 2), Pointing.DOWN).rightClick(), 35);
                scene.idle(40);
                scene.overlay.showText(120).text(I18n.get(key + ".text_2"))
                        .pointAt(util.vector.topOf(2, 1, 2));
                scene.idle(125);
                scene.markAsFinished();
            });
        }
    }
}
