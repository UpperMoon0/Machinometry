package com.nstut.machinometry.ponder;

import com.nstut.machinometry.api.ProbeBlock;
import com.nstut.machinometry.api.ProbeBlockEntity;
import com.simibubi.create.foundation.ponder.PonderRegistrationHelper;
import com.simibubi.create.foundation.ponder.elements.InputWindowElement;
import com.simibubi.create.foundation.utility.Pointing;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.state.Property;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.Direction;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;

/** Create 0.3 bundles the original Ponder API. */
public final class WorkshopScenes {
    private static <T extends Comparable<T>> BlockState apply(BlockState state, Property<T> property, String value) {
        return property.getValue(value).map(v -> state.setValue(property, v)).orElse(state);
    }

    private static BlockState resolve(Assembly.Part part) {
        Block block = ForgeRegistries.BLOCKS.getValue(new ResourceLocation(part.block));
        BlockState state = block.defaultBlockState();
        for (String setting : part.properties.split(",")) {
            int split = setting.indexOf('=');
            if (split < 0) continue;
            Property<?> property = block.getStateDefinition().getProperty(setting.substring(0, split));
            if (property != null) state = apply(state, property, setting.substring(split + 1));
        }
        return state;
    }

    public static void register() {
        PonderRegistrationHelper helper = new PonderRegistrationHelper("machinometry");
        for (ResourceLocation id : ForgeRegistries.BLOCKS.getKeys()) {
            if (!Workshop.accepts(id.getNamespace())) continue;
            net.minecraft.block.Block block = ForgeRegistries.BLOCKS.getValue(id);
            Assembly plan = Assembly.layout(id.getNamespace(), id.getPath(),
                    name -> ForgeRegistries.BLOCKS.containsKey(new ResourceLocation(name)));
            if (plan == null) continue;
            String plate = plan.size == 5 ? "workshop" : "workshop_" + plan.size;
            helper.addStoryBoard(new ResourceLocation(com.nstut.machinometry.api.ProbeModes.primary(id.toString())), plate, (scene, util) -> {
                String key = "machinometry.ponder." + id.getNamespace() + "_" + id.getPath();
                scene.title(id.getNamespace() + "_" + id.getPath(), I18n.get(key + ".header"));
                int x = plan.x, y = plan.y, z = plan.z;
                int edge = plan.size - 1;
                scene.configureBasePlate(0, 0, plan.size);
                scene.scaleSceneView(plan.inline ? 1.55f : plan.height <= 2 ? 1.25f : plan.height >= 6 ? 0.75f : plan.height == 5 ? 0.87f : 1.0f);
                scene.showBasePlate();
                scene.idle(8);
                for (Assembly.Part part : plan.parts) {
                    int px = x + part.x, py = y + part.y, pz = z + part.z;
                    scene.world.setBlock(util.grid.at(px, py, pz), resolve(part), false);
                    if (part.block.equals("mekanismgenerators:turbine_rotor"))
                        scene.world.modifyTileNBT(util.select.position(px, py, pz),
                                net.minecraft.tileentity.TileEntity.class, tag -> {
                                    tag.putInt("blades", 2);
                                    tag.putInt("position", 0);
                                });
                }
                // Build from the bottom up, leaving the front open to expose
                // the internals before the player sees the mounting surface.
                boolean cutaway = plan.cutaway;
                for (int layer = 1; layer <= plan.height; layer++) {
                    scene.world.showSection(util.select.fromTo(0, layer, cutaway ? z + 1 : z,
                            edge, layer, edge), Direction.DOWN);
                    if (plan.height > 1) scene.idle(12);
                }
                if (cutaway) {
                    scene.idle(25);
                    scene.world.showSection(util.select.fromTo(0, 1, z, edge, plan.height, z), Direction.SOUTH);
                }
                scene.idle(18);
                scene.overlay.showText(100).text(I18n.get(key + ".text_1"))
                        .pointAt(util.vector.centerOf(x, y, z));
                scene.idle(34);
                // Ponder has no server ticks to fit a collar to its east-west transmitter.
                BlockState mounted = block.defaultBlockState();
                if (id.getNamespace().equals("machinometry_mekanism") && Workshop.endpoint(id.getPath()) != null) {
                    Property<?> clamp = block.getStateDefinition().getProperty("clamp");
                    if (clamp != null) mounted = apply(mounted, clamp, "x");
                }
                scene.world.setBlock(util.grid.at(x, y, z - 1), mounted, false);
                WorkshopReading example = id.getNamespace().equals("machinometry")
                        ? WorkshopReading.base(id.getPath(), false)
                        : WorkshopReading.probe(((ProbeBlock) block).instrument());
                scene.world.modifyTileEntity(util.grid.at(x, y, z - 1), ProbeBlockEntity.class,
                        probe -> probe.setPonderReading(example.sample));
                scene.world.showSection(util.select.position(x, y, z - 1), Direction.SOUTH);
                if (plan.inline) {
                    scene.idle(20);
                    scene.world.showSection(util.select.position(x, y, z - 2), Direction.DOWN);
                }
                scene.idle(70);
                if (plan.inline) {
                    // Keep both ports connected and turn toward the live side display.
                    scene.rotateCameraY(90);
                    scene.idle(20);
                }
                scene.overlay.showControls(new InputWindowElement(
                        util.vector.topOf(x, y, z - 1), Pointing.DOWN).rightClick(), 35);
                scene.idle(40);
                scene.overlay.showText(120).text(I18n.get(key + ".text_2"))
                        .pointAt(util.vector.topOf(x, y, z - 1));
                scene.idle(125);
                // Create 0.3 has no text parameters, so the legacy captions are preformatted.
                scene.overlay.showText(95).text(I18n.get(key + ".text_3"))
                        .pointAt(util.vector.centerOf(x, y, z - 1));
                scene.idle(100);
                scene.markAsFinished();
            });
        }
    }
}
