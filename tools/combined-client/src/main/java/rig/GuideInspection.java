package rig;

import appeng.items.tools.GuideItem;
import guideme.Guides;
import guideme.PageAnchor;
import guideme.indices.ItemIndex;
import guideme.internal.screen.GuideScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

/** Inspect the actual guide indices after the client's resource reload. */
final class GuideInspection {
    private static final String[] TARGETS = {
        "machinometry:energy_flow_meter", "machinometry_mekanism:chemical_tank",
        "machinometry_refined_storage:device_counter"
    };

    private static final java.util.List<ResourceLocation> scenes = new java.util.ArrayList<>();
    private static final int FRAMES = 16;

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
        if (tick >= 130 && tick < 130 + scenes.size() * FRAMES) {
            int frame = tick - 130;
            var item = scenes.get(frame / FRAMES);
            if (frame % FRAMES == 0) inspect(mc, item);
            if (frame % FRAMES == FRAMES - 2) capture(mc, "ponder-" + item.getPath());
        }
        if (tick == 135 + scenes.size() * FRAMES) mc.stop();
    }

    private static void inspect(Minecraft mc, ResourceLocation item) {
        try {
            Class<?> ui = Class.forName("net.createmod.ponder.foundation.ui.PonderUI");
            Screen screen = (Screen) ui.getMethod("of", ResourceLocation.class).invoke(null, item);
            mc.setScreen(screen);
            var scene = ui.getMethod("getActiveScene").invoke(screen);
            int length = (int) scene.getClass().getMethod("getTotalTime").invoke(scene);
            boolean create = item.getNamespace().equals("machinometry_create");
            String title = (String) scene.getClass().getMethod("getTitle").invoke(scene);
            if (create) {
                String key = item.getNamespace() + ".ponder." + item.getPath() + ".header";
                if (!net.minecraft.client.resources.language.I18n.exists(key)
                        || !title.equals(net.minecraft.client.resources.language.I18n.get(key)))
                    throw new AssertionError("Wrong title for " + item + " " + title);
            }
            int time = create ? length - 58 : length - 189;
            ui.getMethod("seekToTime", int.class).invoke(screen, time);
            var world = (net.minecraft.world.level.Level) scene.getClass().getMethod("getWorld").invoke(scene);
            int matches = 0, links = 0, boards = 0;
            for (var pos : net.minecraft.core.BlockPos.betweenClosed(0, 1, 0, 10, 11, 10)) {
                var block = world.getBlockState(pos).getBlock();
                var id = BuiltInRegistries.BLOCK.getKey(block);
                if (id.equals(item)) matches++;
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
            var exists = Class.forName("net.createmod.ponder.api.registration.SceneRegistryAccess")
                    .getMethod("doScenesExistForId", ResourceLocation.class);
            for (var id : BuiltInRegistries.ITEM.keySet()) {
                if (!id.getNamespace().startsWith("machinometry")) continue;
                boolean ae = id.getNamespace().equals("machinometry_ae2");
                boolean create = id.getNamespace().equals("machinometry_create");
                boolean scene = (boolean) exists.invoke(access, id);
                var anchor = workshop.getIndex(ItemIndex.class).get(id);
                var article = aeGuide.getIndex(ItemIndex.class).get(id);
                if (scene == ae || (anchor != null) != (!ae && !create) || (article != null) != ae)
                    throw new AssertionError("Unexpected guide registration for " + id);
                if (anchor != null && workshop.getPage(anchor.pageId()) == null)
                    throw new AssertionError("Missing guide page for " + id);
                if (scene) scenes.add(id);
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
        System.out.println("RIG guide routes " + checked);
    }
}
