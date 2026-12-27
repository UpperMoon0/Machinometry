package rig;

import appeng.api.config.Actionable;
import appeng.api.networking.GridHelper;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEItems;
import com.nstut.machinometry.api.ProbeBlock;
import com.nstut.machinometry.api.ProbeBlockEntity;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public final class Benchmark {
    private static final AtomicLong packets = new AtomicLong(), bytes = new AtomicLong(), frames = new AtomicLong();
    private static final int[] COUNTS = {10, 100, 1000};
    private final long[] samples = new long[100];
    private final Rig rig;
    private long started, frameBase, byteBase, packetBase, startTick, heap;
    private int stage, time;
    private boolean measuringTick;
    volatile boolean running, done, captureWall;

    Benchmark(Rig rig) { this.rig = rig; }

    public static void sent(int size) {
        packets.incrementAndGet();
        bytes.addAndGet(size);
    }

    void frame(RenderFrameEvent.Post event) { frames.incrementAndGet(); }

    void pre(ServerTickEvent.Pre event) {
        measuringTick = running;
        if (!measuringTick) return;
        var world = event.getServer().overworld();
        int count = COUNTS[stage / 2];
        boolean instrumented = stage % 2 == 1;
        if (time == 0) {
            if (stage == 0) {
                event.getServer().getPlayerList().getPlayers().getFirst()
                        .teleportTo(world, 0, 126.9, 21, 180f, 0f);
                for (int i = 0; i < rig.probes.length; i++) {
                    world.removeBlock(rig.center.offset(i-2, 0, 1), false);
                    world.removeBlock(rig.center.offset(i-2, 0, 0), false);
                }
            }
            for (int i = 0; i < count; i++) {
                var p = position(i);
                int kind = kind(i);
                if (instrumented) {
                    var probe = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(rig.probes[kind]));
                    world.setBlockAndUpdate(p.south(), probe.defaultBlockState().setValue(ProbeBlock.FACING, Direction.SOUTH));
                } else if (stage == 0 || i >= COUNTS[stage/2 - 1]) {
                    var target = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(rig.targets[kind]));
                    world.setBlockAndUpdate(p, target.defaultBlockState());
                    if (kind == 2) {
                        var drive = (DriveBlockEntity) world.getBlockEntity(p);
                        drive.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_1K.stack());
                    }
                }
            }
        }
        if (count == 1000 && instrumented && time == 44) captureWall = true;
        if (time == 65) {
            System.gc();
            heap = Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory();
        }
        if (time == 80) {
            started = System.nanoTime();
            frameBase = frames.get();
            byteBase = bytes.get();
            packetBase = packets.get();
        }
        startTick = System.nanoTime();
        if (time >= 50 && time % 10 == 0) {
            for (int i = 0; i < count; i++) {
                if (kind(i) != 2) continue;
                var node = GridHelper.getExposedNode(world, position(i), Direction.SOUTH);
                if (node != null) node.getGrid().getStorageService().getInventory().insert(
                        AEItemKey.of(Items.IRON_INGOT), 8, Actionable.MODULATE, IActionSource.empty());
            }
        }
    }

    void post(ServerTickEvent.Post event) {
        // The client can request startup between Pre and Post. Always run setup first.
        if (!measuringTick) return;
        measuringTick = false;
        if (time >= 80) samples[time - 80] = System.nanoTime() - startTick;
        if (++time < 180) return;
        var world = event.getServer().overworld();
        int count = COUNTS[stage / 2];
        boolean instrumented = stage % 2 == 1;
        double seconds = (System.nanoTime() - started) / 1e9;
        long sent = packets.get() - packetBase, payload = bytes.get() - byteBase, drawn = frames.get() - frameBase;
        int active = 0;
        if (instrumented) {
            for (int i = 0; i < count; i++) {
                if (world.getBlockEntity(position(i).south()) instanceof ProbeBlockEntity p && p.reading().available()) active++;
            }
        }
        Arrays.sort(samples);
        System.out.printf(Locale.ROOT,
                "BENCH machines=%d probes=%d available=%d meanMs=%.3f p95Ms=%.3f fps=%.2f heapMiB=%.1f packets=%d payload=%d duration=%.3f%n",
                count, instrumented ? count : 0, active, Arrays.stream(samples).average().orElseThrow()/1e6,
                samples[94]/1e6, drawn/seconds, heap/1048576d, sent, payload, seconds);
        if (instrumented) for (int i = 0; i < count; i++) world.removeBlock(position(i).south(), false);
        time = 0;
        if (++stage == 2 * COUNTS.length) {
            running = false;
            done = true;
        }
    }

    // Alternate each row to keep ME networks and storage controllers independent.
    private static int kind(int i) {
        return (row(i) % 2 == 0 ? EVEN : ODD)[i % 5];
    }

    private static final int[] EVEN = {1, 2, 4, 0, 5}, ODD = {0, 5, 1, 2, 4};

    private static int row(int i) {
        int row = i / 40;
        return row % 2 == 0 ? row / 2 : -(row + 1) / 2;
    }

    private static BlockPos position(int i) {
        int group = (i % 40) / 5;
        int start = group % 2 == 0 ? -5 * (group / 2 + 1) : 5 * (group / 2);
        return new BlockPos(start + i % 5, 128 + row(i), 0);
    }
}
