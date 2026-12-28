package com.nstut.machinometry.forge;

import com.nstut.machinometry.core.RedstoneControl;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUseContext;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.text.TranslationTextComponent;

final class GaugeConfigurator extends Item {
    private static final String KEY = "MachinometryRule";

    GaugeConfigurator() { super(new Item.Properties().stacksTo(1)); }

    @Override public net.minecraft.util.text.ITextComponent getName(ItemStack stack) {
        String key = RedstoneControl.copiedType(stack.hasTag() ? stack.getTag().getString(KEY) : "");
        if (key.isEmpty()) return super.getName(stack);
        return new TranslationTextComponent("machinometry.configurator.loaded",
                new TranslationTextComponent("block." + key));
    }

    @Override public ActionResultType useOn(ItemUseContext context) {
        net.minecraft.world.World level = context.getLevel();
        net.minecraft.util.math.BlockPos pos = context.getClickedPos();
        net.minecraft.entity.player.PlayerEntity player = context.getPlayer();
        ItemStack stack = context.getItemInHand();
        net.minecraft.tileentity.TileEntity entity = level.getBlockEntity(pos);
        if (player == null || !(entity instanceof RedstoneControl.Target)) return ActionResultType.PASS;
        if (player.isSpectator() || !player.abilities.mayBuild || !level.mayInteract(player, pos))
            return ActionResultType.FAIL;
        if (!level.isClientSide) {
            RedstoneControl control = ((RedstoneControl.Target) entity).control();
            String id = level.getBlockState(pos).getBlock().getRegistryName().toString();
            String result;
            if (player.isShiftKeyDown()) {
                stack.getOrCreateTag().putString(KEY, control.copyRule(id));
                result = "copied";
            } else {
                result = control.pasteRule(id, stack.hasTag() ? stack.getTag().getString(KEY) : "");
                if ("pasted".equals(result)) entity.setChanged();
            }
            player.displayClientMessage(new TranslationTextComponent("machinometry.configurator." + result,
                    level.getBlockState(pos).getBlock().getName()), true);
        }
        return ActionResultType.SUCCESS;
    }
}
