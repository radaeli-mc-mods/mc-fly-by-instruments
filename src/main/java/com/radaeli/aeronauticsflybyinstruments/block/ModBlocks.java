package com.radaeli.aeronauticsflybyinstruments.block;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import com.radaeli.aeronauticsflybyinstruments.item.LampModuleItem;
import com.radaeli.aeronauticsflybyinstruments.item.LampModule2x1Item;
import com.radaeli.aeronauticsflybyinstruments.item.BuzzerModuleItem;
import com.radaeli.aeronauticsflybyinstruments.item.ButtonModuleItem;
import com.radaeli.aeronauticsflybyinstruments.item.DialModuleItem;
import com.radaeli.aeronauticsflybyinstruments.item.FmsModuleItem;
import com.radaeli.aeronauticsflybyinstruments.item.FmsNavigatorItem;
import com.radaeli.aeronauticsflybyinstruments.item.SwitchModuleItem;
import com.radaeli.aeronauticsflybyinstruments.fms.FmsRegistries;
import dev.simulated_team.simulated.index.SimDataComponents;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.avionics.NetworkBridgeBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.attitude.AttitudeReferenceUnitBlock;
import com.radaeli.aeronauticsflybyinstruments.attitude.AttitudeReferenceUnitBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.sensor.RadarAltimeterBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.sensor.RadarAltimeterBlock;
import com.radaeli.aeronauticsflybyinstruments.sensor.TerrainScannerBlock;
import com.radaeli.aeronauticsflybyinstruments.sensor.AdvancedTerrainScannerBlock;
import com.radaeli.aeronauticsflybyinstruments.sensor.TerrainScannerBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsComputerBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.block.AvionicsComputerBlock;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.component.DataComponentType;
import com.radaeli.aeronauticsflybyinstruments.wire.AvionicsWireItem;
import com.radaeli.aeronauticsflybyinstruments.wire.WireConnectorBlock;
import com.radaeli.aeronauticsflybyinstruments.wire.WireNodeBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.wire.WireRouteInProgress;
import com.radaeli.aeronauticsflybyinstruments.wire.WireSupportBlock;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS =
            DeferredRegister.createBlocks(AeronauticsFlyByInstruments.MOD_ID);
    public static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(AeronauticsFlyByInstruments.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, AeronauticsFlyByInstruments.MOD_ID);
    public static final DeferredRegister.DataComponents DATA_COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, AeronauticsFlyByInstruments.MOD_ID);

    public static final DeferredBlock<ModularTableBaseBlock> MODULAR_TABLE_BASE =
            BLOCKS.register("modular_table_base", () -> new ModularTableBaseBlock(
                    BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).noOcclusion().dynamicShape()
                            .lightLevel(state -> state.getValue(ModularTableBaseBlock.LIGHT))));
    public static final DeferredItem<BlockItem> MODULAR_TABLE_BASE_ITEM =
            ITEMS.registerSimpleBlockItem(MODULAR_TABLE_BASE);
    /** The table dressed in blocks: rim and top take their own material (see CopycatModularTableBlock). */
    public static final DeferredBlock<CopycatModularTableBlock> COPYCAT_MODULAR_TABLE =
            BLOCKS.register("copycat_modular_table", () -> new CopycatModularTableBlock(
                    BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).noOcclusion().dynamicShape()
                            .lightLevel(state -> state.getValue(ModularTableBaseBlock.LIGHT))));
    public static final DeferredItem<BlockItem> COPYCAT_MODULAR_TABLE_ITEM =
            ITEMS.registerSimpleBlockItem(COPYCAT_MODULAR_TABLE);
    /** Structural mount of a table (and cantilever root of a joined panel); not a network device. */
    public static final DeferredBlock<TableHolderBlock> TABLE_HOLDER =
            BLOCKS.register("table_holder", () -> new TableHolderBlock(
                    BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).strength(2.0f).noOcclusion()));
    public static final DeferredItem<BlockItem> TABLE_HOLDER_ITEM = ITEMS.registerSimpleBlockItem(TABLE_HOLDER);
    public static final DeferredBlock<NetworkBridgeBlock> NETWORK_BRIDGE =
            BLOCKS.register("network_bridge", () -> new NetworkBridgeBlock(
                    BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).strength(2.0f).noOcclusion()));
    public static final DeferredItem<BlockItem> NETWORK_BRIDGE_ITEM =
            ITEMS.registerSimpleBlockItem(NETWORK_BRIDGE);
    public static final DeferredBlock<AvionicsComputerBlock> AVIONICS_COMPUTER =
            BLOCKS.register("avionics_computer", () -> new AvionicsComputerBlock(
                    BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).strength(2.0f)));
    public static final DeferredItem<BlockItem> AVIONICS_COMPUTER_ITEM = ITEMS.registerSimpleBlockItem(AVIONICS_COMPUTER);
    public static final DeferredBlock<RadarAltimeterBlock> RADAR_ALTIMETER =
            BLOCKS.register("radar_altimeter", () -> new RadarAltimeterBlock(
                    BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).strength(2.0f).noOcclusion()));
    public static final DeferredItem<BlockItem> RADAR_ALTIMETER_ITEM =
            ITEMS.registerSimpleBlockItem(RADAR_ALTIMETER);
    public static final DeferredBlock<TerrainScannerBlock> TERRAIN_SCANNER =
            BLOCKS.register("terrain_scanner", () -> new TerrainScannerBlock(
                    BlockBehaviour.Properties.ofFullCopy(Blocks.OBSERVER).strength(2.0f).noOcclusion()));
    public static final DeferredItem<BlockItem> TERRAIN_SCANNER_ITEM = ITEMS.registerSimpleBlockItem(TERRAIN_SCANNER);
    public static final DeferredBlock<AdvancedTerrainScannerBlock> TERRAIN_SCANNER_ADVANCED =
            BLOCKS.register("terrain_scanner_advanced", () -> new AdvancedTerrainScannerBlock(
                    BlockBehaviour.Properties.ofFullCopy(Blocks.OBSERVER).strength(2.0f).noOcclusion()));
    public static final DeferredItem<BlockItem> TERRAIN_SCANNER_ADVANCED_ITEM =
            ITEMS.registerSimpleBlockItem(TERRAIN_SCANNER_ADVANCED);
    public static final DeferredBlock<AttitudeReferenceUnitBlock> ATTITUDE_REFERENCE_UNIT =
            BLOCKS.register("attitude_reference_unit", () -> new AttitudeReferenceUnitBlock(
                    BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).strength(2.0f).noOcclusion()));
    public static final DeferredItem<BlockItem> ATTITUDE_REFERENCE_UNIT_ITEM =
            ITEMS.registerSimpleBlockItem(ATTITUDE_REFERENCE_UNIT);
    public static final DeferredItem<LampModuleItem> LAMP_MODULE =
            ITEMS.register("lamp_module", () -> new LampModuleItem(new Item.Properties()));
    public static final DeferredItem<LampModule2x1Item> LAMP_MODULE_2X1 =
            ITEMS.register("lamp_module_2x1", () -> new LampModule2x1Item(new Item.Properties()));
    public static final DeferredItem<BuzzerModuleItem> BUZZER_MODULE =
            ITEMS.register("buzzer_module", () -> new BuzzerModuleItem(new Item.Properties()));
    public static final DeferredItem<com.radaeli.aeronauticsflybyinstruments.item.AuralWarningModuleItem>
            AURAL_WARNING_MODULE = ITEMS.register("aural_warning_module",
            () -> new com.radaeli.aeronauticsflybyinstruments.item.AuralWarningModuleItem(new Item.Properties()));
    public static final DeferredItem<FmsModuleItem> FMS_MODULE =
            ITEMS.register("fms_module", () -> new FmsModuleItem(new Item.Properties()));
    public static final DeferredItem<com.radaeli.aeronauticsflybyinstruments.item.AttitudeIndicatorModuleItem>
            ATTITUDE_INDICATOR_MODULE = ITEMS.register("attitude_indicator_module",
            () -> new com.radaeli.aeronauticsflybyinstruments.item.AttitudeIndicatorModuleItem(new Item.Properties()));
    public static final DeferredItem<com.radaeli.aeronauticsflybyinstruments.item.AttitudeIndicatorModuleItem>
            ATTITUDE_INDICATOR_3X3_MODULE = ITEMS.register("attitude_indicator_3x3_module",
            () -> new com.radaeli.aeronauticsflybyinstruments.item.AttitudeIndicatorModuleItem(new Item.Properties(),
                    com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates.ATTITUDE_INDICATOR_3X3));
    public static final DeferredItem<com.radaeli.aeronauticsflybyinstruments.item.NavDisplayModuleItem>
            NAVIGATION_DISPLAY_MODULE = ITEMS.register("navigation_display_module",
            () -> new com.radaeli.aeronauticsflybyinstruments.item.NavDisplayModuleItem(new Item.Properties()));
    public static final DeferredItem<com.radaeli.aeronauticsflybyinstruments.item.NavDisplayModuleItem>
            NAVIGATION_DISPLAY_3X3_MODULE = ITEMS.register("navigation_display_3x3_module",
            () -> new com.radaeli.aeronauticsflybyinstruments.item.NavDisplayModuleItem(new Item.Properties(),
                    com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates.NAVIGATION_DISPLAY_3X3));
    public static final DeferredItem<com.radaeli.aeronauticsflybyinstruments.item.AltitudeModuleItem>
            ALTIMETER_MODULE = ITEMS.register("altimeter_module",
            () -> new com.radaeli.aeronauticsflybyinstruments.item.AltitudeModuleItem(new Item.Properties(),
                    com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates.ALTIMETER));
    public static final DeferredItem<com.radaeli.aeronauticsflybyinstruments.item.AltitudeModuleItem>
            VERTICAL_SPEED_INDICATOR_MODULE = ITEMS.register("vertical_speed_indicator_module",
            () -> new com.radaeli.aeronauticsflybyinstruments.item.AltitudeModuleItem(new Item.Properties(),
                    com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates.VERTICAL_SPEED_INDICATOR));
    public static final DeferredItem<com.radaeli.aeronauticsflybyinstruments.item.AltitudeModuleItem>
            ALTIMETER_2X2_MODULE = ITEMS.register("altimeter_2x2_module",
            () -> new com.radaeli.aeronauticsflybyinstruments.item.AltitudeModuleItem(new Item.Properties(),
                    com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates.ALTIMETER_2X2));
    public static final DeferredItem<com.radaeli.aeronauticsflybyinstruments.item.AltitudeModuleItem>
            VERTICAL_SPEED_INDICATOR_2X2_MODULE = ITEMS.register("vertical_speed_indicator_2x2_module",
            () -> new com.radaeli.aeronauticsflybyinstruments.item.AltitudeModuleItem(new Item.Properties(),
                    com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates.VERTICAL_SPEED_INDICATOR_2X2));
    public static final DeferredItem<com.radaeli.aeronauticsflybyinstruments.item.TurnCoordinatorModuleItem>
            TURN_COORDINATOR_MODULE = ITEMS.register("turn_coordinator_module",
            () -> new com.radaeli.aeronauticsflybyinstruments.item.TurnCoordinatorModuleItem(new Item.Properties(),
                    com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates.TURN_COORDINATOR));
    public static final DeferredItem<com.radaeli.aeronauticsflybyinstruments.item.TurnCoordinatorModuleItem>
            TURN_COORDINATOR_2X2_MODULE = ITEMS.register("turn_coordinator_2x2_module",
            () -> new com.radaeli.aeronauticsflybyinstruments.item.TurnCoordinatorModuleItem(new Item.Properties(),
                    com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates.TURN_COORDINATOR_2X2));
    public static final DeferredItem<SwitchModuleItem> SWITCH_MODULE =
            ITEMS.register("switch_module", () -> new SwitchModuleItem(new Item.Properties()));
    public static final DeferredItem<ButtonModuleItem> BUTTON_MODULE =
            ITEMS.register("button_module", () -> new ButtonModuleItem(new Item.Properties()));
    public static final DeferredItem<DialModuleItem> DIAL_MODULE =
            ITEMS.register("dial_module", () -> new DialModuleItem(new Item.Properties()));
    public static final DeferredItem<com.radaeli.aeronauticsflybyinstruments.item.GaugeModuleItem> GAUGE_MODULE =
            ITEMS.register("gauge_module", () -> new com.radaeli.aeronauticsflybyinstruments.item.GaugeModuleItem(
                    new Item.Properties()));
    public static final DeferredItem<com.radaeli.aeronauticsflybyinstruments.item.EicasTileModuleItem>
            EICAS_SCREEN_TILE_MODULE = ITEMS.register("eicas_screen_tile",
            () -> new com.radaeli.aeronauticsflybyinstruments.item.EicasTileModuleItem(new Item.Properties()));
    public static final DeferredBlock<com.radaeli.aeronauticsflybyinstruments.systems.SystemProbeBlock> SYSTEM_PROBE =
            BLOCKS.register("system_probe", () -> new com.radaeli.aeronauticsflybyinstruments.systems.SystemProbeBlock(
                    BlockBehaviour.Properties.ofFullCopy(Blocks.COPPER_BLOCK).strength(1.5f).noOcclusion()));
    public static final DeferredItem<BlockItem> SYSTEM_PROBE_ITEM = ITEMS.registerSimpleBlockItem(SYSTEM_PROBE);
    public static final DeferredBlock<com.radaeli.aeronauticsflybyinstruments.io.IoPortBlock> IO_PORT =
            BLOCKS.register("io_port", () -> new com.radaeli.aeronauticsflybyinstruments.io.IoPortBlock(
                    BlockBehaviour.Properties.ofFullCopy(Blocks.COPPER_BLOCK).strength(1.0f).noOcclusion()));
    public static final DeferredItem<BlockItem> IO_PORT_ITEM = ITEMS.registerSimpleBlockItem(IO_PORT);
    public static final DeferredBlock<com.radaeli.aeronauticsflybyinstruments.io.IoManagerBlock> IO_MANAGER =
            BLOCKS.register("io_manager", () -> new com.radaeli.aeronauticsflybyinstruments.io.IoManagerBlock(
                    BlockBehaviour.Properties.ofFullCopy(Blocks.COPPER_BLOCK).strength(2.0f)));
    public static final DeferredItem<BlockItem> IO_MANAGER_ITEM = ITEMS.registerSimpleBlockItem(IO_MANAGER);
    public static final DeferredItem<FmsNavigatorItem> FMS_NAVIGATOR = ITEMS.register("fms_navigator",
            () -> new FmsNavigatorItem(new Item.Properties()
                    .component(SimDataComponents.TARGET, FmsRegistries.NAVIGATOR_TARGET)));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ModularTableBlockEntity>> MODULAR_TABLE_ENTITY =
            BLOCK_ENTITIES.register("modular_table", () -> BlockEntityType.Builder.of(
                    ModularTableBlockEntity::new, MODULAR_TABLE_BASE.get(), COPYCAT_MODULAR_TABLE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<NetworkBridgeBlockEntity>> NETWORK_BRIDGE_ENTITY =
            BLOCK_ENTITIES.register("network_bridge", () -> BlockEntityType.Builder.of(
                    NetworkBridgeBlockEntity::new, NETWORK_BRIDGE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AvionicsComputerBlockEntity>> AVIONICS_COMPUTER_ENTITY =
            BLOCK_ENTITIES.register("avionics_computer", () -> BlockEntityType.Builder.of(
                    AvionicsComputerBlockEntity::new, AVIONICS_COMPUTER.get()).build(null));
    // Avionics Wire: physical wires between brass connectors, resting on industrial iron supports.
    public static final DeferredBlock<WireConnectorBlock> WIRE_CONNECTOR =
            BLOCKS.register("wire_connector", () -> new WireConnectorBlock(
                    BlockBehaviour.Properties.ofFullCopy(Blocks.CHAIN).sound(SoundType.COPPER).strength(0.8f)
                            .noOcclusion()));
    public static final DeferredItem<BlockItem> WIRE_CONNECTOR_ITEM = ITEMS.registerSimpleBlockItem(WIRE_CONNECTOR);
    public static final DeferredBlock<WireSupportBlock> WIRE_SUPPORT =
            BLOCKS.register("wire_support", () -> new WireSupportBlock(
                    BlockBehaviour.Properties.ofFullCopy(Blocks.CHAIN).sound(SoundType.NETHERITE_BLOCK).strength(0.8f)
                            .noOcclusion()));
    public static final DeferredItem<BlockItem> WIRE_SUPPORT_ITEM = ITEMS.registerSimpleBlockItem(WIRE_SUPPORT);
    public static final DeferredItem<AvionicsWireItem> AVIONICS_WIRE =
            ITEMS.register("avionics_wire", () -> new AvionicsWireItem(new Item.Properties()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WireNodeBlockEntity>> WIRE_NODE_ENTITY =
            BLOCK_ENTITIES.register("wire_node", () -> BlockEntityType.Builder.of(
                    WireNodeBlockEntity::new, WIRE_CONNECTOR.get(), WIRE_SUPPORT.get()).build(null));
    /** The flows of an I/O Manager that was picked up. Absent on an empty one. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<com.radaeli.aeronauticsflybyinstruments.io.flow.FlowCargo>> FLOWS =
            DATA_COMPONENTS.registerComponentType("flows", builder -> builder
                    .persistent(com.radaeli.aeronauticsflybyinstruments.io.flow.FlowCargo.CODEC)
                    .networkSynchronized(com.radaeli.aeronauticsflybyinstruments.io.flow.FlowCargo.STREAM_CODEC).cacheEncoding());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<WireRouteInProgress>> WIRE_ROUTE =
            DATA_COMPONENTS.registerComponentType("wire_route", builder -> builder
                    .persistent(WireRouteInProgress.CODEC).networkSynchronized(WireRouteInProgress.STREAM_CODEC));
    /**
     * The layout of an EICAS screen carried by the tile item that was its master when it was picked up (a tile
     * placed as the anchor of a screen without data applies it). Absent on plain tiles.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<net.minecraft.nbt.CompoundTag>> EICAS_LAYOUT =
            DATA_COMPONENTS.registerComponentType("eicas_layout", builder -> builder
                    .persistent(net.minecraft.nbt.CompoundTag.CODEC)
                    .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.COMPOUND_TAG));
    /**
     * Visual variant of a module item (see ModuleVariants). Absent on the default look, so plain stacks keep
     * stacking; removed modules carry it back to the player and installing reads it.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> MODULE_VARIANT =
            DATA_COMPONENTS.registerComponentType("module_variant", builder -> builder
                    .persistent(com.mojang.serialization.Codec.STRING)
                    .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8));
    /** Worlds saved with the old GPWS Computer (renamed 2026-10-28) load it as the Avionics Computer. */
    public static void registerAliases() {
        var old = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(AeronauticsFlyByInstruments.MOD_ID,
                "gpws_computer");
        var current = AVIONICS_COMPUTER.getId();
        BLOCKS.addAlias(old, current);
        ITEMS.addAlias(old, current);
        BLOCK_ENTITIES.addAlias(old, current);
    }
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RadarAltimeterBlockEntity>> RADAR_ALTIMETER_ENTITY =
            BLOCK_ENTITIES.register("radar_altimeter", () -> BlockEntityType.Builder.of(
                    RadarAltimeterBlockEntity::new, RADAR_ALTIMETER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AttitudeReferenceUnitBlockEntity>> ATTITUDE_REFERENCE_UNIT_ENTITY =
            BLOCK_ENTITIES.register("attitude_reference_unit", () -> BlockEntityType.Builder.of(
                    AttitudeReferenceUnitBlockEntity::new, ATTITUDE_REFERENCE_UNIT.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TerrainScannerBlockEntity>> TERRAIN_SCANNER_ENTITY =
            BLOCK_ENTITIES.register("terrain_scanner", () -> BlockEntityType.Builder.of(
                    TerrainScannerBlockEntity::new, TERRAIN_SCANNER.get(), TERRAIN_SCANNER_ADVANCED.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.radaeli.aeronauticsflybyinstruments.systems.SystemProbeBlockEntity>> SYSTEM_PROBE_ENTITY =
            BLOCK_ENTITIES.register("system_probe", () -> BlockEntityType.Builder.of(
                    com.radaeli.aeronauticsflybyinstruments.systems.SystemProbeBlockEntity::new, SYSTEM_PROBE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.radaeli.aeronauticsflybyinstruments.io.IoPortBlockEntity>> IO_PORT_ENTITY =
            BLOCK_ENTITIES.register("io_port", () -> BlockEntityType.Builder.of(
                    com.radaeli.aeronauticsflybyinstruments.io.IoPortBlockEntity::new, IO_PORT.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.radaeli.aeronauticsflybyinstruments.io.IoManagerBlockEntity>> IO_MANAGER_ENTITY =
            BLOCK_ENTITIES.register("io_manager", () -> BlockEntityType.Builder.of(
                    com.radaeli.aeronauticsflybyinstruments.io.IoManagerBlockEntity::new, IO_MANAGER.get()).build(null));

    private ModBlocks() {}
}
