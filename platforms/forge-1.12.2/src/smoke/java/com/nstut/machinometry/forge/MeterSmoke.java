package com.nstut.machinometry.forge;

import com.nstut.machinometry.api.VisualSmoke;
import com.nstut.machinometry.api.ProbeBlockEntity;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

@Mod.EventBusSubscriber(modid = "machinometry")
public final class MeterSmoke {
    private static int age;
    private static BlockPos chest;
    static volatile boolean passed;

    // Wait for the client to see an empty chest before changing the server inventory.
    private static void prepareDisplay(WorldServer level) {
        BlockPos dial = chest.add(7, 2, 0);
        if (VisualSmoke.stage == VisualSmoke.Stage.PLACE) {
            for (int x = -2; x <= 2; x++) for (int z = -4; z <= 1; z++)
                level.setBlockState(dial.add(x, -2, z), Blocks.STONE.getDefaultState());
            level.setBlockState(dial.south(), Blocks.CHEST.getDefaultState());
            level.setBlockState(dial, ForgeRegistries.BLOCKS.getValue(
                    new ResourceLocation("machinometry:inventory_gauge")).getDefaultState());
            level.getMinecraftServer().getPlayerList().getPlayers().get(0).inventory.setInventorySlotContents(8, new ItemStack(Blocks.STONE));
            level.getMinecraftServer().getPlayerList().getPlayers().get(0).connection.setPlayerLocation(
                    dial.getX() + 0.5, dial.getY() - 1, dial.getZ() - 2.5, 0, 2);
            VisualSmoke.display = dial;
            VisualSmoke.stage = VisualSmoke.Stage.EMPTY;
        } else if (VisualSmoke.stage == VisualSmoke.Stage.FILL) {
            net.minecraft.tileentity.TileEntityChest inventory =
                    (net.minecraft.tileentity.TileEntityChest) level.getTileEntity(dial.south());
            for (int slot = 0; slot < 18; slot++)
                inventory.setInventorySlotContents(slot, new ItemStack(Blocks.STONE, 64));
            VisualSmoke.stage = VisualSmoke.Stage.FILLED;
        }
    }

    private static void check(boolean valid, String message) {
        if (!valid) throw new AssertionError(message);
    }

    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !Boolean.getBoolean("machinometry.smoke")) return;
        WorldServer level = FMLCommonHandler.instance().getMinecraftServerInstance().getWorld(0);
        if (level == null || (!level.getMinecraftServer().isDedicatedServer() && level.playerEntities.isEmpty())) return;
        if (passed) {
            if (VisualSmoke.ENABLED && !level.getMinecraftServer().isDedicatedServer())
                prepareDisplay(level);
            return;
        }
        if (chest == null) chest = level.getSpawnPoint().add(3, 4, 0);
        BlockPos gauge = chest.north();
        BlockPos flow = chest.south();
        if (++age == 1) {
            level.setBlockState(chest, Blocks.CHEST.getDefaultState());
            level.setBlockState(flow, ForgeRegistries.BLOCKS.getValue(
                    new ResourceLocation("machinometry:item_flow_meter")).getDefaultState());
            level.setBlockState(gauge, ForgeRegistries.BLOCKS.getValue(
                    new ResourceLocation("machinometry:inventory_gauge")).getDefaultState());
            level.setBlockState(flow.south(), Blocks.CHEST.getDefaultState());
            ((net.minecraft.tileentity.TileEntityChest) level.getTileEntity(flow.south())).setInventorySlotContents(0, new ItemStack(Blocks.STONE, 13));
        } else if (age == 5) {
            // Emulate a saved receiver with a stale destination. The next sample must use the chest.
            ProbeBlockEntity dial = (ProbeBlockEntity) level.getTileEntity(gauge);
            NBTTagCompound previous = dial.writeToNBT(new NBTTagCompound());
            previous.setString("SourceId", "retired");
            previous.setInteger("SourceX", Integer.MAX_VALUE);
            previous.removeTag("RedstoneControl");
            previous.setInteger("Threshold", 90);
            dial.readFromNBT(previous);
            NBTTagCompound saved = dial.writeToNBT(new NBTTagCompound());
            check(saved.getInteger("Threshold") == 90 && !saved.hasKey("SourceId") && !saved.hasKey("SourceX"),
                    "Old receiver data survived or the local threshold was lost");
            MachinometryForge.FlowMeterBlockEntity meter = (MachinometryForge.FlowMeterBlockEntity) level.getTileEntity(flow);
            // Stretch the single completed transfer tick across the later sync check.
            NBTTagCompound pulse = meter.writeToNBT(new NBTTagCompound());
            pulse.setString("RedstoneControl", ">=100% pulse=12 east|00");
            meter.readFromNBT(pulse);
            IItemHandler port = meter.getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, EnumFacing.SOUTH);
            check(port.insertItem(0, new ItemStack(Blocks.STONE, 60), true).isEmpty(), "Simulation refused");
            check(meter.writeToNBT(new NBTTagCompound()).getLong("TotalTransferred") == 0, "Counted simulation");
            check(port.insertItem(0, new ItemStack(Blocks.STONE, 60), false).isEmpty(), "Insertion failed");
            check(port.insertItem(0, new ItemStack(Blocks.STONE, 10), false).getCount() == 6, "Wrong remainder");
            check(port.insertItem(0, new ItemStack(Blocks.STONE, 2), false).getCount() == 2, "Full slot accepted items");
            check(meter.writeToNBT(new NBTTagCompound()).getLong("TotalTransferred") == 64, "Wrong cumulative count");
        } else if (age == 6) {
            ProbeBlockEntity meter = (ProbeBlockEntity) level.getTileEntity(flow);
            check(meter.getUpdateTag().getInteger("Signal") == 15, "Missing committed tick on comparator");
        } else if (age == 15) {
            ProbeBlockEntity meter = (ProbeBlockEntity) level.getTileEntity(flow);
            check(meter.getUpdateTag().getBoolean("Powered"), "Missing full-scale lamp on initial sync");
            check(meter.getUpdatePacket().getNbtCompound().getBoolean("Powered"), "Missing full-scale lamp on update");
        } else if (age == 35) {
            ProbeBlockEntity expired = (ProbeBlockEntity) level.getTileEntity(flow);
            check(!expired.getUpdateTag().getBoolean("Powered") && expired.getUpdateTag().getInteger("Signal") == 0,
                    "Pulse or comparator stuck high after flow stopped");
            // A populated rear chest and a receiver with empty slots must stay idle.
            check(((net.minecraft.tileentity.TileEntityChest) level.getTileEntity(flow.south())).getStackInSlot(0).getCount() == 13,
                    "Idle meter pulled items from the source");
            check(((MachinometryForge.FlowMeterBlockEntity) level.getTileEntity(flow))
                    .writeToNBT(new NBTTagCompound()).getLong("TotalTransferred") == 64, "Idle meter counted a transfer");
            ProbeBlockEntity dial = (ProbeBlockEntity) level.getTileEntity(gauge);
            check(dial.reading().available() && dial.reading().value().intValueExact() == 64, "Bad inventory reading");
            if (net.minecraftforge.fml.common.Loader.isModLoaded("computercraft")) ComputerSmoke.check(level, flow, gauge, true);
            if (net.minecraftforge.fml.common.Loader.isModLoaded("opencomputers")) AdapterSmoke.check(level, flow, gauge, true);
            check(!dial.getUpdateTag().getBoolean("Powered"), "Unexpected low-stock lamp");
            IItemHandler slots = level.getTileEntity(chest).getCapability(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY, EnumFacing.NORTH);
            for (int slot = 1; slot < slots.getSlots(); slot++)
                check(slots.insertItem(slot, new ItemStack(Blocks.STONE, 64), false).isEmpty(), "Could not fill test chest");
        } else if (age == 45) {
            ProbeBlockEntity dial = (ProbeBlockEntity) level.getTileEntity(gauge);
            check(dial.getUpdatePacket().getNbtCompound().getBoolean("Powered"), "Full inventory lamp stayed off");
            NBTTagCompound config = dial.writeToNBT(new NBTTagCompound());
            config.removeTag("RedstoneControl");
            config.setInteger("Threshold", 0);
            dial.readFromNBT(config);
        } else if (age == 55) {
            ProbeBlockEntity dial = (ProbeBlockEntity) level.getTileEntity(gauge);
            check(dial.reading().available() && dial.reading().value().compareTo(dial.reading().capacity()) == 0, "Inventory changed");
            check(!dial.getUpdatePacket().getNbtCompound().getBoolean("Powered"), "Disabled threshold retained alarm");
            level.setBlockState(chest, Blocks.AIR.getDefaultState());
        } else if (age == 65) {
            check(!((ProbeBlockEntity) level.getTileEntity(gauge)).reading().available(), "Stale reading");
            if (net.minecraftforge.fml.common.Loader.isModLoaded("computercraft")) ComputerSmoke.check(level, flow, gauge, false);
            if (net.minecraftforge.fml.common.Loader.isModLoaded("opencomputers")) AdapterSmoke.check(level, flow, gauge, false);
            System.out.println("MACHINOMETRY_FORGE_1122_TRANSFER_PASS");
            passed = true;
            if (level.getMinecraftServer().isDedicatedServer()) level.getMinecraftServer().initiateShutdown();
        }
    }
}
