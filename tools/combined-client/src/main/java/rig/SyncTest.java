package rig;

import com.nstut.machinometry.api.ProbeBlock;
import com.nstut.machinometry.api.ProbeBlockEntity;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.common.registries.MekanismChemicals;
import mekanism.common.tile.TileEntityChemicalTank;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

/** Optional two-process fixture. Marker files acknowledge observations, never carry game data. */
final class SyncTest {
    private static final String LOOPBACK = "127.0.0.1";
    private static final int PORT = 26553;
    private static final Path MARKERS = Path.of("../build/network-check");
    private static final int[] EXPECTED = {-16, 1, 508, 0, 32000, 1};
    private net.minecraft.nbt.CompoundTag saved;
    private net.minecraft.world.level.block.state.BlockState state;
    private boolean connected;
    private int phase;
    private int ticks;

    private static boolean saw(String event) { return Files.exists(MARKERS.resolve(event)); }
    private static void mark(String event) {
        try {
            Files.createFile(MARKERS.resolve(event));
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
        System.out.println("SYNC " + event);
    }

    private static void expectSlot(ChestMenu menu, int slot, String expected) {
        var label = menu.getSlot(slot).getItem().getHoverName();
        if (!(label.getContents() instanceof TranslatableContents text)
                || text.getArgs().length != 1 || !expected.equals(text.getArgs()[0].toString()))
            throw new AssertionError("Wrong setting in remote slot " + slot + ": " + label);
    }

    void guest(Minecraft mc, BlockPos center) {
        if (!connected && mc.screen instanceof TitleScreen && mc.getOverlay() == null && saw("listening")) {
            connected = true;
            String address = LOOPBACK + ":" + PORT;
            var data = new ServerData("Inspection", address, ServerData.Type.LAN);
            ConnectScreen.startConnecting(mc.screen, mc, ServerAddress.parseString(address), data, false, null);
        }
        if (mc.level == null || mc.player == null) return;
        if (mc.getSingleplayerServer() != null) throw new AssertionError("Expected remote client");
        if (++ticks > 1800) throw new AssertionError("Remote timeout at phase " + phase);
        if (ticks % 5 != 0) return;
        var pos = center.offset(2, 0, 1);
        if (phase == 5 && mc.level.getBlockState(pos).isAir()) {
            mark("cleared");
            phase++;
            return;
        }
        if (!(mc.level.getBlockEntity(pos) instanceof ProbeBlockEntity meter)) return;
        var reading = meter.reading();
        boolean powered = mc.level.getBlockState(pos).getValue(ProbeBlock.POWERED);
        if (phase == 0) {
            for (int i = 0; i < EXPECTED.length; i++) {
                var be = mc.level.getBlockEntity(center.offset(i - 2, 0, 1));
                if (!(be instanceof ProbeBlockEntity probe) || !probe.reading().available()
                        || probe.reading().value().intValueExact() != EXPECTED[i]) return;
            }
            if (powered) throw new AssertionError("Unexpected initial alarm");
            mark("initial");
        } else if (phase == 1 && reading.available() && reading.value().intValueExact() == 33000 && !powered) {
            mark("delta");
        } else if (phase == 2 && reading.available() && reading.value().intValueExact() == 64000 && powered) {
            mark("alarm");
        } else if (phase == 3 && !reading.available() && !powered) {
            mark("removed");
        } else if (phase == 4 && reading.available() && reading.value().signum() == 0 && !powered) {
            mark("replacement");
        } else if (phase == 6 && saw("reloaded") && reading.available()
                && mc.player.isCreative() && mc.player.distanceToSqr(pos.getCenter()) < 16) {
            // Send an actual use packet after the guest has the restored block and is in reach.
            mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(pos.getCenter(), Direction.SOUTH, pos, false));
        } else if (phase == 7 && mc.player.containerMenu instanceof ChestMenu menu
                && !menu.getSlot(10).getItem().isEmpty()) {
            // The optional OpenUI client and the vanilla fallback share the same server menu.
            expectSlot(menu, 3, "north,up");
            expectSlot(menu, 4, "pulse");
            expectSlot(menu, 5, "hold");
            expectSlot(menu, 10, "73%");
            expectSlot(menu, 19, "4%");
            expectSlot(menu, 25, "9 t");
            mark("settings");
            mc.stop();
        } else return;
        phase++;
    }

    void host(Minecraft mc, Rig rig, int tick) {
        if (tick > 13000) throw new AssertionError("Host timeout");
        if (saw("settings")) { mc.stop(); return; }
        if (tick < 220 || tick % 10 != 0) return;
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            if (tick == 220) {
                try {
                    // Test identities are local to this disposable world. Never bind a public interface.
                    server.setUsesAuthentication(false);
                    server.getConnection().startTcpServerListener(InetAddress.getByName(LOOPBACK), PORT);
                    mark("listening");
                } catch (IOException failure) {
                    throw new UncheckedIOException(failure);
                }
            }
            var players = server.getPlayerList().getPlayers();
            if (!connected && players.size() == 2) {
                players.get(1).teleportTo(server.overworld(), 1.0, 62.92, 7.4, 180f, 1f);
                connected = true;
                mark("joined");
            }
            if (!connected) return;
            var level = server.overworld();
            var tank = rig.center.offset(2, 0, 0);
            if ((phase == 0 && saw("initial")) || (phase == 1 && saw("delta"))) {
                ((TileEntityChemicalTank) level.getBlockEntity(tank)).getChemicalTank().insert(
                        MekanismChemicals.HYDROGEN.asStack(phase == 0 ? 1000 : 31000),
                        Action.EXECUTE, AutomationType.EXTERNAL);
            } else if (phase == 2 && saw("alarm")) {
                level.removeBlock(tank, false);
            } else if (phase == 3 && saw("removed")) {
                level.setBlockAndUpdate(tank, BuiltInRegistries.BLOCK.get(ResourceLocation.parse(rig.targets[4])).defaultBlockState());
            } else if (phase == 4 && saw("replacement")) {
                var pos = tank.south();
                var original = (ProbeBlockEntity) level.getBlockEntity(pos);
                original.control().configure(">=73% h=4 north,up pulse=9 missing=hold");
                saved = original.saveWithoutMetadata(level.registryAccess());
                state = level.getBlockState(pos);
                level.removeBlock(pos, false);
            } else if (phase == 5 && saw("cleared")) {
                var pos = tank.south();
                level.setBlockAndUpdate(pos, state);
                level.getBlockEntity(pos).loadWithComponents(saved, level.registryAccess());
                var guest = players.get(1);
                guest.setGameMode(GameType.CREATIVE);
                guest.teleportTo(level, 2.5, 63, 4.5, 180f, 0f);
                mark("reloaded");
            } else return;
            phase++;
        });
    }
}
