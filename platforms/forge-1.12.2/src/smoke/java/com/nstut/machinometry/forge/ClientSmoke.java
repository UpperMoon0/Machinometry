package com.nstut.machinometry.forge;

import com.nstut.machinometry.api.VisualSmoke;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.world.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;

@Mod.EventBusSubscriber(modid = "machinometry", value = Side.CLIENT)
public final class ClientSmoke {
    private static boolean started;
    private static final VisualSmoke inspection = new VisualSmoke();

    private static void capture(Minecraft client, String name) throws java.io.IOException {
        java.io.File file = new java.io.File(name + ".png");
        javax.imageio.ImageIO.write(net.minecraft.util.ScreenShotHelper.createScreenshot(
                    client.displayWidth, client.displayHeight, client.getFramebuffer()), "png", file);
    }

    private static boolean inspect(Minecraft client) {
        Object dial = VisualSmoke.display == null || client.world == null ? null
                : client.world.getTileEntity(VisualSmoke.display);
        return inspection.inspect(dial, client.currentScreen, "GuiChest", name -> capture(client, name), () -> {
            if (client.objectMouseOver == null || !VisualSmoke.display.equals(client.objectMouseOver.getBlockPos()))
                throw new AssertionError("Gauge outside crosshair");
            client.player.inventory.currentItem = 8;
            if (client.player.getHeldItemMainhand().isEmpty())
                throw new AssertionError("Expected a held block when opening the gauge");
            client.playerController.processRightClickBlock(client.player, client.world, VisualSmoke.display,
                    net.minecraft.util.EnumFacing.NORTH, client.objectMouseOver.hitVec, net.minecraft.util.EnumHand.MAIN_HAND);
        });
    }

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        if (!Boolean.getBoolean("machinometry.smoke") || event.phase != TickEvent.Phase.END) return;
        Minecraft client = Minecraft.getMinecraft();
        if (MeterSmoke.passed) {
            if (VisualSmoke.ENABLED && !inspect(client)) return;
            if ("openui".equals(System.getenv("MACHINOMETRY_VISUAL"))) {
                com.nstut.machinometry.core.InventoryKeySmoke.close(client);
                System.out.println("MACHINOMETRY_INVENTORY_KEY_PASS");
            }
            client.shutdown();
        } else if (!started && client.currentScreen instanceof GuiMainMenu) {
            started = true;
            String name = "Machinometry-" + System.currentTimeMillis();
            client.launchIntegratedServer(name, name, new WorldSettings(101L, GameType.CREATIVE, false, false, WorldType.FLAT));
        }
    }
}
