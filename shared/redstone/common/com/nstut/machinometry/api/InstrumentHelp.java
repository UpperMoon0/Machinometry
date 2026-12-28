package com.nstut.machinometry.api;

import com.nstut.machinometry.core.InstrumentKind;
import com.nstut.machinometry.core.MeasurementFormatter;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.locale.Language;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;

/** Client-only. Paired translations opt a block in without duplicating native help. */
final class InstrumentHelp {
    private InstrumentHelp() {}

    static void append(ItemStack stack, List<Component> lines, boolean expanded, boolean fabric) {
        if (!(stack.getItem() instanceof BlockItem item)) return;
        var block = item.getBlock();
        var id = BuiltInRegistries.BLOCK.getKey(block);
        if (!id.getNamespace().startsWith("machinometry")) return;
        String prefix = "tooltip." + id.getNamespace() + "." + id.getPath();
        if (!Language.getInstance().has(prefix + ".scope") || !Language.getInstance().has(prefix + ".mount")) return;
        if (!expanded) {
            lines.add(Component.translatable("machinometry.help.expand",
                    Component.translatable("key.keyboard.left.shift").withStyle(ChatFormatting.AQUA))
                    .withStyle(ChatFormatting.GRAY));
            return;
        }
        lines.add(Component.translatable(prefix + ".mount").withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable(prefix + ".scope"));
        String unit = block instanceof ProbeBlock probe ? probe.instrument().unit() : "";
        if (id.getNamespace().equals("machinometry")) {
            for (var kind : InstrumentKind.values()) {
                if (kind.id().equals(id.getPath())) {
                    unit = fabric ? MeasurementFormatter.fabricUnit(kind) : MeasurementFormatter.unit(kind.unit());
                    break;
                }
            }
        }
        if (!unit.isEmpty()) lines.add(Component.translatable("machinometry.help.unit", unit));
        lines.add(Component.translatable("machinometry.help.configure",
                Minecraft.getInstance().options.keyUse.getTranslatedKeyMessage()).withStyle(ChatFormatting.GRAY));
    }
}
