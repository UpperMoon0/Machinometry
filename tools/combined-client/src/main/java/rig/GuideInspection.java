package rig;

import appeng.items.tools.GuideItem;
import com.nstut.machinometry.api.InlineMeter;
import com.nstut.machinometry.api.ProbeBlockEntity;
import com.nstut.machinometry.api.StorageGauge;
import guideme.Guides;
import guideme.PageAnchor;
import guideme.indices.ItemIndex;
import guideme.internal.screen.GuideScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Inspect the actual guide indices after the client's resource reload. */
final class GuideInspection {
    private static final String[] TARGETS = {
        "machinometry:energy_flow_meter", "machinometry_mekanism:chemical_tank",
        "machinometry_refined_storage:device_counter"
    };

    private static final java.util.List<ResourceLocation> scenes = new java.util.ArrayList<>();
    // RIG_GUIDE_FOCUS=1 keeps all route checks but captures two stages
    // of just these representative lessons on a software-rendered client.
    private static final boolean FOCUS = "1".equals(System.getenv("RIG_GUIDE_FOCUS"));
    private static final java.util.Set<String> EXAMPLES = java.util.Set.of(
            "machinometry:item_flow_meter", "machinometry:fluid_flow_meter", "machinometry:energy_flow_meter",
            "machinometry_mekanism:chemical_tank", "machinometry:inventory_gauge",
            "machinometry_refined_storage:device_counter", "machinometry_create:precision_tachometer",
            "machinometry_create:fluid_tank_gauge", "machinometry_create:press_cycle_gauge");
    private static final int FRAMES = 16;
    private static final int DURATION = FOCUS ? 2 * FRAMES : FRAMES;

    static void tick(Minecraft mc, int tick) {
        if (tick == 30) verify();
        if (tick >= 40 && tick < 115) {
            int frame = tick - 40;
            var item = ResourceLocation.parse(TARGETS[frame / 25]);
            if (frame % 25 == 0) {
                var guide = Guides.getById(ResourceLocation.parse("machinometry:workshop"));
                PageAnchor anchor = guide.getIndex(ItemIndex.class).get(item);
                mc.setScreen(GuideScreen.openNew(guide, anchor));
            }
            if (frame % 25 == 19) capture(mc, "guide-" + item.getPath());
        }
        if (tick == 116) mc.setScreen(null);
        if (tick >= 130 && tick < 130 + scenes.size() * DURATION) {
            int frame = tick - 130;
            var item = scenes.get(frame / DURATION);
            boolean early = FOCUS && frame % DURATION < FRAMES;
            if (frame % FRAMES == 0) inspect(mc, item, early);
            if (frame % FRAMES == FRAMES - 2) capture(mc, "ponder-" + item.getPath() + (early ? "-early" : ""));
        }
        if (tick == 135 + scenes.size() * DURATION) mc.stop();
    }

    private static void inspect(Minecraft mc, ResourceLocation item, boolean early) {
        try {
            Class<?> ui = Class.forName("net.createmod.ponder.foundation.ui.PonderUI");
            Screen screen = (Screen) ui.getMethod("of", ResourceLocation.class).invoke(null, item);
            mc.setScreen(screen);
            var scene = ui.getMethod("getActiveScene").invoke(screen);
            int length = (int) scene.getClass().getMethod("getTotalTime").invoke(scene);
            boolean create = item.getNamespace().equals("machinometry_create");
            String title = (String) scene.getClass().getMethod("getTitle").invoke(scene);
            String key = (create ? item.getNamespace() + ".ponder." :
                    "machinometry.ponder." + item.getNamespace() + "_") + item.getPath() + ".header";
            if (!net.minecraft.client.resources.language.I18n.exists(key)
                    || !title.equals(net.minecraft.client.resources.language.I18n.get(key)))
                throw new AssertionError("Wrong title for " + item + " " + title);
            var seek = ui.getMethod("seekToTime", int.class);
            var world = (net.minecraft.world.level.Level) scene.getClass().getMethod("getWorld").invoke(scene);
            float initial = -1;
            if (create) {
                var dial = new BlockPos(3, 2, 2);
                seek.invoke(screen, 90);
                initial = needle(mc, item, world.getBlockEntity(dial), 90);
                int change = item.getPath().equals("machine_uptime_meter") ? 280 : 210;
                seek.invoke(screen, change);
                float changed = needle(mc, item, world.getBlockEntity(dial), change);
                if (initial == changed) throw new AssertionError("Stuck needle for " + item);
                if (early) return;
            }
            int time = length - (early ? 189 : 58);
            seek.invoke(screen, time);
            int matches = 0, links = 0, boards = 0;
            for (var pos : BlockPos.betweenClosed(0, 1, 0, 10, 11, 10)) {
                var block = world.getBlockState(pos).getBlock();
                var id = BuiltInRegistries.BLOCK.getKey(block);
                if (id.equals(item)) {
                    matches++;
                    if (id.getNamespace().equals("machinometry") && id.getPath().endsWith("_flow_meter")) {
                        String expected = switch (id.getPath()) {
                            case "energy_flow_meter" -> "500 FE/s";
                            case "item_flow_meter" -> "32 items/s";
                            case "fluid_flow_meter" -> "500 mB/s";
                            default -> throw new AssertionError("Missing flow example for " + id);
                        };
                        if (!(world.getBlockEntity(pos) instanceof InlineMeter meter)
                                || mc.getBlockEntityRenderDispatcher().getRenderer(meter) == null
                                || !expected.equals(meter.displayRate()))
                            throw new AssertionError("Missing rendered " + expected + " on " + id);
                        continue;
                    }
                    float value = needle(mc, item, world.getBlockEntity(pos), time);
                    if (create && value != initial)
                        throw new AssertionError("Needle did not reset for " + item);
                    if (!create && value == 0)
                        throw new AssertionError("Empty example reading for " + item);
                }
                if (id.toString().equals("create:display_link")) links++;
                if (id.toString().equals("create:display_board")) boards++;
            }
            if (create && (links != 1 || boards == 0))
                throw new AssertionError("Missing display hardware for " + item);
            if (matches != 1) throw new AssertionError("Wrong instrument count " + item + " " + matches);
            System.out.println("RIG mounted " + item + " " + matches + " " + title);
        } catch (ReflectiveOperationException ex) {
            throw new AssertionError(item.toString(), ex);
        }
    }

    // Check the interpolated value used by ProbeRenderer. A valid NBT value
    // can still leave a needle stuck at its previous angle on Ponder's clock.
    private static float needle(Minecraft mc, ResourceLocation item, BlockEntity entity, int time)
            throws ReflectiveOperationException {
        if (!(entity instanceof ProbeBlockEntity || entity instanceof StorageGauge)
                || mc.getBlockEntityRenderDispatcher().getRenderer(entity) == null)
            throw new AssertionError("Missing rendered dial for " + item);
        Class<?> type = entity instanceof StorageGauge ? StorageGauge.class : ProbeBlockEntity.class;
        var sample = type.getDeclaredMethod("needle", float.class);
        sample.setAccessible(true);
        float value = (float) sample.invoke(entity, 0.5f);
        if (!(value >= 0 && value <= 1)) throw new AssertionError("No needle for " + item + " at " + time);
        // Compare the displayed angle with the examples described in the captions.
        float expected = switch (item.getPath()) {
            case "chemical_tank", "inventory_gauge", "tank_gauge", "energy_gauge", "device_counter" -> 0.5f;
            case "precision_tachometer" -> time == 210 ? 0.5f : 0.25f;
            case "fluid_tank_gauge" -> time == 210 ? 0.75f : 0.25f;
            case "press_cycle_gauge" -> time == 210 ? 0.5f : 0;
            default -> value;
        };
        if (value != expected)
            throw new AssertionError(item + " tick " + time + " expected " + expected + ", saw " + value);
        System.out.println("RIG needle " + item + " tick " + time + " fraction " + value);
        return value;
    }

    private static void capture(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(),
                msg -> System.out.println("RIG " + msg));
    }

    private static void verify() {
        var workshop = Guides.getById(ResourceLocation.parse("machinometry:workshop"));
        var aeGuide = Guides.getById(GuideItem.GUIDE_ID);
        int checked = 0;
        try {
            // Ponder is nested inside Create and unavailable on the compile classpath.
            var access = Class.forName("net.createmod.ponder.foundation.PonderIndex")
                    .getMethod("getSceneAccess").invoke(null);
            var registry = Class.forName("net.createmod.ponder.api.registration.SceneRegistryAccess");
            var entries = (java.util.Collection<?>) registry.getMethod("getRegisteredEntries").invoke(access);
            var counts = new java.util.HashMap<Object, Integer>();
            for (Object entry : entries)
                counts.merge(((java.util.Map.Entry<?, ?>) entry).getKey(), 1, Integer::sum);
            for (var id : BuiltInRegistries.ITEM.keySet()) {
                if (!id.getNamespace().startsWith("machinometry") || !BuiltInRegistries.BLOCK.containsKey(id)) continue;
                boolean ae = id.getNamespace().equals("machinometry_ae2");
                boolean create = id.getNamespace().equals("machinometry_create");
                int count = counts.getOrDefault(id, 0);
                if (count != (ae ? 0 : 1)) throw new AssertionError(count + " Ponder scenes for " + id);
                var anchor = workshop.getIndex(ItemIndex.class).get(id);
                var article = aeGuide.getIndex(ItemIndex.class).get(id);
                if ((anchor != null) != (!ae && !create) || (article != null) != ae)
                    throw new AssertionError("Unexpected guide registration for " + id);
                if (anchor != null && workshop.getPage(anchor.pageId()) == null)
                    throw new AssertionError("Missing guide page for " + id);
                if (article != null && aeGuide.getPage(article.pageId()) == null)
                    throw new AssertionError("Missing AE2 article for " + id);
                if (count == 1) scenes.add(id);
                checked++;
            }
        } catch (ReflectiveOperationException ex) {
            throw new AssertionError(ex);
        }
        scenes.sort(java.util.Comparator.comparingInt(id -> switch (id.getPath()) {
            case "matrix_output_fe", "chemical_flow", "cable_flow", "pump_flow_meter",
                 "engine_efficiency_meter", "disk_occupancy" -> 0;
            default -> 1;
        }));
        if (checked != 121) throw new AssertionError("Unexpected instrument count " + checked);
        if (FOCUS) {
            scenes.removeIf(item -> !EXAMPLES.contains(item.toString()));
            if (scenes.size() != EXAMPLES.size()) throw new AssertionError("Missing focused lesson");
        }
        System.out.println("RIG guide routes " + checked);
    }
}
