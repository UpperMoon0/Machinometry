package com.nstut.machinometry.forge;

import com.nstut.machinometry.core.RedstoneControl;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;

final class GaugeConfigurator extends Item {
    private static final String KEY = "MachinometryRule";

    GaugeConfigurator() {
        setMaxStackSize(1);
        setRegistryName("machinometry", "gauge_configurator");
        setTranslationKey("machinometry.gauge_configurator");
    }

    @Override public String getItemStackDisplayName(ItemStack stack) {
        String key = RedstoneControl.copiedType(stack.hasTagCompound() ? stack.getTagCompound().getString(KEY) : "");
        if (key.isEmpty()) return super.getItemStackDisplayName(stack);
        return new TextComponentTranslation("machinometry.configurator.loaded",
                new TextComponentTranslation("tile." + key + ".name")).getUnformattedText();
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
            String result;
            if (player.isSneaking()) {
                if (!stack.hasTagCompound()) stack.setTagCompound(new net.minecraft.nbt.NBTTagCompound());
                stack.getTagCompound().setString(KEY, control.copyRule(id));
                result = "copied";
            } else {
                result = control.pasteRule(id, stack.hasTagCompound() ? stack.getTagCompound().getString(KEY) : "");
                if ("pasted".equals(result)) entity.markDirty();
            }
            player.sendStatusMessage(new TextComponentTranslation("machinometry.configurator." + result,
                    new TextComponentTranslation("tile." + id.replace(':', '.') + ".name")), true);
        }
        return EnumActionResult.SUCCESS;
    }
}
