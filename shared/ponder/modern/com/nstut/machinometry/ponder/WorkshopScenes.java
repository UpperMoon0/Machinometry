package com.nstut.machinometry.ponder;

import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/** Loaded exclusively by the client after checking for Ponder. */
public final class WorkshopScenes implements PonderPlugin {
    public static void register() {
        PonderIndex.addPlugin(new WorkshopScenes());
    }

    @Override public String getModId() {
        return "machinometry";
    }

    @Override public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        for (var id : BuiltInRegistries.BLOCK.keySet()) {
            if (!Workshop.accepts(id.getNamespace())) continue;
            var block = BuiltInRegistries.BLOCK.getOptional(id).orElseThrow();
            var item = ResourceLocation.tryParse(Workshop.target(id.getNamespace(), id.getPath()));
            var target = BuiltInRegistries.ITEM.getOptional(item);
            boolean inline = id.getPath().endsWith("_flow_meter");
            var socket = id.getNamespace().endsWith("_mekanism") ? Blocks.CYAN_TERRACOTTA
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
                scene.world().setBlock(util.grid().at(2, 1, 3), socket.defaultBlockState(), false);
                scene.world().showSection(util.select().position(2, 1, 3), Direction.DOWN);
                scene.idle(18);
                target.ifPresent(icon -> scene.overlay().showControls(util.vector().topOf(2, 1, 3),
                        Pointing.DOWN, 36).withItem(new ItemStack(icon)));
                scene.idle(40);
                scene.overlay().showText(110).text(I18n.get(key + ".text_1"))
                        .pointAt(util.vector().topOf(2, 1, 3));
                scene.idle(28);
                scene.world().setBlock(util.grid().at(2, 1, 2), block.defaultBlockState(), false);
                scene.world().showSection(util.select().position(2, 1, 2), Direction.SOUTH);
                scene.idle(35);
                if (inline) {
                    scene.world().setBlock(util.grid().at(2, 1, 1), socket.defaultBlockState(), false);
                    scene.world().showSection(util.select().position(2, 1, 1), Direction.DOWN);
                }
                scene.idle(52);
                scene.overlay().showControls(util.vector().topOf(2, 1, 2), Pointing.DOWN, 35).rightClick();
                scene.idle(40);
                scene.overlay().showText(120).text(I18n.get(key + ".text_2"))
                        .pointAt(util.vector().topOf(2, 1, 2));
                scene.idle(125);
                scene.markAsFinished();
            });
        }
    }
}
