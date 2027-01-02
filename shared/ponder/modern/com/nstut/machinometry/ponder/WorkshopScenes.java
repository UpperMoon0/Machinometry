package com.nstut.machinometry.ponder;

import com.nstut.machinometry.api.ProbeBlock;
import com.nstut.machinometry.api.ProbeBlockEntity;
import com.nstut.machinometry.api.StorageGauge;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.registration.SharedTextRegistrationHelper;
import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/** Loaded exclusively by the client after checking for Ponder. */
public final class WorkshopScenes implements PonderPlugin {
    private static <T extends Comparable<T>> BlockState apply(BlockState state, Property<T> property, String value) {
        return property.getValue(value).map(v -> state.setValue(property, v)).orElse(state);
    }

    private static BlockState resolve(Assembly.Part part) {
        Block block = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.tryParse(part.block)).orElseThrow();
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
        PonderIndex.addPlugin(new WorkshopScenes());
    }

    @Override public String getModId() {
        return "machinometry";
    }

    @Override public void registerSharedText(SharedTextRegistrationHelper helper) {
        helper.registerSharedText("example_reading", "Example reading — %s");
    }

    @Override public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        for (var id : BuiltInRegistries.BLOCK.keySet()) {
            if (!Workshop.accepts(id.getNamespace())) continue;
            var block = BuiltInRegistries.BLOCK.getOptional(id).orElseThrow();
            Assembly plan = Assembly.layout(id.getNamespace(), id.getPath(),
                    name -> BuiltInRegistries.BLOCK.containsKey(ResourceLocation.tryParse(name)));
            if (plan == null) continue;
            String plate = plan.size == 5 ? "workshop" : "workshop_" + plan.size;
            helper.addStoryBoard(ResourceLocation.tryParse(com.nstut.machinometry.api.ProbeModes.primary(id.toString())), plate, (scene, util) -> {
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
                    scene.world().setBlock(util.grid().at(px, py, pz), resolve(part), false);
                    var initialize = WorkshopPreview.initializer(part.block);
                    if (initialize != null)
                        scene.world().modifyBlockEntity(util.grid().at(px, py, pz),
                                net.minecraft.world.level.block.entity.BlockEntity.class, initialize);
                    // Ponder invokes the miner's area renderer without the normal
                    // shouldRender check. Confine its preview to the floor below it.
                    if (part.block.equals("mekanism:digital_miner"))
                        scene.world().modifyBlockEntityNBT(util.select().position(px, py, pz),
                                net.minecraft.world.level.block.entity.BlockEntity.class, tag -> {
                                    tag.putInt("radius", 0);
                                    tag.putInt("min", 0);
                                    tag.putInt("max", 1);
                                });
                    if (part.block.equals("mekanismgenerators:turbine_rotor"))
                        scene.world().modifyBlockEntityNBT(util.select().position(px, py, pz),
                                net.minecraft.world.level.block.entity.BlockEntity.class, tag -> {
                                    tag.putInt("blades", 2);
                                    tag.putInt("position", 0);
                                });
                }
                // Build from the bottom up, leaving the front open to expose
                // the internals before the player sees the mounting surface.
                boolean cutaway = plan.cutaway;
                for (int layer = 1; layer <= plan.height; layer++) {
                    scene.world().showSection(util.select().fromTo(0, layer, cutaway ? z + 1 : z,
                            edge, layer, edge), Direction.DOWN);
                    if (plan.height > 1) scene.idle(12);
                }
                if (cutaway) {
                    scene.idle(25);
                    scene.world().showSection(util.select().fromTo(0, 1, z, edge, plan.height, z), Direction.SOUTH);
                }
                scene.idle(18);
                scene.overlay().showText(100).text(I18n.get(key + ".text_1"))
                        .pointAt(util.vector().centerOf(x, y, z));
                scene.idle(34);
                // Ponder has no server ticks to fit a collar to its east-west transmitter.
                BlockState mounted = block.defaultBlockState();
                if (id.getNamespace().equals("machinometry_mekanism") && Workshop.endpoint(id.getPath()) != null) {
                    Property<?> clamp = block.getStateDefinition().getProperty("clamp");
                    if (clamp != null) mounted = apply(mounted, clamp, "x");
                }
                scene.world().setBlock(util.grid().at(x, y, z - 1), mounted, false);
                WorkshopReading example;
                if (block instanceof ProbeBlock probe) {
                    example = WorkshopReading.probe(probe.instrument());
                    scene.world().modifyBlockEntity(util.grid().at(x, y, z - 1), ProbeBlockEntity.class,
                            entity -> entity.setPonderReading(example.sample));
                } else {
                    // Base instruments are loader-specific.
                    boolean fabric = block.getClass().getPackageName().equals("com.nstut.machinometry.fabric");
                    example = WorkshopReading.base(id.getPath(), fabric);
                    if (plan.inline)
                        scene.world().modifyBlockEntity(util.grid().at(x, y, z - 1),
                                com.nstut.machinometry.api.InlineMeter.class, meter -> meter.showExample(example.label));
                    else
                        scene.world().modifyBlockEntityNBT(util.select().position(x, y, z - 1),
                                StorageGauge.class, tag -> {
                                    tag.putInt("Fill", example.fill());
                                    tag.putString("GaugeLabel", example.dialLabel);
                                });
                }
                scene.world().showSection(util.select().position(x, y, z - 1), Direction.SOUTH);
                if (plan.inline) {
                    scene.idle(20);
                    scene.world().showSection(util.select().position(x, y, z - 2), Direction.DOWN);
                }
                scene.idle(70);
                if (plan.inline) {
                    // Keep both ports connected and turn toward the live side display.
                    scene.rotateCameraY(90);
                    scene.idle(20);
                }
                scene.overlay().showControls(util.vector().topOf(x, y, z - 1), Pointing.DOWN, 35).rightClick();
                scene.idle(40);
                scene.overlay().showText(120).text(I18n.get(key + ".text_2"))
                        .pointAt(util.vector().topOf(x, y, z - 1));
                scene.idle(125);
                scene.overlay().showText(95).sharedText("example_reading", example.label)
                        .pointAt(util.vector().centerOf(x, y, z - 1));
                scene.idle(100);
                scene.markAsFinished();
            });
        }
    }
}
