package com.nstut.machinometry.core;

import com.nstut.machinometry.api.ReadingPanel;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.IInteractionObject;
import net.minecraft.world.World;

/** The chest is a view only. Every click goes through the server-side panel. */
public final class RedstoneMenu extends ContainerChest {
    static final String SIDES = "MachinometrySides";
    private final Buttons buttons;

    public static void open(EntityPlayer player, TileEntity target, RedstoneControl control) {
        if (player.isSpectator() || !player.capabilities.allowEdit) return;
        player.displayGUIChest(new Buttons(target, control, player));
    }

    private RedstoneMenu(InventoryPlayer inventory, Buttons buttons, EntityPlayer player) {
        super(inventory, buttons, player);
        this.buttons = buttons;
        viewer = player;
        buttons.paint();
    }

    private int refresh;
    private final EntityPlayer viewer;

    @Override public void detectAndSendChanges() {
        if (viewer != null && ++refresh >= 10) {
            refresh = 0;
            if (buttons.readings != null && (buttons.editor == null || !buttons.editor.open()) && canInteractWith(viewer)) {
                for (int i = 21; i <= 23; i++) buttons.paintReading(i);
            }
        }
        super.detectAndSendChanges();
    }

    @Override public boolean canInteractWith(EntityPlayer player) {
        TileEntity target = buttons.target;
        World world = target.getWorld();
        BlockPos pos = target.getPos();
        return buttons.panel.current() && world != null && !target.isInvalid() && !player.isSpectator() && player.capabilities.allowEdit
                && player.world == world && player.getDistanceSqToCenter(pos) <= 64
                && world.isBlockLoaded(pos) && world.getTileEntity(pos) == target && world.isBlockModifiable(player, pos);
    }

    @Override public ItemStack transferStackInSlot(EntityPlayer player, int index) { return ItemStack.EMPTY; }

    @Override public ItemStack slotClick(int slot, int button, ClickType type, EntityPlayer player) {
        // Buttons 2 through 7 toggle one face. Vanilla left clicks still cycle presets.
        boolean input = slot == 9 && button >= 10 && button <= 66 && buttons.editor != null && buttons.editor.open();
        boolean reading = slot == 21 && button >= ReadingPanel.FIRST && button < ReadingPanel.LIMIT;
        boolean toggle = slot == 3 && button >= 2 && button <= 7;
        if (type == ClickType.PICKUP && (button == 0 || toggle || input || reading) && slot >= 0 && slot < 27 && canInteractWith(player)) {
            if (input) buttons.editor.input(button - 10);
            else if (buttons.editor != null && (buttons.editor.open() || slot == 14)) buttons.editor.press(slot);
            else if (reading ? ReadingPanel.apply(buttons.readings, button) : ReadingPanel.press(buttons.readings, slot)) buttons.target.markDirty();
            else if (toggle ? buttons.panel.toggleSide(button - 2) : buttons.panel.click(slot)) buttons.target.markDirty();
            buttons.paint();
        }
        if (player instanceof EntityPlayerMP) ((EntityPlayerMP) player).sendContainerToPlayer(this);
        return ItemStack.EMPTY;
    }

    // displayGUIChest delegates to IInteractionObject so the server installs this
    // read-only container while an unmodified client opens the standard chest.
    private static final class Buttons extends InventoryBasic implements IInteractionObject {
        private final TileEntity target;
        private final ReadingPanel.Source readings;
        private final RedstonePanel panel;
        private final MountEditor editor;

        Buttons(TileEntity target, RedstoneControl control, EntityPlayer owner) {
            super("machinometry.redstone", false, 27);
            this.target = target;
            readings = ReadingPanel.of(target, control);
            panel = new RedstonePanel(control);
            editor = control.isFlow() ? null : editor(target, owner);
        }

        // 1.12 flattens the incoming title. A trailing formatting reset keeps
        // this menu distinct from a chest renamed to the translated title.
        @Override public net.minecraft.util.text.ITextComponent getDisplayName() {
            return new TextComponentTranslation("machinometry.redstone").appendText("\u00a7r");
        }

        @Override public String getGuiID() { return "minecraft:chest"; }

        @Override public Container createContainer(InventoryPlayer inventory, EntityPlayer player) {
            return new RedstoneMenu(inventory, this, player);
        }

        private void paintReading(int i) {
            ItemStack data = new ItemStack(i == 21 ? Items.COMPARATOR : i == 22 ? Items.PAPER : Items.CLOCK);
            if (i == 23) data.setStackDisplayName(readings.statistics());
            else {
                TextComponentTranslation text = i == 21 ? new TextComponentTranslation("machinometry.panel.readingSlot",
                        new TextComponentTranslation("tile." + readings.readingId().replace(':', '.') + ".name")) : new TextComponentTranslation("machinometry.panel.faceSlot",
                        new TextComponentTranslation("machinometry.panel." + (readings.pinned() ? "diagnosticFace" : "liveFace")),
                        readings.inspection());
                data.setStackDisplayName(text.getUnformattedText());
            }
            if (i == 21) data.getTagCompound().setString("GaugeModes", ReadingPanel.describe(readings));
            if (i == 23) data.getTagCompound().setString("GaugeChart", readings.chart());
            setInventorySlotContents(i, data);
        }

        void paint() {
            ItemStack[] icons = {
                new ItemStack(Blocks.LEVER), new ItemStack(Items.COMPARATOR), new ItemStack(Items.QUARTZ),
                new ItemStack(Items.COMPASS), new ItemStack(Items.REPEATER), new ItemStack(Blocks.BARRIER),
                new ItemStack(Items.PAPER), new ItemStack(Blocks.TRIPWIRE_HOOK), new ItemStack(Blocks.TNT),
                minus(), new ItemStack(Blocks.REDSTONE_TORCH), plus(), new ItemStack(Items.CLOCK), new ItemStack(Items.ENDER_EYE), null,
                minus(), new ItemStack(Items.GOLD_INGOT), plus(),
                minus(), new ItemStack(Items.SLIME_BALL), plus(), null, null, null,
                minus(), new ItemStack(Items.CLOCK), plus()
            };
            for (int i = 0; i < icons.length; i++) {
                setInventorySlotContents(i, ItemStack.EMPTY);
                if (editor != null && (editor.open() || i == 14)) {
                    if (editor.key(i) != null) {
                        String key = "machinometry.mount.ui." + editor.key(i);
                        ItemStack icon = new ItemStack(i == 12 ? Items.EMERALD : i == 14 ? Items.COMPASS : Items.PAPER);
                        icon.setStackDisplayName(new TextComponentTranslation(key, editor.value(i)).getUnformattedText());
                        if ((i == 11 || i == 15) && !("changed".equals(editor.key(i)) || "invalid".equals(editor.key(i))
                                || "pendingDirect".equals(editor.key(i))) && !"—".equals(editor.value(11))
                                && target.getWorld().getTileEntity(new BlockPos(editor.x(), editor.y(), editor.z())) instanceof RedstoneControl.Target) {
                            key = "machinometry.mount.ui." + (i == 11 ? "noMachine" : "instrument");
                            if (i == 11) icon = new ItemStack(Blocks.BARRIER);
                            icon.setStackDisplayName(new TextComponentTranslation(key).getUnformattedText());
                        } else if (i == 11 && !"—".equals(editor.value(i))) {
                            ItemStack block = new ItemStack(target.getWorld().getBlockState(new BlockPos(editor.x(), editor.y(), editor.z())).getBlock());
                            if (!block.isEmpty()) icon = block;
                        }
                        if (i == 15) {
                            String status = editor.key(i);
                            int state = "changed".equals(status) ? 3 : "pendingDirect".equals(status) ? 2
                                    : "direct".equals(status) || "linked".equals(status) ? 0 : 1;
                            icon.getTagCompound().setInteger("GaugeInput", state);
                        }
                        if (i == 1 || i == 4 || i == 7 || i == 9) {
                            icon.getTagCompound().setInteger("GaugeInput", i == 9 ? editor.side() : Integer.parseInt(editor.value(i)));
                        }
                        setInventorySlotContents(i, icon);
                    }
                    continue;
                }
                if (readings != null && i >= 21 && i <= 23) {
                    paintReading(i);
                    continue;
                }
            if (icons[i] == null || !panel.visible(i)) continue;
                // Legacy stacks store a plain display name, so resolve the component here.
                String label = new TextComponentTranslation(i == 7 && panel.alarmState() == 2
                        ? "machinometry.panel.stopPulse" : "machinometry.redstone." + i, panel.label(i)).getUnformattedText();
                icons[i].setStackDisplayName(label);
                if (i == 0) icons[i].getTagCompound().setInteger("GaugeInput", panel.alarmState());
                if (i == 3) icons[i].getTagCompound().setInteger(SIDES, RedstoneControl.sideMask(panel.label(i)));
                setInventorySlotContents(i, icons[i]);
            }
        }

        private static ItemStack minus() { return new ItemStack(Items.REDSTONE); }
        private static ItemStack plus() { return new ItemStack(Items.EMERALD); }
    }

    private static MountEditor editor(TileEntity target, EntityPlayer owner) {
        if (!(target instanceof com.nstut.machinometry.api.ProbeBlockEntity)) return null;
        final com.nstut.machinometry.api.ProbeBlockEntity panel = (com.nstut.machinometry.api.ProbeBlockEntity) target;
        final World level = target.getWorld();
        final net.minecraft.util.math.BlockPos origin = target.getPos();
        int face = level.getBlockState(origin).getValue(com.nstut.machinometry.api.ProbeBlock.FACING).ordinal();
        return new MountEditor(panel, origin.getX(), origin.getY(), origin.getZ(), face, new MountEditor.Actions() {
            @Override public boolean bind(int x, int y, int z, int side) {
                net.minecraft.util.math.BlockPos pos = new net.minecraft.util.math.BlockPos(x, y, z);
                return level.isBlockLoaded(pos) && level.isBlockModifiable(owner, pos)
                        && panel.bind(pos, net.minecraft.util.EnumFacing.values()[side]);
            }

            @Override public String preview(int x, int y, int z) {
                net.minecraft.util.math.BlockPos pos = new net.minecraft.util.math.BlockPos(x, y, z);
                return level.isBlockLoaded(pos) && level.isBlockModifiable(owner, pos)
                        ? level.getBlockState(pos).getBlock().getRegistryName().toString() : "—";
            }

            @Override public void direct() {
                panel.mount().load("");
                panel.mountChanged();
                target.markDirty();
            }
        });
    }
}
