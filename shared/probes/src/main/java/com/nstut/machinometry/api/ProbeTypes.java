package com.nstut.machinometry.api;

import java.util.Comparator;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Items;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;

public final class ProbeTypes {
    // Fabric mod initializers may register additional probes after this type is constructed.
    static final Set<Block> BLOCKS = ConcurrentHashMap.newKeySet();
    public static BlockEntityType<ProbeBlockEntity> type;
    public static BlockEntityType<? extends StorageGauge> gauge;
    public static BlockEntityType<? extends InlineMeter> flow;

    public static BlockEntityType<ProbeBlockEntity> create() {
        return type = PlatformTypes.create();
    }

    /** Resolve the live set at tab build time, after every add-on has registered its items. */
    public static void populateTab(CreativeModeTab.Output output, Block... foundation) {
        for (Block block : foundation) output.accept(block);
        BLOCKS.stream().filter(block -> !(block instanceof ProbeBlock probe) || probe.primaryMode())
                .map(Block::asItem).filter(item -> item != Items.AIR).distinct()
                .sorted(Comparator.comparing(item -> BuiltInRegistries.ITEM.getKey(item).toString()))
                .forEach(output::accept);
    }

    private ProbeTypes() {}
}
