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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

/** Optional two-process fixture. Marker files acknowledge observations, never carry game data. */
final class SyncTest {
    private static final String LOOPBACK = "127.0.0.1";
    private static final int PORT = 26553;
    private static final Path MARKERS = Path.of("../build/network-check");
    private static final int[] EXPECTED = {-16, 1, 508, 0, 32000, 1};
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
        if (!(mc.level.getBlockEntity(pos) instanceof ProbeBlockEntity meter)) return;
        var reading = meter.reading();
        boolean powered = mc.level.getBlockState(pos).getValue(ProbeBlock.POWERED);
        // The receiver may sample one interval later. Require both client
        // block entities to converge before acknowledging each transition.
        var remote = pos.above(2);
        if (!(mc.level.getBlockEntity(remote) instanceof ProbeBlockEntity panel)
                || !reading.equals(panel.reading())
                || powered != mc.level.getBlockState(remote).getValue(ProbeBlock.POWERED)) return;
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
            mc.stop();
        } else return;
        phase++;
    }

    void host(Minecraft mc, Rig rig, int tick) {
        if (tick > 6500) throw new AssertionError("Host timeout");
        if (saw("replacement")) { mc.stop(); return; }
        if (tick < 220 || tick % 10 != 0) return;
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            if (tick == 220) {
                var level = server.overworld();
                var source = rig.center.offset(2, 0, 1);
                var remote = source.above(2);
                level.setBlockAndUpdate(remote, level.getBlockState(source));
                var receiver = (ProbeBlockEntity) level.getBlockEntity(remote);
                if (!receiver.mirrorFrom((ProbeBlockEntity) level.getBlockEntity(source)))
                    throw new AssertionError("Failed to bind remote panel");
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
            } else return;
            phase++;
        });
    }
}
