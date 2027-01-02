package com.nstut.machinometry.forge;

import com.nstut.machinometry.api.ProbeBlock;
import com.nstut.machinometry.api.ProbeBlockEntity;
import net.minecraft.tileentity.TileEntity;

import com.nstut.machinometry.core.RedstoneControl;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;

public final class GaugeConfigurator extends Item {
    private static final java.util.WeakHashMap<ItemStack, Pending> selections = new java.util.WeakHashMap<>();
    private static final class Pending {
        final java.lang.ref.WeakReference<Object> owner;
        final java.lang.ref.WeakReference<TileEntity> source;
        final EnumFacing face;
        final long expires;

        Pending(Object player, TileEntity machine, EnumFacing face, long now) {
            this.owner = new java.lang.ref.WeakReference<>(player);
            this.source = new java.lang.ref.WeakReference<>(machine);
            this.face = face;
            this.expires = now + 600;
        }
    }

    private static final String ACTION = "MachinometryAction", PREVIEW = "MachinometrySelection", UNTIL = "MachinometryUntil";

    private static String action(ItemStack stack) {
        String value = stack.hasTagCompound() ? stack.getTagCompound().getString(ACTION) : "";
        return value.equals("link") || value.equals("unlink") ? value : "copy";
    }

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
        if (!action(stack).equals("copy"))
            return new TextComponentTranslation("machinometry.configurator.mode.label", super.getItemStackDisplayName(stack),
                    new TextComponentTranslation("machinometry.selector." + action(stack))).getUnformattedText();
        String data = read(stack);
        String key = RedstoneControl.copiedType(data);
        String name = key.isEmpty() ? super.getItemStackDisplayName(stack) :
                new TextComponentTranslation("machinometry.configurator.loaded",
                        new TextComponentTranslation("tile." + key + ".name")).getUnformattedText();
        return new TextComponentTranslation("machinometry.configurator.mode.label", name, mode(data)).getUnformattedText();
    }

    @Override public void addInformation(ItemStack stack, World world, java.util.List<String> lines,
            net.minecraft.client.util.ITooltipFlag flag) {
        String mode = action(stack);
        lines.add(new TextComponentTranslation("machinometry.selector." + mode + ".help").getUnformattedText());
        if (mode.equals("link") && world != null) {
            String[] parts = stack.getTagCompound().getString(PREVIEW).split("[|]");
            long remaining = stack.getTagCompound().getLong(UNTIL) - world.getTotalWorldTime();
            if (parts.length == 3 && remaining > 0 && remaining <= 600) {
                lines.add(new TextComponentTranslation("machinometry.selector.selection",
                        new TextComponentTranslation(parts[0]), parts[1], parts[2]).getUnformattedText());
                lines.add(new TextComponentTranslation("machinometry.selector.remaining", (remaining + 19) / 20).getUnformattedText());
            }
        }
        if (!mode.equals("copy")) {
            String key = RedstoneControl.copiedType(read(stack));
            if (!key.isEmpty()) {
                lines.add(new TextComponentTranslation("machinometry.selector.source",
                        new TextComponentTranslation("tile." + key + ".name")).getUnformattedText());
                lines.add(mode(read(stack)).getUnformattedText());
            }
        }
        lines.add(new TextComponentTranslation("machinometry.selector.cycle").getUnformattedText());
    }

    @Override public ActionResult<ItemStack> onItemRightClick(World level, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        RayTraceResult hit = rayTrace(level, player, false);
        if (player.isSpectator() || !player.capabilities.allowEdit || (hit != null && hit.typeOfHit != RayTraceResult.Type.MISS))
            return new ActionResult<>(EnumActionResult.PASS, stack);
        if (!level.isRemote) {
            String data = read(stack);
            if (!player.isSneaking()) {
                String current = action(stack);
                String next = current.equals("copy") ? "link" : current.equals("link") ? "unlink" : "copy";
                selections.remove(stack);
                if (!stack.hasTagCompound()) stack.setTagCompound(new net.minecraft.nbt.NBTTagCompound());
                stack.getTagCompound().setString(ACTION, next);
                stack.getTagCompound().setString(PREVIEW, "");
                player.sendStatusMessage(new TextComponentTranslation("machinometry.selector." + next + ".help"), true);
            } else if (RedstoneControl.legacyCopy(data)) {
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
        if (entity == null || (!(entity instanceof RedstoneControl.Target) && !player.isSneaking())) return EnumActionResult.PASS;
        if (player.isSpectator() || !player.capabilities.allowEdit || !level.isBlockModifiable(player, pos))
            return EnumActionResult.FAIL;
        if (!level.isRemote) {
            String mode = action(stack);
            Pending pending = selections.remove(stack);
            if (mode.equals("link")) stack.getTagCompound().setString(PREVIEW, "");
            if (pending != null && (pending.owner.get() != player || pending.expires <= level.getTotalWorldTime()))
                pending = null;
            if (!(entity instanceof RedstoneControl.Target)) {
                if (!mode.equals("link")) {
                    player.sendStatusMessage(new TextComponentTranslation("machinometry.selector.cycleLink"), true);
                    return EnumActionResult.SUCCESS;
                }

                if (pending != null && pending.source.get() == entity && pending.face == face) {
                    player.sendStatusMessage(new TextComponentTranslation("machinometry.mount.cancel"), true);
                } else {
                    selections.put(stack, new Pending(player, entity, face, level.getTotalWorldTime()));
                    stack.getTagCompound().setString(PREVIEW, level.getBlockState(pos).getBlock().getTranslationKey() + ".name"
                            + "|" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + "|" + face);
                    stack.getTagCompound().setLong(UNTIL, level.getTotalWorldTime() + 600);
                    player.sendStatusMessage(new TextComponentTranslation("machinometry.mount.select",
                            level.getBlockState(pos).getBlock().getLocalizedName(),
                            pos.getX() + ", " + pos.getY() + ", " + pos.getZ(), face.toString()), true);
                }
                return EnumActionResult.SUCCESS;
            }
            if (!mode.equals("copy") && (!(entity instanceof ProbeBlockEntity) || ((ProbeBlockEntity) entity).control().isFlow())) {
                player.sendStatusMessage(new TextComponentTranslation("machinometry.selector.inline"), true);
                return EnumActionResult.SUCCESS;
            }
            if (mode.equals("unlink")) {
                ((ProbeBlockEntity) entity).mount().load("");
                ((ProbeBlockEntity) entity).mountChanged();
                entity.markDirty();
                player.sendStatusMessage(new TextComponentTranslation("machinometry.mount.direct"), true);
                return EnumActionResult.SUCCESS;
            }
            if (mode.equals("link")) {
                if (pending == null) {
                    player.sendStatusMessage(new TextComponentTranslation("machinometry.selector.pick"), true);
                    return EnumActionResult.SUCCESS;
                }
                TileEntity source = pending.source.get();
                boolean bound = entity instanceof ProbeBlockEntity && source != null && source.getWorld() == level
                        && level.isBlockLoaded(source.getPos())
                        && level.isBlockModifiable(player, source.getPos()) && level.getTileEntity(source.getPos()) == source
                        && ((ProbeBlockEntity) entity).bind(source.getPos(), pending.face);
                player.sendStatusMessage(new TextComponentTranslation(bound ? "machinometry.mount.bound" : "machinometry.mount.failed"), true);
                return EnumActionResult.SUCCESS;
            }
            RedstoneControl control = ((RedstoneControl.Target) entity).control();
            net.minecraft.block.Block reader = entity instanceof ProbeBlockEntity
                    ? ((ProbeBlockEntity) entity).activeProbe() : level.getBlockState(pos).getBlock();
            String id = reader.getRegistryName().toString();
            String facing = level.getBlockState(pos).getValue(ProbeBlock.FACING).name().toLowerCase(java.util.Locale.ROOT);
            String data = read(stack);
            String result;
            if (player.isSneaking()) {
                boolean relative = RedstoneControl.legacyCopy(data) || RedstoneControl.relativeMode(data);
                write(stack, com.nstut.machinometry.api.ReadingPanel.copy(entity, control, id, facing, relative));
                result = "copied";
            } else {
                result = com.nstut.machinometry.api.ReadingPanel.paste(entity, control, id, data, facing);
                if ("pasted".equals(result)) {
                    entity.markDirty();
                    if (entity instanceof ProbeBlockEntity)
                        id = ((ProbeBlockEntity) entity).activeProbe().getRegistryName().toString();
                }
            }
            player.sendStatusMessage(new TextComponentTranslation("machinometry.configurator." + result,
                    new TextComponentTranslation("tile." + id.replace(':', '.') + ".name")), true);
        }
        return EnumActionResult.SUCCESS;
    }
}
