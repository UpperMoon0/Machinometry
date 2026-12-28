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
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public final class Benchmark {
    public static volatile boolean hidePointers;
    private static long packets, bytes;
    private static final boolean SHARED = "1".equals(System.getenv("RIG_SHARED_GRIDS"));
    private static final int[] COUNTS = {10, 100, 1000};
    private final long[] samples = new long[100];
    private final Rig rig;
    private long started, byteBase, packetBase, startTick, heap;
    private int stage, time;
    private boolean measuringTick;
    volatile boolean running, done, captureWall;

    Benchmark(Rig rig) { this.rig = rig; }

    public static synchronized void sent(int size) {
        packets++;
        bytes += size;
    }

    // Render and server events arrive on different threads. Keep only whole
    // frame intervals between the two sampling boundaries, excluding warm-up.
    private final long[] intervals = new long[16384];
    private long lastFrame;
    private int frames;
    private boolean sampling;

    synchronized void frame(RenderFrameEvent.Post event) {
        if (!sampling) return;
        long now = System.nanoTime();
        if (frames > intervals.length) throw new IllegalStateException("Frame sample overflow");
        if (frames > 0) intervals[frames - 1] = now - lastFrame;
        lastFrame = now;
        frames++;
    }

    void pre(ServerTickEvent.Pre event) {
        measuringTick = running;
        if (!measuringTick) return;
        var world = event.getServer().overworld();
        int count = COUNTS[stage / 2];
        boolean instrumented = stage % 2 == 1;
        if (time == 0) {
            if (stage == 0) {
                hidePointers = "1".equals(System.getenv("RIG_HIDE_POINTERS"));
                System.out.println("RIG hidePointers " + hidePointers);
                System.out.println("RIG sharedGrids " + SHARED);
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
            var grids = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
            for (int i = 0; i < count; i++) {
                if (kind(i) != 2) continue;
                var node = GridHelper.getExposedNode(world, position(i), Direction.SOUTH);
                if (node == null || !node.isActive()) throw new AssertionError("Inactive drive " + i);
                grids.add(node.getGrid());
            }
            // The wall grows outward from row 0. Split every five rows
            // to stay within the eight-channel limit of an ad hoc grid.
            int expected = SHARED && count == 1000 ? 40 : SHARED ? Math.min(count / 5, 8) : count / 5;
            if (grids.size() != expected) throw new AssertionError("Expected " + expected + " ME grids, saw " + grids.size());
            System.out.println("RIG grid count " + grids.size());
            System.gc();
            heap = Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory();
        }
        if (time == 80) {
            synchronized (this) {
                frames = 0;
                sampling = true;
                started = System.nanoTime();
            }
            synchronized (Benchmark.class) {
                byteBase = bytes;
                packetBase = packets;
            }
        }
        startTick = System.nanoTime();
        if (time >= 50 && time % 10 == 0) {
            for (int i = 0; i < count; i++) {
                if (kind(i) != 2) continue;
                var node = GridHelper.getExposedNode(world, position(i), Direction.SOUTH);
                long accepted = node == null ? 0 : node.getGrid().getStorageService().getInventory().insert(
                        AEItemKey.of(Items.IRON_INGOT), 8, Actionable.MODULATE, IActionSource.empty());
                if (time >= 80 && accepted != 8)
                    throw new AssertionError("Drive " + i + " accepted " + accepted + " at stage " + stage + " tick " + time);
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
        double seconds;
        synchronized (this) {
            sampling = false;
            seconds = (System.nanoTime() - started) / 1e9;
        }
        int n = frames - 1;
        if (n < 1) throw new IllegalStateException("Insufficient rendered frames");
        Arrays.sort(intervals, 0, n);
        long sent, payload;
        synchronized (Benchmark.class) {
            sent = packets - packetBase;
            payload = bytes - byteBase;
        }
        int active = 0;
        if (instrumented) {
            for (int i = 0; i < count; i++) {
                if (world.getBlockEntity(position(i).south()) instanceof ProbeBlockEntity p && p.reading().available()) active++;
            }
        }
        Arrays.sort(samples);
        System.out.printf(Locale.ROOT,
                "BENCH machines=%d probes=%d available=%d meanMs=%.3f p95Ms=%.3f fps=%.2f heapMiB=%.1f packets=%d payload=%d duration=%.3f frameIntervals=%d frameP95Ms=%.3f frameMaxMs=%.3f tickMaxMs=%.3f%n",
                count, instrumented ? count : 0, active, Arrays.stream(samples).average().orElseThrow()/1e6,
                samples[94]/1e6, frames/seconds, heap/1048576d, sent, payload, seconds,
                n, intervals[(int) Math.ceil(.95 * n) - 1]/1e6, intervals[n - 1]/1e6, samples[99]/1e6);
        if (instrumented) for (int i = 0; i < count; i++) world.removeBlock(position(i).south(), false);
        time = 0;
        if (++stage == 2 * COUNTS.length) {
            running = false;
            done = true;
        }
    }

    // Shared rows align vertical columns of ME drives and energy cells. Keep
    // RS controllers apart in either layout.
    private static int kind(int i) {
        int y = row(i);
        if (SHARED && Math.floorMod(y + 2, 10) >= 5)
            return (y % 2 == 0 ? SHIFT_EVEN : SHIFT_ODD)[i % 5];
        return (y % 2 == 0 ? EVEN : SHARED ? CONNECTED : ODD)[i % 5];
    }

    private static final int[] SHIFT_EVEN = {4, 5, 0, 1, 2}, SHIFT_ODD = {5, 0, 4, 1, 2};
    private static final int[] CONNECTED = {1, 2, 5, 4, 0};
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
