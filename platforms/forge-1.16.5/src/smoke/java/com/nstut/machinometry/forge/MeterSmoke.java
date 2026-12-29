package com.nstut.machinometry.forge;

import com.nstut.machinometry.api.VisualSmoke;
import com.nstut.machinometry.api.ProbeBlockEntity;
import net.minecraft.block.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.Direction;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.server.ServerLifecycleHooks;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.registries.ForgeRegistries;

@Mod.EventBusSubscriber(modid = "machinometry")
public final class MeterSmoke {
    private static int age;
    private static BlockPos chest;
    static volatile boolean passed;

    // Wait for the client to see an empty chest before changing the server inventory.
    private static void prepareDisplay(ServerWorld level) {
        BlockPos dial = chest.offset(7, 2, 0);
        if (VisualSmoke.stage == VisualSmoke.Stage.PLACE) {
            for (int x = -2; x <= 2; x++) for (int z = -4; z <= 1; z++)
                level.setBlockAndUpdate(dial.offset(x, -2, z), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(dial.south(), Blocks.CHEST.defaultBlockState());
            level.setBlockAndUpdate(dial, ForgeRegistries.BLOCKS.getValue(
                    new ResourceLocation("machinometry:inventory_gauge")).defaultBlockState());
            level.players().get(0).inventory.setItem(8, new ItemStack(Blocks.STONE));
            level.players().get(0).connection.teleport(
                    dial.getX() + 0.5, dial.getY() - 1, dial.getZ() - 2.5, 0, 2);
            VisualSmoke.display = dial;
            VisualSmoke.stage = VisualSmoke.Stage.EMPTY;
        } else if (VisualSmoke.stage == VisualSmoke.Stage.FILL) {
            net.minecraft.tileentity.ChestTileEntity inventory =
                    (net.minecraft.tileentity.ChestTileEntity) level.getBlockEntity(dial.south());
            for (int slot = 0; slot < 18; slot++)
                inventory.setItem(slot, new ItemStack(Blocks.STONE, 64));
            VisualSmoke.stage = VisualSmoke.Stage.FILLED;
        }
    }

    private static void check(boolean valid, String message) {
        if (!valid) throw new AssertionError(message);
    }

    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !Boolean.getBoolean("machinometry.smoke")) return;
        ServerWorld level = ServerLifecycleHooks.getCurrentServer().overworld();
        if (level == null || (!level.getServer().isDedicatedServer() && level.players().isEmpty())) return;
        if (passed) {
            if (VisualSmoke.ENABLED && !level.getServer().isDedicatedServer())
                prepareDisplay(level);
            return;
        }
        if (chest == null) chest = level.getSharedSpawnPos().offset(3, 4, 0);
        BlockPos gauge = chest.north();
        BlockPos flow = chest.south();
        if (++age == 1) {
            level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
            level.setBlockAndUpdate(flow, ForgeRegistries.BLOCKS.getValue(
                    new ResourceLocation("machinometry:item_flow_meter")).defaultBlockState());
            level.setBlockAndUpdate(gauge, ForgeRegistries.BLOCKS.getValue(
                    new ResourceLocation("machinometry:inventory_gauge")).defaultBlockState());
            level.setBlockAndUpdate(flow.south(), Blocks.CHEST.defaultBlockState());
            ((net.minecraft.tileentity.ChestTileEntity) level.getBlockEntity(flow.south())).setItem(0, new ItemStack(Items.STONE, 13));
        } else if (age == 5) {
            // Emulate a saved receiver with a stale destination. The next sample must use the chest.
            ProbeBlockEntity dial = (ProbeBlockEntity) level.getBlockEntity(gauge);
            CompoundNBT previous = dial.save(new CompoundNBT());
            previous.putString("SourceId", "retired");
            previous.putInt("SourceX", Integer.MAX_VALUE);
            previous.remove("RedstoneControl");
            previous.putInt("Threshold", 90);
            dial.load(level.getBlockState(gauge), previous);
            CompoundNBT saved = dial.save(new CompoundNBT());
            check(saved.getInt("Threshold") == 90 && !saved.contains("SourceId") && !saved.contains("SourceX"),
                    "Old receiver data survived or the local threshold was lost");
            MachinometryForge.FlowMeterBlockEntity meter = (MachinometryForge.FlowMeterBlockEntity) level.getBlockEntity(flow);
            IItemHandler port = meter.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, Direction.SOUTH)
                    .orElseThrow(IllegalStateException::new);
            check(port.insertItem(0, new ItemStack(Items.STONE, 60), true).isEmpty(), "Simulation refused");
            check(meter.save(new CompoundNBT()).getLong("TotalTransferred") == 0, "Counted simulation");
            check(port.insertItem(0, new ItemStack(Items.STONE, 60), false).isEmpty(), "Insertion failed");
            check(port.insertItem(0, new ItemStack(Items.STONE, 10), false).getCount() == 6, "Wrong remainder");
            check(port.insertItem(0, new ItemStack(Items.STONE, 2), false).getCount() == 2, "Full slot accepted items");
            check(meter.save(new CompoundNBT()).getLong("TotalTransferred") == 64, "Wrong cumulative count");
        } else if (age == 35) {
            // A populated rear chest and a receiver with empty slots must stay idle.
            check(((net.minecraft.tileentity.ChestTileEntity) level.getBlockEntity(flow.south())).getItem(0).getCount() == 13,
                    "Idle meter pulled items from the source");
            check(((MachinometryForge.FlowMeterBlockEntity) level.getBlockEntity(flow))
                    .save(new CompoundNBT()).getLong("TotalTransferred") == 64, "Idle meter counted a transfer");
            ProbeBlockEntity dial = (ProbeBlockEntity) level.getBlockEntity(gauge);
            check(dial.reading().available() && dial.reading().value().intValueExact() == 64, "Bad inventory reading");
            if (net.minecraftforge.fml.ModList.get().isLoaded("computercraft")) ComputerSmoke.check(level, flow, gauge, true);
            level.setBlockAndUpdate(chest, Blocks.AIR.defaultBlockState());
        } else if (age == 55) {
            check(!((ProbeBlockEntity) level.getBlockEntity(gauge)).reading().available(), "Stale reading");
            if (net.minecraftforge.fml.ModList.get().isLoaded("computercraft")) ComputerSmoke.check(level, flow, gauge, false);
            System.out.println("MACHINOMETRY_FORGE_1165_TRANSFER_PASS");
            passed = true;
            if (level.getServer().isDedicatedServer()) level.getServer().halt(false);
        }
    }
}
