package rig;

import appeng.api.config.Actionable;
import appeng.api.networking.GridHelper;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEItems;
import com.nstut.machinometry.api.ProbeBlock;
import com.nstut.machinometry.api.ProbeBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import java.util.stream.Collectors;
import mekanism.api.AutomationType;
import mekanism.api.Action;
import mekanism.common.registries.MekanismChemicals;
import mekanism.common.tile.TileEntityChemicalTank;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@Mod("inspection_rig")
public final class Rig {
    private final String side = System.getProperty("rig.side", "benchmark");
    private final SyncTest sync = new SyncTest();
    // The recipe fixture installs this callback only when its JEI runtime is available.
    static Runnable inspectRecipes;
    boolean started;
    int ticks;
    final String[] probes = {"machinometry_create:precision_tachometer", "machinometry_ae2:cell_occupancy",
        "machinometry_ae2:storage_bytes", "machinometry_ae2:cpu_usage", "machinometry_mekanism:chemical_tank",
        "machinometry_refined_storage:node_activity"};
    final String[] targets = {"create:creative_motor", "ae2:creative_energy_cell", "ae2:drive", "ae2:1k_crafting_storage",
        "mekanism:basic_chemical_tank", "refinedstorage:creative_controller"};
    final BlockPos center = new BlockPos(0, 64, 0);

    final Benchmark bench = new Benchmark(this);

    public Rig() {
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(bench::frame);
        NeoForge.EVENT_BUS.addListener(bench::pre);
        NeoForge.EVENT_BUS.addListener(bench::post);
        if ("inline".equals(side)) NeoForge.EVENT_BUS.addListener(InlineInspection::drive);
    }

    private void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if ("guest".equals(side)) { sync.guest(mc, center); return; }
        if (!started && mc.screen instanceof TitleScreen && mc.getOverlay() == null) {
            started = true;
            String reload = System.getProperty("rig.reload", "");
            if ("controls".equals(side) && reload.matches("Inspection-[0-9]+")) {
                mc.createWorldOpenFlows().openWorld(reload, mc::stop);
                return;
            }
            var rules = new GameRules();
            var settings = new LevelSettings("Inspection", ("catalogue".equals(side) || "recipes".equals(side) || "controls".equals(side)) ? GameType.CREATIVE : GameType.SPECTATOR, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("Inspection-" + System.currentTimeMillis(), settings,
                new WorldOptions(83, false, false), r -> r.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) return;
        if ("controls".equals(side)) return;
        if ("inline".equals(side)) {
            InlineInspection.tick(mc, ++ticks);
            return;
        }
        if ("guides".equals(side)) {
            GuideInspection.tick(mc, ++ticks);
            return;
        }
        if ("recipes".equals(side)) {
            if (++ticks == 60) {
                if (inspectRecipes == null) throw new AssertionError("JEI runtime unavailable");
                inspectRecipes.run();
            }
            if (ticks == 90) Screenshot.grab(mc.gameDirectory, "recipes.png", mc.getMainRenderTarget(),
                    msg -> System.out.println("RIG " + msg));
            if (ticks == 115) mc.stop();
            return;
        }
        if ("catalogue".equals(side)) {
            inspectTab(mc, ++ticks);
            return;
        }
        mc.options.hideGui = true;
        var server = mc.getSingleplayerServer();
        int t = ++ticks;
        if (t == 5 || t == 70 || t == 180 || t == 240) server.execute(() -> {
            var player = server.getPlayerList().getPlayers().get(0);
            ServerLevel w = server.overworld();
            if (t == 5) {
                player.teleportTo(w, 1.0, 62.92, 7.4, 180f, 1f);
                w.setDayTime(4000);
                for (int x=-7;x<=7;x++) for (int z=-4;z<=7;z++) {
                    w.setBlockAndUpdate(new BlockPos(x,62,z),Blocks.POLISHED_ANDESITE.defaultBlockState());
                    if(z==-1 && x>=-4 && x<=5) for(int y=63;y<=66;y++)
                        w.setBlockAndUpdate(new BlockPos(x,y,z),Blocks.DEEPSLATE_TILES.defaultBlockState());
                }
                for (int i=0;i<probes.length;i++) {
                    BlockPos p = center.offset(i-2,0,0);
                    w.setBlockAndUpdate(p.below(),Blocks.SMOOTH_STONE.defaultBlockState());
                    w.setBlockAndUpdate(p.above(),Blocks.SEA_LANTERN.defaultBlockState());
                    var target = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(targets[i]));
                    var probe = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(probes[i]));
                    System.out.println("RIG install "+target+" "+probe);
                    w.setBlockAndUpdate(p,target.defaultBlockState());
                    w.setBlockAndUpdate(p.south(),probe.defaultBlockState().setValue(ProbeBlock.FACING,Direction.SOUTH));
                }
                var drive = (DriveBlockEntity)w.getBlockEntity(center);
                drive.getInternalInventory().setItemDirect(0,AEItems.ITEM_CELL_1K.stack());
            } else if (t == 70) {
                ((TileEntityChemicalTank) w.getBlockEntity(center.offset(2,0,0))).getChemicalTank()
                        .insert(MekanismChemicals.HYDROGEN.asStack(32000), Action.EXECUTE, AutomationType.EXTERNAL);
                var node = GridHelper.getExposedNode(w,center,Direction.SOUTH);
                if(node != null) System.out.println("RIG inserted "+node.getGrid().getStorageService().getInventory().insert(
                    AEItemKey.of(Items.IRON_INGOT), 4000, Actionable.MODULATE, IActionSource.empty()));
            } else if (t == 180) {
                for (int i=0;i<probes.length;i++) {
                    var be=w.getBlockEntity(center.offset(i-2,0,1));
                    if (be instanceof ProbeBlockEntity probe) System.out.println("RIG "+probes[i]+" "+probe.reading());
                }
            } else player.teleportTo(w,1.0,62.88,5.22,180f,0f);
        });
        if ("host".equals(side)) { sync.host(mc, this, t); return; }
        if (t==200 || t==300) Screenshot.grab(mc.gameDirectory, "panel"+t+".png", mc.getMainRenderTarget(), msg -> System.out.println("RIG "+msg));
        if (t==355) {
            mc.options.fov().set(70);
            bench.running = true;
        }
        if (bench.captureWall) {
            bench.captureWall = false;
            Screenshot.grab(mc.gameDirectory, "wall1000.png", mc.getMainRenderTarget(), msg -> System.out.println("RIG " + msg));
        }
        if (bench.done) mc.stop();
    }

    private static void inspectTab(Minecraft mc, int tick) {
        if (tick == 45) {
            var tab = BuiltInRegistries.CREATIVE_MODE_TAB.get(ResourceLocation.parse("machinometry:instruments"));
            if (tab == null) throw new AssertionError("Missing Machinometry tab");
            // Preselect the tab so NeoForge opens the correct page even with other mods loaded.
            try {
                var selected = CreativeModeInventoryScreen.class.getDeclaredField("selectedTab");
                selected.setAccessible(true);
                selected.set(null, tab);
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
            mc.setScreen(new CreativeModeInventoryScreen(mc.player, mc.level.enabledFeatures(), false));
            var expected = BuiltInRegistries.ITEM.keySet().stream()
                    .filter(key -> key.getNamespace().equals("machinometry") || key.getNamespace().startsWith("machinometry_"))
                    .collect(Collectors.toSet());
            var actual = tab.getDisplayItems().stream().map(stack -> BuiltInRegistries.ITEM.getKey(stack.getItem())).toList();
            if (!tab.getDisplayName().getString().equals("Machinometry") || expected.size() != actual.size()
                    || !actual.containsAll(expected) || actual.size() < 6
                    || !actual.subList(0, 6).stream().allMatch(id -> id.getNamespace().equals("machinometry"))) {
                throw new AssertionError("Catalogue mismatch " + actual + " expected " + expected);
            }
            System.out.println("RIG catalogue " + actual.stream().collect(
                    Collectors.groupingBy(ResourceLocation::getNamespace, Collectors.counting())));
        }
        if (tick == 80) Screenshot.grab(mc.gameDirectory, "catalogue.png", mc.getMainRenderTarget(),
                msg -> System.out.println("RIG " + msg));
        if (tick == 105) mc.stop();
    }
}
