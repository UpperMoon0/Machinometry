package com.nstut.machinometry.core;

import com.nstut.machinometry.api.ReadingPanel;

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
        Items.REDSTONE, Items.REDSTONE_TORCH, Items.EMERALD, Items.CLOCK, Items.ENDER_EYE, null,
        Items.REDSTONE, Items.GOLD_INGOT, Items.EMERALD,
        Items.REDSTONE, Items.SLIME_BALL, Items.EMERALD, null, null, null,
        Items.REDSTONE, Items.CLOCK, Items.EMERALD
    };
    private final TileEntity target;
    private final ReadingPanel.Source readings;
    private final RedstonePanel panel;
    private final MountEditor editor;

    public static void open(PlayerEntity player, TileEntity entity, RedstoneControl control) {
        if (player.isSpectator() || !player.mayBuild()) return;
        player.openMenu(new SimpleNamedContainerProvider((id, inventory, user) ->
                new RedstoneMenu(id, inventory, entity, control),
                new TranslationTextComponent("machinometry.redstone")));
    }

    private RedstoneMenu(int id, PlayerInventory inventory, TileEntity target, RedstoneControl control) {
        super(ContainerType.GENERIC_9x3, id, inventory, new Inventory(27), 3);
        this.target = target;
        viewer = inventory.player;
        readings = ReadingPanel.of(target, control);
        panel = new RedstonePanel(control);
        editor = control.isFlow() ? null : editor(target, inventory.player);
        paint();
    }

    private int refresh;
    private final PlayerEntity viewer;

    @Override public void broadcastChanges() {
        if (viewer != null && ++refresh >= 10) {
            refresh = 0;
            if (readings != null && (editor == null || !editor.open()) && stillValid(viewer)) {
                for (int i = 21; i <= 23; i++) paintReading(i);
            }
        }
        super.broadcastChanges();
    }

    @Override public boolean stillValid(PlayerEntity player) {
        World level = target.getLevel();
        BlockPos pos = target.getBlockPos();
        return panel.current() && level != null && !target.isRemoved() && !player.isSpectator() && player.mayBuild()
                && player.level == level && player.distanceToSqr(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5) <= 64
                && level.hasChunkAt(pos) && level.getBlockEntity(pos) == target && level.mayInteract(player, pos);
    }

    @Override public ItemStack quickMoveStack(PlayerEntity player, int index) { return ItemStack.EMPTY; }

    @Override public ItemStack clicked(int slot, int button, ClickType type, PlayerEntity player) {
        // Buttons 2 through 7 toggle one face. Vanilla left clicks still cycle presets.
        boolean input = slot == 9 && button >= 10 && button <= 66 && editor != null && editor.open();
        boolean reading = slot == 21 && button >= ReadingPanel.FIRST && button < ReadingPanel.LIMIT;
        boolean toggle = slot == 3 && button >= 2 && button <= 7;
        if (type == ClickType.PICKUP && (button == 0 || toggle || input || reading) && slot >= 0 && slot < 27 && stillValid(player)) {
            if (input) editor.input(button - 10);
            else if (editor != null && (editor.open() || slot == 14)) editor.press(slot);
            else if (reading ? ReadingPanel.apply(readings, button) : ReadingPanel.press(readings, slot)) target.setChanged();
            else if (toggle ? panel.toggleSide(button - 2) : panel.click(slot)) target.setChanged();
            paint();
        }
        if (player instanceof ServerPlayerEntity) ((ServerPlayerEntity) player).refreshContainer(this);
        return ItemStack.EMPTY;
    }

    private void paintReading(int i) {
        ItemStack data = new ItemStack(i == 21 ? Items.COMPARATOR : i == 22 ? Items.PAPER : Items.CLOCK);
        if (i == 23) data.setHoverName(new net.minecraft.util.text.StringTextComponent(readings.statistics()));
        else {
            TranslationTextComponent text = i == 21 ? new TranslationTextComponent("machinometry.panel.readingSlot",
                    new TranslationTextComponent("block." + readings.readingId().replace(':', '.'))) : new TranslationTextComponent("machinometry.panel.faceSlot",
                    new TranslationTextComponent("machinometry.panel." + (readings.pinned() ? "diagnosticFace" : "liveFace")),
                    readings.inspection());
            data.setHoverName(text);
        }
        if (i == 21) data.getOrCreateTag().putString("GaugeModes", ReadingPanel.describe(readings));
        if (i == 23) data.getOrCreateTag().putString("GaugeChart", readings.chart());
        getContainer().setItem(i, data);
    }

    private void paint() {
        for (int i = 0; i < ICONS.length; i++) {
            getContainer().setItem(i, ItemStack.EMPTY);
            if (editor != null && (editor.open() || i == 14)) {
                if (editor.key(i) != null) {
                    String key = "machinometry.mount.ui." + editor.key(i);
                    ItemStack icon = new ItemStack(i == 12 ? Items.EMERALD : i == 14 ? Items.COMPASS : Items.PAPER);
                    icon.setHoverName(new TranslationTextComponent(key, editor.value(i)));
                    if ((i == 11 || i == 15) && !("changed".equals(editor.key(i)) || "invalid".equals(editor.key(i))
                            || "pendingDirect".equals(editor.key(i))) && !"—".equals(editor.value(11))
                            && target.getLevel().getBlockEntity(new BlockPos(editor.x(), editor.y(), editor.z())) instanceof RedstoneControl.Target) {
                        key = "machinometry.mount.ui." + (i == 11 ? "noMachine" : "instrument");
                        if (i == 11) icon = new ItemStack(Items.BARRIER);
                        icon.setHoverName(new TranslationTextComponent(key));
                    } else if (i == 11 && !"—".equals(editor.value(i))) {
                        ItemStack block = new ItemStack(target.getLevel().getBlockState(new BlockPos(editor.x(), editor.y(), editor.z())).getBlock());
                        if (!block.isEmpty()) icon = block;
                    }
                    if (i == 15) {
                        String status = editor.key(i);
                        int state = "changed".equals(status) ? 3 : "pendingDirect".equals(status) ? 2
                                : "direct".equals(status) || "linked".equals(status) ? 0 : 1;
                        icon.getOrCreateTag().putInt("GaugeInput", state);
                    }
                    if (i == 1 || i == 4 || i == 7 || i == 9) {
                        icon.getOrCreateTag().putInt("GaugeInput", i == 9 ? editor.side() : Integer.parseInt(editor.value(i)));
                    }
                    getContainer().setItem(i, icon);
                }
                continue;
            }
            if (readings != null && i >= 21 && i <= 23) {
                paintReading(i);
                continue;
            }
            if (ICONS[i] == null || !panel.visible(i)) continue;
            ItemStack item = new ItemStack(ICONS[i]);
            item.setHoverName(new TranslationTextComponent(i == 7 && panel.alarmState() == 2
                    ? "machinometry.panel.stopPulse" : "machinometry.redstone." + i, panel.label(i)));
            if (i == 0) item.getOrCreateTag().putInt("GaugeInput", panel.alarmState());
            if (i == 3) item.getOrCreateTag().putInt(SIDES, RedstoneControl.sideMask(panel.label(i)));
            getContainer().setItem(i, item);
        }
    }

    private static MountEditor editor(TileEntity target, PlayerEntity owner) {
        if (!(target instanceof com.nstut.machinometry.api.ProbeBlockEntity)) return null;
        final com.nstut.machinometry.api.ProbeBlockEntity panel = (com.nstut.machinometry.api.ProbeBlockEntity) target;
        final World level = target.getLevel();
        final net.minecraft.util.math.BlockPos origin = target.getBlockPos();
        int face = level.getBlockState(origin).getValue(com.nstut.machinometry.api.ProbeBlock.FACING).ordinal();
        return new MountEditor(panel, origin.getX(), origin.getY(), origin.getZ(), face, new MountEditor.Actions() {
            @Override public boolean bind(int x, int y, int z, int side) {
                net.minecraft.util.math.BlockPos pos = new net.minecraft.util.math.BlockPos(x, y, z);
                return level.hasChunkAt(pos) && level.mayInteract(owner, pos)
                        && panel.bind(pos, net.minecraft.util.Direction.values()[side]);
            }

            @Override public String preview(int x, int y, int z) {
                net.minecraft.util.math.BlockPos pos = new net.minecraft.util.math.BlockPos(x, y, z);
                return level.hasChunkAt(pos) && level.mayInteract(owner, pos)
                        ? level.getBlockState(pos).getBlock().getRegistryName().toString() : "—";
            }

            @Override public void direct() {
                panel.mount().load("");
                panel.mountChanged();
                target.setChanged();
            }
        });
    }
}
