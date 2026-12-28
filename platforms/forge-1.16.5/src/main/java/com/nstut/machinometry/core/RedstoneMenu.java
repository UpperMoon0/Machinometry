package com.nstut.machinometry.core;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.container.ChestContainer;
import net.minecraft.inventory.container.ClickType;
import net.minecraft.inventory.container.ContainerType;
import net.minecraft.inventory.container.SimpleNamedContainerProvider;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.World;

/** Vanilla menu protocol. The server owns every button and never accepts item transfers. */
public final class RedstoneMenu extends ChestContainer {
    static final String SIDES = "MachinometrySides";
    private static final Item[] ICONS = {
        Items.LEVER, Items.COMPARATOR, Items.QUARTZ, Items.COMPASS, Items.REPEATER, Items.BARRIER,
        Items.PAPER, Items.TRIPWIRE_HOOK, Items.TNT,
        Items.REDSTONE, Items.REDSTONE_TORCH, Items.EMERALD, null, Items.ENDER_EYE, null,
        Items.REDSTONE, Items.GOLD_INGOT, Items.EMERALD,
        Items.REDSTONE, Items.SLIME_BALL, Items.EMERALD, null, null, null,
        Items.REDSTONE, Items.CLOCK, Items.EMERALD
    };
    private final TileEntity target;
    private final RedstonePanel panel;

    public static void open(PlayerEntity player, TileEntity entity, RedstoneControl control) {
        if (player.isSpectator() || !player.mayBuild()) return;
        player.openMenu(new SimpleNamedContainerProvider((id, inventory, user) ->
                new RedstoneMenu(id, inventory, entity, control),
                new TranslationTextComponent("machinometry.redstone")));
    }

    private RedstoneMenu(int id, PlayerInventory inventory, TileEntity target, RedstoneControl control) {
        super(ContainerType.GENERIC_9x3, id, inventory, new Inventory(27), 3);
        this.target = target;
        panel = new RedstonePanel(control);
        paint();
    }

    @Override public boolean stillValid(PlayerEntity player) {
        World level = target.getLevel();
        BlockPos pos = target.getBlockPos();
        return level != null && !target.isRemoved() && !player.isSpectator() && player.mayBuild()
                && player.level == level && player.distanceToSqr(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5) <= 64
                && level.hasChunkAt(pos) && level.getBlockEntity(pos) == target && level.mayInteract(player, pos);
    }

    @Override public ItemStack quickMoveStack(PlayerEntity player, int index) { return ItemStack.EMPTY; }

    @Override public ItemStack clicked(int slot, int button, ClickType type, PlayerEntity player) {
        // Buttons 2 through 7 toggle one face. Vanilla left clicks still cycle presets.
        boolean toggle = slot == 3 && button >= 2 && button <= 7;
        if (type == ClickType.PICKUP && (button == 0 || toggle) && slot >= 0 && slot < 27 && stillValid(player)) {
            if (toggle ? panel.toggleSide(button - 2) : panel.click(slot)) target.setChanged();
            paint();
        }
        if (player instanceof ServerPlayerEntity) ((ServerPlayerEntity) player).refreshContainer(this);
        return ItemStack.EMPTY;
    }

    private void paint() {
        for (int i = 0; i < ICONS.length; i++) {
            if (ICONS[i] == null) continue;
            ItemStack item = new ItemStack(ICONS[i]);
            item.setHoverName(new TranslationTextComponent("machinometry.redstone." + i, panel.label(i)));
            if (i == 3) item.getOrCreateTag().putInt(SIDES, RedstoneControl.sideMask(panel.label(i)));
            getContainer().setItem(i, item);
        }
    }
}
