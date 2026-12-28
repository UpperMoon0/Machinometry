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
        if (tick >= 130 && tick < 670) {
            int frame = tick - 130;
            var item = ResourceLocation.parse(TARGETS[frame / 180]);
            if (frame % 180 == 0) {
                try {
                    var open = Class.forName("net.createmod.ponder.foundation.ui.PonderUI")
                            .getMethod("of", ResourceLocation.class);
                    mc.setScreen((Screen) open.invoke(null, item));
                } catch (ReflectiveOperationException ex) {
                    throw new AssertionError(ex);
                }
            }
            if (frame % 180 == 132) capture(mc, "ponder-" + item.getPath());
        }
        if (tick == 675) mc.stop();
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
                checked++;
            }
        } catch (ReflectiveOperationException ex) {
            throw new AssertionError(ex);
        }
        if (checked != 121) throw new AssertionError("Unexpected instrument count " + checked);
        System.out.println("RIG guide routes " + checked);
    }
}
