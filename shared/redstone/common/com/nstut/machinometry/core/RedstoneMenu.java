package com.nstut.machinometry.core;

import com.nstut.machinometry.api.ReadingPanel;

import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Vanilla menu protocol. The server owns every button and never accepts item transfers. */
public final class RedstoneMenu extends PanelMenuBase {
    private static final Item[] ICONS = {
        Items.LEVER, Items.COMPARATOR, Items.QUARTZ, Items.COMPASS, Items.REPEATER, Items.BARRIER,
        Items.PAPER, Items.TRIPWIRE_HOOK, Items.TNT,
        Items.REDSTONE, Items.REDSTONE_TORCH, Items.EMERALD, Items.CLOCK, Items.SPYGLASS, null,
        Items.REDSTONE, Items.GOLD_INGOT, Items.EMERALD,
        Items.REDSTONE, Items.SLIME_BALL, Items.EMERALD, null, null, null,
        Items.REDSTONE, Items.CLOCK, Items.EMERALD
    };
    private final BlockEntity target;
    private final Player owner;
    private long refreshAt;
    private int revision;
    private boolean rejected;
    private final ReadingPanel.Source readings;
    private final RedstonePanel panel;
    private final MountEditor editor;
    private final RedstoneControl control;
    private final PanelEdit edit = new PanelEdit();

    /** Leave item-driven actions to their own handlers. Sneak-use retains vanilla placement. */
    public static boolean reservedItem(ItemStack stack) {
        return stack.getItem() instanceof GaugeConfigurator || (!stack.isEmpty()
                && "create:display_link".equals(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString()));
    }

    public static String interact(Player player, BlockEntity entity, RedstoneControl control, String preset) {
        var level = entity.getLevel();
        if (level == null || player.isSpectator() || !player.mayBuild()
                || !level.mayInteract(player, entity.getBlockPos())) return null;
        if (preset != null && !preset.isEmpty() && !"diagnostic".equalsIgnoreCase(preset)
                && !"live".equalsIgnoreCase(preset)) return control.configure(preset);
        open(player, entity, control);
        return null;
    }

    public static void open(Player player, BlockEntity entity, RedstoneControl control) {
        if (player.isSpectator() || !player.getAbilities().mayBuild) return;
        var reading = com.nstut.machinometry.api.ComputerReadings.read(entity);
        String unit = reading == null ? "" : String.valueOf(reading.get("unit"));
        if (reading != null && "flow".equals(reading.get("kind"))) unit += "/t";
        player.openMenu(new SimpleMenuProvider((id, inventory, user) ->
                new RedstoneMenu(id, inventory, entity, control),
                Component.translatable("machinometry.redstone", control.save(),
                        entity instanceof com.nstut.machinometry.api.ProbeBlockEntity p
                                ? p.activeProbe().getName() : entity.getBlockState().getBlock().getName(), unit,
                        entity instanceof com.nstut.machinometry.api.OffsetPanel ? "target" : "")));
    }

    private RedstoneMenu(int id, Inventory inventory, BlockEntity target, RedstoneControl control) {
        super(id, inventory);
        this.target = target;
        owner = inventory.player;
        this.control = control;
        readings = ReadingPanel.of(target, control);
        panel = new RedstonePanel(control);
        editor = control.isFlow() ? null : editor(target, inventory.player);
        paint();
    }

    @Override public boolean stillValid(Player player) {
        var level = target.getLevel();
        var pos = target.getBlockPos();
        return panel.current() && level != null && !target.isRemoved() && !player.isSpectator() && player.getAbilities().mayBuild
                && player.level() == level && player.distanceToSqr(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5) <= 64
                && level.hasChunkAt(pos) && level.getBlockEntity(pos) == target && level.mayInteract(player, pos);
    }

    @Override public boolean clickMenuButton(Player player, int id) {
        if (player.containerMenu != this || !stillValid(player)) return false;
        if (id >= 110 && id <= 126) {
            if (editor == null || (!editor.open() && id != 124)) return false;
            editor.press(id - 110);
            if (id == 122) {
                revision++;
                rejected = !"direct".equals(editor.key(15)) && !"linked".equals(editor.key(15));
            }
            paint();
            return true;
        }
        if (editor != null && editor.open()) {
            if (!editor.input(id)) return false;
            paint();
            return true;
        }
        if (id >= ReadingPanel.FIRST && id < ReadingPanel.LIMIT) {
            if (!ReadingPanel.apply(readings, id)) return false;
            target.setChanged();
            paint();
            return true;
        }
        if (!edit.receive(id, control)) return false;
        target.setChanged();
        paint();
        return true;
    }

    @Override void press(int index) {
        if (!stillValid(owner)) return;
        if (editor != null && (editor.open() || index == 14)) editor.press(index);
        else if (ReadingPanel.press(readings, index)) target.setChanged();
        else if (panel.visible(index) && panel.click(index)) target.setChanged();
        paint();
    }

    @Override public void broadcastChanges() {
        if (editor != null && editor.open() && owner.level().getGameTime() >= refreshAt && stillValid(owner)) {
            preview();
        }
        if (readings != null && (editor == null || !editor.open()) && owner.level().getGameTime() >= refreshAt && stillValid(owner)) {
            refreshAt = owner.level().getGameTime() + 10;
            paintReadings();
        }
        super.broadcastChanges();
    }

    private void preview() {
        var level = owner.level();
        refreshAt = level.getGameTime() + 10;
        var pos = new net.minecraft.core.BlockPos(editor.x(), editor.y(), editor.z());
        var origin = target.getBlockPos();
        String status = editor.key(15);
        ItemStack icon = new ItemStack(Items.BARRIER);
        Component name = Component.translatable("machinometry.mount.ui.unknown");
        String problem = null;
        String measurement = "";
        if (pos.equals(origin)) problem = "self";
        else if (!MountSelection.within(origin.getX(), origin.getY(), origin.getZ(),
                pos.getX(), pos.getY(), pos.getZ())) problem = "range";
        else if (!level.hasChunkAt(pos)) problem = "unloaded";
        else if (!level.mayInteract(owner, pos)) problem = "protected";
        else {
            var state = level.getBlockState(pos);
            if (state.isAir()) problem = "empty";
            else if (level.getBlockEntity(pos) instanceof RedstoneControl.Target) {
                // A second gauge can be directly behind this one. Never present it as a machine.
                problem = "instrument";
                name = Component.translatable("machinometry.mount.ui.noMachine");
            }
            else {
                name = state.getBlock().getName();
                var item = new ItemStack(state.getBlock());
                if (!item.isEmpty()) icon = item;
                if ("direct".equals(status) && target instanceof com.nstut.machinometry.api.StorageGauge storage) {
                    if (!storage.hasDirectStoragePort(pos, net.minecraft.core.Direction.values()[editor.side()]))
                        problem = "incompatible";
                } else if (level.getBlockEntity(pos) == null) problem = "incompatible";
                else if (("pending".equals(status) || "failed".equals(status))
                        && !((com.nstut.machinometry.api.OffsetPanel)target).canBind(pos,
                        net.minecraft.core.Direction.values()[editor.side()])) problem = "incompatible";
            }
        }
        if (!"changed".equals(status) && !"invalid".equals(status) && !"pendingDirect".equals(status)) {
            if (problem != null) status = problem;
            else if ("linked".equals(status) || "direct".equals(status)) {
                var data = com.nstut.machinometry.api.ComputerReadings.read(target);
                if (data != null && Boolean.TRUE.equals(data.get("available"))) {
                    status = "direct".equals(status) ? "directLive" : "live";
                    measurement = String.valueOf(data.get("displayValueExact"));
                    // An empty item slot can advertise 99 while most stacks cap at 64 or less.
                    // Do not present a sum of slot limits as usable inventory space.
                    if (!"machinometry:inventory_gauge".equals(data.get("id")) && data.containsKey("capacityExact"))
                        measurement += " / " + data.get("capacityExact");
                    measurement += " " + data.get("displayUnit");
                } else {
                    status = data != null && "warming_up".equals(data.get("status")) ? "warming" : "waiting";
                }
            }
        }
        label(icon, Component.translatable("machinometry.mount.ui.block", name));
        getContainer().setItem(11, icon);
        var badge = new ItemStack(Items.PAPER);
        label(badge, Component.translatable("machinometry.mount.ui." + status, (rejected ? "error" : "ok") + revision, measurement));
        getContainer().setItem(15, badge);
    }

    private void paint() {
        for (int i = 0; i < ICONS.length; i++) {
            getContainer().setItem(i, ItemStack.EMPTY);
            if (editor != null && (editor.open() || i == 14)) {
                if (i != 11 && i != 15 && editor.key(i) != null) {
                    String key = "machinometry.mount.ui." + editor.key(i);
                    ItemStack icon = new ItemStack(i == 12 ? Items.EMERALD : i == 14 ? Items.COMPASS : Items.PAPER);
                    label(icon, Component.translatable(key, editor.value(i)));
                    getContainer().setItem(i, icon);
                }
                continue;
            }
            if (ICONS[i] == null || !panel.visible(i)) continue;
            var item = new ItemStack(ICONS[i]);
            label(item, Component.translatable(i == 7 && panel.alarmState() == 2
                    ? "machinometry.panel.stopPulse" : "machinometry.redstone." + i, panel.label(i)));
            getContainer().setItem(i, item);
        }
        if (editor != null && editor.open()) preview();
        else paintReadings();
    }

    private void paintReadings() {
        if (readings == null) return;
        var mode = new ItemStack(Items.COMPARATOR);
        label(mode, Component.translatable("machinometry.panel.readingSlot",
                Component.translatable("block." + readings.readingId().replace(':', '.')), ReadingPanel.describe(readings)));
        getContainer().setItem(21, mode);
        var face = new ItemStack(Items.PAPER);
        label(face, Component.translatable("machinometry.panel.faceSlot",
                Component.translatable("machinometry.panel." + (readings.pinned() ? "diagnosticFace" : "liveFace")), readings.inspection()));
        getContainer().setItem(22, face);
        var samples = new ItemStack(Items.CLOCK);
        label(samples, Component.translatable("machinometry.panel.chart", readings.statistics(), readings.chart()));
        getContainer().setItem(23, samples);
    }

    private static MountEditor editor(BlockEntity target, Player owner) {
        if (!(target instanceof com.nstut.machinometry.api.OffsetPanel)) return null;
        final com.nstut.machinometry.api.OffsetPanel panel = (com.nstut.machinometry.api.OffsetPanel) target;
        final net.minecraft.world.level.Level level = target.getLevel();
        final net.minecraft.core.BlockPos origin = target.getBlockPos();
        int face = level.getBlockState(origin).getValue(com.nstut.machinometry.api.ProbeBlock.FACING).ordinal();
        return new MountEditor(panel, origin.getX(), origin.getY(), origin.getZ(), face, new MountEditor.Actions() {
            @Override public boolean bind(int x, int y, int z, int side) {
                net.minecraft.core.BlockPos pos = new net.minecraft.core.BlockPos(x, y, z);
                return level.hasChunkAt(pos) && level.mayInteract(owner, pos)
                        && panel.bind(pos, net.minecraft.core.Direction.values()[side]);
            }

            @Override public String preview(int x, int y, int z) {
                net.minecraft.core.BlockPos pos = new net.minecraft.core.BlockPos(x, y, z);
                return level.hasChunkAt(pos) && level.mayInteract(owner, pos)
                        ? net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString() : "—";
            }

            @Override public void direct() {
                panel.mount().load("");
                panel.mountChanged();
                target.setChanged();
            }
        });
    }
}
