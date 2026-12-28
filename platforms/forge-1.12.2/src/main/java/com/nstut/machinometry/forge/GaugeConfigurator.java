package com.nstut.machinometry.forge;

import com.nstut.machinometry.api.ProbeBlock;
import com.nstut.machinometry.core.RedstoneControl;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;

final class GaugeConfigurator extends Item {
    private static final String KEY = "MachinometryRule";

    GaugeConfigurator() {
        setMaxStackSize(1);
        setRegistryName("machinometry", "gauge_configurator");
        setTranslationKey("machinometry.gauge_configurator");
    }

    private static String read(ItemStack stack) {
        return stack.hasTagCompound() ? stack.getTagCompound().getString(KEY) : "";
    }

    private static void write(ItemStack stack, String data) {
        if (!stack.hasTagCompound()) stack.setTagCompound(new net.minecraft.nbt.NBTTagCompound());
        stack.getTagCompound().setString(KEY, data);
    }

    private static TextComponentTranslation mode(String data) {
        return new TextComponentTranslation(RedstoneControl.relativeMode(data)
                ? "machinometry.configurator.mode.relative" : "machinometry.configurator.mode.absolute");
    }

    @Override public String getItemStackDisplayName(ItemStack stack) {
        String data = read(stack);
        String key = RedstoneControl.copiedType(data);
        String name = key.isEmpty() ? super.getItemStackDisplayName(stack) :
                new TextComponentTranslation("machinometry.configurator.loaded",
                        new TextComponentTranslation("tile." + key + ".name")).getUnformattedText();
        return new TextComponentTranslation("machinometry.configurator.mode.label", name, mode(data)).getUnformattedText();
    }

    @Override public void addInformation(ItemStack stack, World world, java.util.List<String> lines,
            net.minecraft.client.util.ITooltipFlag flag) {
        lines.add(new TextComponentTranslation(RedstoneControl.legacyCopy(read(stack))
                ? "machinometry.configurator.mode.recopy" : "machinometry.configurator.mode.cycle").getUnformattedText());
    }

    @Override public ActionResult<ItemStack> onItemRightClick(World level, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        RayTraceResult hit = rayTrace(level, player, false);
        if (player.isSpectator() || !player.capabilities.allowEdit || (hit != null && hit.typeOfHit != RayTraceResult.Type.MISS))
            return new ActionResult<>(EnumActionResult.PASS, stack);
        if (!level.isRemote) {
            String data = read(stack);
            if (RedstoneControl.legacyCopy(data)) {
                player.sendStatusMessage(new TextComponentTranslation("machinometry.configurator.mode.recopy"), true);
            } else {
                String next = RedstoneControl.withRelativeMode(data, !RedstoneControl.relativeMode(data));
                write(stack, next);
                player.sendStatusMessage(new TextComponentTranslation("machinometry.configurator.mode.changed", mode(next)), true);
            }
        }
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    @Override public EnumActionResult onItemUse(EntityPlayer player, World level, BlockPos pos,
            EnumHand hand, EnumFacing face, float x, float y, float z) {
        ItemStack stack = player.getHeldItem(hand);
        net.minecraft.tileentity.TileEntity entity = level.getTileEntity(pos);
        if (!(entity instanceof RedstoneControl.Target)) return EnumActionResult.PASS;
        if (player.isSpectator() || !player.capabilities.allowEdit || !level.isBlockModifiable(player, pos))
            return EnumActionResult.FAIL;
        if (!level.isRemote) {
            RedstoneControl control = ((RedstoneControl.Target) entity).control();
            String id = level.getBlockState(pos).getBlock().getRegistryName().toString();
            String facing = level.getBlockState(pos).getValue(ProbeBlock.FACING).name().toLowerCase(java.util.Locale.ROOT);
            String data = read(stack);
            String result;
            if (player.isSneaking()) {
                boolean relative = RedstoneControl.legacyCopy(data) || RedstoneControl.relativeMode(data);
                write(stack, control.copyRule(id, facing, relative));
                result = "copied";
            } else {
                result = control.pasteRule(id, data, facing);
                if ("pasted".equals(result)) entity.markDirty();
            }
            player.sendStatusMessage(new TextComponentTranslation("machinometry.configurator." + result,
                    new TextComponentTranslation("tile." + id.replace(':', '.') + ".name")), true);
        }
        return EnumActionResult.SUCCESS;
    }
}
