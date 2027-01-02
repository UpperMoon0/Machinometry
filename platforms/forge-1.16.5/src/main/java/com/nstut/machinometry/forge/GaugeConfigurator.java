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

    private static final String ACTION = "MachinometryAction", PREVIEW = "MachinometrySelection", UNTIL = "MachinometryUntil";

    private static String action(ItemStack stack) {
        String value = stack.hasTag() ? stack.getTag().getString(ACTION) : "";
        return value.equals("link") || value.equals("unlink") ? value : "copy";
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
        if (!action(stack).equals("copy"))
            return new TranslationTextComponent("machinometry.configurator.mode.label", super.getName(stack),
                    new TranslationTextComponent("machinometry.selector." + action(stack)));
        String data = read(stack);
        String key = RedstoneControl.copiedType(data);
        ITextComponent name = key.isEmpty() ? super.getName(stack) : new TranslationTextComponent(
                "machinometry.configurator.loaded", new TranslationTextComponent("block." + key));
        return new TranslationTextComponent("machinometry.configurator.mode.label", name, mode(data));
    }

    @Override public void appendHoverText(ItemStack stack, World level, java.util.List<ITextComponent> lines,
            net.minecraft.client.util.ITooltipFlag flag) {
        String mode = action(stack);
        lines.add(new TranslationTextComponent("machinometry.selector." + mode + ".help"));
        if (mode.equals("link") && level != null) {
            String[] parts = stack.getTag().getString(PREVIEW).split("[|]");
            long remaining = stack.getTag().getLong(UNTIL) - level.getGameTime();
            if (parts.length == 3 && remaining > 0 && remaining <= 600) {
                lines.add(new TranslationTextComponent("machinometry.selector.selection",
                        new TranslationTextComponent(parts[0]), parts[1], parts[2]));
                lines.add(new TranslationTextComponent("machinometry.selector.remaining", (remaining + 19) / 20));
            }
        }
        if (!mode.equals("copy")) {
            String key = RedstoneControl.copiedType(read(stack));
            if (!key.isEmpty()) {
                lines.add(new TranslationTextComponent("machinometry.selector.source",
                        new TranslationTextComponent("block." + key)));
                lines.add(mode(read(stack)));
            }
        }
        lines.add(new TranslationTextComponent("machinometry.selector.cycle"));
    }

    @Override public ActionResult<ItemStack> use(World level, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isSpectator() || !player.abilities.mayBuild ||
                getPlayerPOVHitResult(level, player, RayTraceContext.FluidMode.NONE).getType() != RayTraceResult.Type.MISS)
            return new ActionResult<>(ActionResultType.PASS, stack);
        if (!level.isClientSide) {
            String data = read(stack);
            if (!player.isShiftKeyDown()) {
                String current = action(stack);
                String next = current.equals("copy") ? "link" : current.equals("link") ? "unlink" : "copy";
                selections.remove(stack);
                stack.getOrCreateTag().putString(ACTION, next);
                stack.getOrCreateTag().putString(PREVIEW, "");
                player.displayClientMessage(new TranslationTextComponent("machinometry.selector." + next + ".help"), true);
            } else if (RedstoneControl.legacyCopy(data)) {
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
            String mode = action(stack);
            Pending pending = selections.remove(stack);
            if (mode.equals("link")) stack.getOrCreateTag().putString(PREVIEW, "");
            if (pending != null && (pending.owner.get() != player || pending.expires <= level.getGameTime()))
                pending = null;
            if (!(entity instanceof RedstoneControl.Target)) {
                if (!mode.equals("link")) {
                    player.displayClientMessage(new TranslationTextComponent("machinometry.selector.cycleLink"), true);
                    return ActionResultType.SUCCESS;
                }
                Direction face = context.getClickedFace();
                if (pending != null && pending.source.get() == entity && pending.face == face) {
                    player.displayClientMessage(new TranslationTextComponent("machinometry.mount.cancel"), true);
                } else {
                    selections.put(stack, new Pending(player, entity, face, level.getGameTime()));
                    stack.getOrCreateTag().putString(PREVIEW, level.getBlockState(pos).getBlock().getDescriptionId()
                            + "|" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + "|" + face);
                    stack.getOrCreateTag().putLong(UNTIL, level.getGameTime() + 600);
                    player.displayClientMessage(new TranslationTextComponent("machinometry.mount.select",
                            level.getBlockState(pos).getBlock().getName(),
                            pos.getX() + ", " + pos.getY() + ", " + pos.getZ(), face.toString()), true);
                }
                return ActionResultType.SUCCESS;
            }
            if (!mode.equals("copy") && (!(entity instanceof ProbeBlockEntity) || ((ProbeBlockEntity) entity).control().isFlow())) {
                player.displayClientMessage(new TranslationTextComponent("machinometry.selector.inline"), true);
                return ActionResultType.SUCCESS;
            }
            if (mode.equals("unlink")) {
                ((ProbeBlockEntity) entity).mount().load("");
                ((ProbeBlockEntity) entity).mountChanged();
                entity.setChanged();
                player.displayClientMessage(new TranslationTextComponent("machinometry.mount.direct"), true);
                return ActionResultType.SUCCESS;
            }
            if (mode.equals("link")) {
                if (pending == null) {
                    player.displayClientMessage(new TranslationTextComponent("machinometry.selector.pick"), true);
                    return ActionResultType.SUCCESS;
                }
                TileEntity source = pending.source.get();
                boolean bound = entity instanceof ProbeBlockEntity && source != null && source.getLevel() == level
                        && level.hasChunkAt(source.getBlockPos())
                        && level.mayInteract(player, source.getBlockPos()) && level.getBlockEntity(source.getBlockPos()) == source
                        && ((ProbeBlockEntity) entity).bind(source.getBlockPos(), pending.face);
                player.displayClientMessage(new TranslationTextComponent(bound ? "machinometry.mount.bound" : "machinometry.mount.failed"), true);
                return ActionResultType.SUCCESS;
            }
            RedstoneControl control = ((RedstoneControl.Target) entity).control();
            net.minecraft.block.Block reader = entity instanceof ProbeBlockEntity
                    ? ((ProbeBlockEntity) entity).activeProbe() : level.getBlockState(pos).getBlock();
            String id = reader.getRegistryName().toString();
            String facing = level.getBlockState(pos).getValue(ProbeBlock.FACING).getSerializedName();
            String data = read(stack);
            String result;
            if (player.isShiftKeyDown()) {
                boolean relative = RedstoneControl.legacyCopy(data) || RedstoneControl.relativeMode(data);
                stack.getOrCreateTag().putString(KEY, com.nstut.machinometry.api.ReadingPanel.copy(entity, control, id, facing, relative));
                result = "copied";
            } else {
                result = com.nstut.machinometry.api.ReadingPanel.paste(entity, control, id, data, facing);
                if ("pasted".equals(result)) {
                    entity.setChanged();
                    if (entity instanceof ProbeBlockEntity)
                        reader = ((ProbeBlockEntity) entity).activeProbe();
                }
            }
            player.displayClientMessage(new TranslationTextComponent("machinometry.configurator." + result,
                    reader.getName()), true);
        }
        return ActionResultType.SUCCESS;
    }
}
