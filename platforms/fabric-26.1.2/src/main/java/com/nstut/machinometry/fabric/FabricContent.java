package com.nstut.machinometry.fabric;

import com.nstut.machinometry.core.InstrumentKind;
import com.nstut.machinometry.api.ProbeTypes;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import team.reborn.energy.api.EnergyStorage;

final class FabricContent {
    static final InstrumentBlock ITEM_FLOW_METER = new InstrumentBlock(InstrumentKind.ITEM_FLOW);
    static final InstrumentBlock FLUID_FLOW_METER = new InstrumentBlock(InstrumentKind.FLUID_FLOW);
    static final InstrumentBlock ENERGY_FLOW_METER = new InstrumentBlock(InstrumentKind.ENERGY_FLOW);
    static final InstrumentBlock INVENTORY_GAUGE = new InstrumentBlock(InstrumentKind.INVENTORY_GAUGE);
    static final InstrumentBlock TANK_GAUGE = new InstrumentBlock(InstrumentKind.TANK_GAUGE);
    static final InstrumentBlock ENERGY_GAUGE = new InstrumentBlock(InstrumentKind.ENERGY_GAUGE);

    static BlockEntityType<FlowMeterBlockEntity> FLOW_METER_BLOCK_ENTITY;
    static BlockEntityType<GaugeBlockEntity> GAUGE_BLOCK_ENTITY;

    private FabricContent() {}

    static void register() {
        registerBlock(InstrumentKind.ITEM_FLOW, ITEM_FLOW_METER);
        registerBlock(InstrumentKind.FLUID_FLOW, FLUID_FLOW_METER);
        registerBlock(InstrumentKind.ENERGY_FLOW, ENERGY_FLOW_METER);
        registerBlock(InstrumentKind.INVENTORY_GAUGE, INVENTORY_GAUGE);
        registerBlock(InstrumentKind.TANK_GAUGE, TANK_GAUGE);
        registerBlock(InstrumentKind.ENERGY_GAUGE, ENERGY_GAUGE);

        Item configurator = Registry.register(BuiltInRegistries.ITEM, id("gauge_configurator"),
                new com.nstut.machinometry.core.GaugeConfigurator(new Item.Properties().stacksTo(1).setId(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ITEM, id("gauge_configurator")))));
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, id("instruments"),
                FabricCreativeModeTab.builder()
                        .title(Component.translatable("itemGroup.machinometry"))
                        .icon(() -> new ItemStack(ITEM_FLOW_METER))
                        .displayItems((parameters, output) -> {
                            output.accept(configurator);
                            ProbeTypes.populateTab(output,
                                ITEM_FLOW_METER, FLUID_FLOW_METER, ENERGY_FLOW_METER,
                                INVENTORY_GAUGE, TANK_GAUGE, ENERGY_GAUGE);
                        })
                        .build());

        FLOW_METER_BLOCK_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id("flow_meter"),
                FabricBlockEntityTypeBuilder.create(FlowMeterBlockEntity::new,
                        ITEM_FLOW_METER, FLUID_FLOW_METER, ENERGY_FLOW_METER).build());
        GAUGE_BLOCK_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id("gauge"),
                FabricBlockEntityTypeBuilder.create(GaugeBlockEntity::new,
                        INVENTORY_GAUGE, TANK_GAUGE, ENERGY_GAUGE).build());

        com.nstut.machinometry.api.ProbeTypes.gauge = GAUGE_BLOCK_ENTITY;
        com.nstut.machinometry.api.ProbeTypes.flow = FLOW_METER_BLOCK_ENTITY;
        ItemStorage.SIDED.registerForBlockEntity((be, side) -> be.itemStorage(side), FLOW_METER_BLOCK_ENTITY);
        FluidStorage.SIDED.registerForBlockEntity((be, side) -> be.fluidStorage(side), FLOW_METER_BLOCK_ENTITY);
        EnergyStorage.SIDED.registerForBlockEntity((be, side) -> be.energyStorage(side), FLOW_METER_BLOCK_ENTITY);
    }

    static InstrumentKind kindOf(Block block) {
        if (block == ITEM_FLOW_METER) return InstrumentKind.ITEM_FLOW;
        if (block == FLUID_FLOW_METER) return InstrumentKind.FLUID_FLOW;
        if (block == ENERGY_FLOW_METER) return InstrumentKind.ENERGY_FLOW;
        if (block == INVENTORY_GAUGE) return InstrumentKind.INVENTORY_GAUGE;
        if (block == TANK_GAUGE) return InstrumentKind.TANK_GAUGE;
        if (block == ENERGY_GAUGE) return InstrumentKind.ENERGY_GAUGE;
        throw new IllegalStateException("Unknown Machinometry block: " + block);
    }

    static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MachinometryFabric.MOD_ID, path);
    }

    private static void registerBlock(InstrumentKind kind, Block block) {
        Registry.register(BuiltInRegistries.BLOCK, id(kind.id()), block);
        Registry.register(BuiltInRegistries.ITEM, id(kind.id()), new BlockItem(block, new Item.Properties().setId(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ITEM, id(kind.id()))).useBlockDescriptionPrefix()));
    }
}
