package com.nstut.machinometry.forge;

import com.nstut.machinometry.api.ProbeBlock;
import com.nstut.machinometry.api.ProbeBlockEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.Direction;

import com.nstut.machinometry.core.RedstoneControl;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUseContext;
import net.minecraft.util.ActionResult;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.Hand;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.RayTraceContext;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.world.World;
import net.minecraft.util.text.TranslationTextComponent;

public final class GaugeConfigurator extends Item {
    private static final java.util.WeakHashMap<ItemStack, Pending> selections = new java.util.WeakHashMap<>();
    private static final class Pending {
        final java.lang.ref.WeakReference<Object> owner;
        final java.lang.ref.WeakReference<TileEntity> source;
        final Direction face;
        final long expires;

        Pending(Object player, TileEntity machine, Direction face, long now) {
            this.owner = new java.lang.ref.WeakReference<>(player);
            this.source = new java.lang.ref.WeakReference<>(machine);
            this.face = face;
            this.expires = now + 600;
        }
    }

    private static final String KEY = "MachinometryRule";

    GaugeConfigurator() { super(new Item.Properties().stacksTo(1)); }

    private static String read(ItemStack stack) {
        return stack.hasTag() ? stack.getTag().getString(KEY) : "";
    }

    private static ITextComponent mode(String data) {
        return new TranslationTextComponent(RedstoneControl.relativeMode(data)
                ? "machinometry.configurator.mode.relative" : "machinometry.configurator.mode.absolute");
    }

    @Override public ITextComponent getName(ItemStack stack) {
        String data = read(stack);
        String key = RedstoneControl.copiedType(data);
        ITextComponent name = key.isEmpty() ? super.getName(stack) : new TranslationTextComponent(
                "machinometry.configurator.loaded", new TranslationTextComponent("block." + key));
        return new TranslationTextComponent("machinometry.configurator.mode.label", name, mode(data));
    }

    @Override public void appendHoverText(ItemStack stack, World level, java.util.List<ITextComponent> lines,
            net.minecraft.client.util.ITooltipFlag flag) {
        lines.add(new TranslationTextComponent("machinometry.mount.hint"));
        lines.add(new TranslationTextComponent(RedstoneControl.legacyCopy(read(stack))
                ? "machinometry.configurator.mode.recopy" : "machinometry.configurator.mode.cycle"));
    }

    @Override public ActionResult<ItemStack> use(World level, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isSpectator() || !player.abilities.mayBuild ||
                getPlayerPOVHitResult(level, player, RayTraceContext.FluidMode.NONE).getType() != RayTraceResult.Type.MISS)
            return new ActionResult<>(ActionResultType.PASS, stack);
        if (!level.isClientSide) {
            String data = read(stack);
            if (RedstoneControl.legacyCopy(data)) {
                player.displayClientMessage(new TranslationTextComponent("machinometry.configurator.mode.recopy"), true);
            } else {
                String next = RedstoneControl.withRelativeMode(data, !RedstoneControl.relativeMode(data));
                stack.getOrCreateTag().putString(KEY, next);
                player.displayClientMessage(new TranslationTextComponent("machinometry.configurator.mode.changed", mode(next)), true);
            }
        }
        return new ActionResult<>(ActionResultType.SUCCESS, stack);
    }

    @Override public ActionResultType useOn(ItemUseContext context) {
        net.minecraft.world.World level = context.getLevel();
        net.minecraft.util.math.BlockPos pos = context.getClickedPos();
        net.minecraft.entity.player.PlayerEntity player = context.getPlayer();
        ItemStack stack = context.getItemInHand();
        net.minecraft.tileentity.TileEntity entity = level.getBlockEntity(pos);
        if (player == null || entity == null || (!(entity instanceof RedstoneControl.Target) && !player.isShiftKeyDown())) return ActionResultType.PASS;
        if (player.isSpectator() || !player.abilities.mayBuild || !level.mayInteract(player, pos))
            return ActionResultType.FAIL;
        if (!level.isClientSide) {
            Pending pending = selections.remove(stack);
            if (pending != null && (pending.owner.get() != player || pending.expires < level.getGameTime()))
                pending = null;
            if (!(entity instanceof RedstoneControl.Target)) {
                Direction face = context.getClickedFace();
                if (pending != null && pending.source.get() == entity && pending.face == face) {
                    player.displayClientMessage(new TranslationTextComponent("machinometry.mount.cancel"), true);
                } else {
                    selections.put(stack, new Pending(player, entity, face, level.getGameTime()));
                    player.displayClientMessage(new TranslationTextComponent("machinometry.mount.select",
                            level.getBlockState(pos).getBlock().getName(),
                            pos.getX() + ", " + pos.getY() + ", " + pos.getZ(), face.toString()), true);
                }
                return ActionResultType.SUCCESS;
            }
            if (player.isShiftKeyDown() && entity instanceof ProbeBlockEntity && !((ProbeBlockEntity) entity).control().isFlow()
                    && player.getOffhandItem().getItem() == net.minecraft.item.Items.PAPER) {
                ((ProbeBlockEntity) entity).mount().load("");
                ((ProbeBlockEntity) entity).mountChanged();
                entity.setChanged();
                player.displayClientMessage(new TranslationTextComponent("machinometry.mount.direct"), true);
                return ActionResultType.SUCCESS;
            }
            if (pending != null && !player.isShiftKeyDown()) {
                TileEntity source = pending.source.get();
                boolean bound = entity instanceof ProbeBlockEntity && source != null && source.getLevel() == level
                        && level.hasChunkAt(source.getBlockPos())
                        && level.mayInteract(player, source.getBlockPos()) && level.getBlockEntity(source.getBlockPos()) == source
                        && ((ProbeBlockEntity) entity).bind(source.getBlockPos(), pending.face);
                player.displayClientMessage(new TranslationTextComponent(bound ? "machinometry.mount.bound" : "machinometry.mount.failed"), true);
                return ActionResultType.SUCCESS;
            }
            RedstoneControl control = ((RedstoneControl.Target) entity).control();
            String id = level.getBlockState(pos).getBlock().getRegistryName().toString();
            String facing = level.getBlockState(pos).getValue(ProbeBlock.FACING).getSerializedName();
            String data = read(stack);
            String result;
            if (player.isShiftKeyDown()) {
                boolean relative = RedstoneControl.legacyCopy(data) || RedstoneControl.relativeMode(data);
                stack.getOrCreateTag().putString(KEY, control.copyRule(id, facing, relative));
                result = "copied";
            } else {
                result = control.pasteRule(id, data, facing);
                if ("pasted".equals(result)) entity.setChanged();
            }
            player.displayClientMessage(new TranslationTextComponent("machinometry.configurator." + result,
                    level.getBlockState(pos).getBlock().getName()), true);
        }
        return ActionResultType.SUCCESS;
    }
}
