package com.radaeli.aeronauticsflybyinstruments.panel;

import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import com.radaeli.aeronauticsflybyinstruments.block.ModularTableBaseBlock;
import com.radaeli.aeronauticsflybyinstruments.fms.FmsModuleData;
import com.radaeli.aeronauticsflybyinstruments.fms.FmsWaypoint;
import com.radaeli.aeronauticsflybyinstruments.integration.TablePeripheral;
import com.radaeli.aeronauticsflybyinstruments.item.FmsModuleItem;
import com.radaeli.aeronauticsflybyinstruments.network.ModuleVariantNetwork;
import com.radaeli.aeronauticsflybyinstruments.sensor.SensorOutputConfig;
import dan200.computercraft.api.lua.LuaException;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** The look of a module: saved with it, synced, changed in place and carried by the item. */
class ModuleVariantPersistenceTest {
    private static final HolderLookup.Provider REGISTRIES = HolderLookup.Provider.create(Stream.empty());

    private static ModularTableBlockEntity table() {
        return new ModularTableBlockEntity(BlockPos.ZERO, ModBlocks.MODULAR_TABLE_BASE.get().defaultBlockState());
    }

    private static ModularTableBlockEntity restore(CompoundTag data) {
        var restored = table();
        restored.loadCustomOnly(data, REGISTRIES);
        return restored;
    }

    private static CompoundTag firstEntry(CompoundTag data) {
        return data.getList("Modules", Tag.TAG_COMPOUND).getCompound(0);
    }

    // --- Module record and grid ------------------------------------------------------------------

    @Test
    void oldConstructorsMeanTheDefaultLook() {
        assertEquals("default", new PanelGrid.Module("lamp", 0, 0, 1, 1).variant());
        assertEquals("default", new PanelGrid.Module("lamp", 0, 0, 1, 1, "x", 1).variant());
        assertEquals("default", new PanelGrid.Module("lamp", 0, 0, 1, 1, "x", 1, "test", "gpws.any", 2, 100,
                Direction.NORTH, 0).variant());
        assertEquals("default", new PanelGrid.Module("lamp", 0, 0, 1, 1, "x", 1, "test", "gpws.any", 2, 100,
                Direction.NORTH, 0, null).variant());
    }

    @Test
    void theGridChangesTheVariantInPlaceAndOnlyToOnesTheTypeOffers() {
        var grid = new PanelGrid();
        assertTrue(grid.place(new PanelGrid.Module("buzzer", 1, 1, 1, 1, "c", 0.7, "gpws", "gpws.any", 3, 40,
                Direction.EAST, 2)));
        assertFalse(grid.setVariantAt(0, 0, "horn"), "No module there");
        assertFalse(grid.setVariantAt(1, 1, "jewel"), "The shape of the lamp");
        assertFalse(grid.setVariantAt(1, 1, null));
        assertTrue(grid.setVariantAt(1, 1, "horn"));
        var module = grid.at(1, 1).orElseThrow();
        assertEquals("horn", module.variant());
        assertEquals(new PanelGrid.Module("buzzer", 1, 1, 1, 1, "c", 0.7, "gpws", "gpws.any", 3, 40, Direction.EAST, 2,
                "horn"), module);
        // Later changes of the module keep the look.
        assertTrue(grid.setBuzzerVolumeAt(1, 1, 80));
        assertTrue(grid.configureAlertAt(1, 1, "gpws", "gpws.terrain", 2));
        assertEquals("horn", grid.at(1, 1).orElseThrow().variant());
    }

    // --- Block entity: save, sync, in-place change -------------------------------------------------

    @Test
    void theVariantIsSavedAndSyncedAndOnlyWhenItIsNotTheDefault() {
        var original = table();
        assertTrue(original.placeLamp(0, 0));
        assertTrue(original.placeBuzzer(1, 0));
        assertTrue(original.setModuleVariant(1, 0, "horn"));
        for (var data : new CompoundTag[]{original.saveWithoutMetadata(REGISTRIES), original.getUpdateTag(REGISTRIES)}) {
            var entries = data.getList("Modules", Tag.TAG_COMPOUND);
            for (int i = 0; i < entries.size(); i++) {
                var entry = entries.getCompound(i);
                assertEquals(entry.getString("Type").equals("buzzer"), entry.contains("Variant"),
                        "Written only when not default: " + entry.getString("Type"));
            }
            var restored = restore(data);
            assertEquals(original.grid().modules(), restored.grid().modules());
            assertEquals("horn", restored.grid().at(1, 0).orElseThrow().variant());
            assertEquals("default", restored.grid().at(0, 0).orElseThrow().variant());
        }
        original.setModuleVariant(1, 0, "default");
        for (var entry : original.saveWithoutMetadata(REGISTRIES).getList("Modules", Tag.TAG_COMPOUND)) {
            assertFalse(((CompoundTag) entry).contains("Variant"));
        }
    }

    @Test
    void savesFromBeforeVariantsLoadAsTheDefault() {
        var original = table();
        assertTrue(original.placeLamp(0, 0));
        var data = original.saveWithoutMetadata(REGISTRIES);
        assertFalse(firstEntry(data).contains("Variant"), "A default module has never written it");
        var restored = restore(data);
        assertEquals("default", restored.grid().at(0, 0).orElseThrow().variant());
        assertEquals(original.grid().modules(), restored.grid().modules());
    }

    @Test
    void aVariantTheTypeDoesNotOfferLoadsAsTheDefault() {
        var original = table();
        assertTrue(original.placeLamp(0, 0));
        assertTrue(original.setModuleVariant(0, 0, "jewel"));
        var data = original.saveWithoutMetadata(REGISTRIES);
        firstEntry(data).putString("Variant", "needle");
        assertEquals("default", restore(data).grid().at(0, 0).orElseThrow().variant());
        firstEntry(data).putString("Variant", "no_such_look");
        assertEquals("default", restore(data).grid().at(0, 0).orElseThrow().variant());
        firstEntry(data).putString("Variant", "jewel");
        assertEquals("jewel", restore(data).grid().at(0, 0).orElseThrow().variant());
    }

    @Test
    void anUnknownOrWrongVariantIsRefusedAndChangesNothing() {
        var table = table();
        assertTrue(table.placeSwitch(0, 0));
        assertFalse(table.setModuleVariant(1, 1, "brass"), "No module there");
        assertFalse(table.setModuleVariant(0, 0, "horn"));
        assertFalse(table.setModuleVariant(0, 0, null));
        assertFalse(table.setModuleVariant(0, 0, "bogus"));
        assertEquals("default", table.grid().at(0, 0).orElseThrow().variant());
        assertTrue(table.setModuleVariant(0, 0, "guarded"));
        assertTrue(table.setModuleVariant(0, 0, "guarded"), "Repeating a choice is fine");
        assertEquals("guarded", table.moduleVariantAt(0, 0).orElseThrow());
        assertTrue(table.moduleVariantAt(2, 2).isEmpty());
    }

    @Test
    void changingTheLookKeepsALampsIndicationAndLink() {
        var table = table();
        assertTrue(table.placeLamp(0, 0));
        assertTrue(table.setIndication(0, 0, LampIndication.REDSTONE_LINK));
        var pair = new SensorOutputConfig.FrequencyPair(new ItemStack(Items.REDSTONE), new ItemStack(Items.GOLD_INGOT));
        assertTrue(table.setLampLinkConfig(0, 0, pair, 7, LampIndication.Color.RED));
        var before = table.grid().at(0, 0).orElseThrow();
        assertTrue(table.setModuleVariant(0, 0, "brass"));
        assertTrue(table.setModuleVariant(0, 0, "jewel"));
        var after = table.grid().at(0, 0).orElseThrow();
        assertEquals(new PanelGrid.Module(before.type(), before.column(), before.row(), before.width(), before.height(),
                before.channel(), before.threshold(), before.outputSource(), before.alertChannel(),
                before.minimumSeverity(), before.buzzerVolume(), before.view(), before.rotation(), "jewel"), after);
        var link = table.lampLinkDataAt(0, 0);
        assertEquals(7, link.minPower());
        assertEquals(LampIndication.Color.RED, link.color());
        assertTrue(ItemStack.isSameItem(new ItemStack(Items.REDSTONE), link.frequencies().first()));
        assertEquals(LampIndication.REDSTONE_LINK, table.indication(after));
        // And the link still survives a save with the look.
        var restored = restore(table.saveWithoutMetadata(REGISTRIES));
        assertEquals(7, restored.lampLinkDataAt(0, 0).minPower());
        assertEquals("jewel", restored.grid().at(0, 0).orElseThrow().variant());
    }

    @Test
    void changingTheLookKeepsInputDataFmsWaypointsAttitudeSettingsAndGaugeSource() {
        var table = table();
        assertTrue(table.placeDial(0, 0));
        var dial = table.inputDataAt(0, 0).orElseThrow();
        dial.setDialSteps(6);
        dial.setDialValue(4);
        assertTrue(table.configureInputModule(0, 0, dial));
        assertTrue(table.setModuleVariant(0, 0, "chicken_head"));
        assertEquals(4, table.inputDataAt(0, 0).orElseThrow().dialValue());
        assertEquals(6, table.inputDataAt(0, 0).orElseThrow().dialSteps());

        var waypoints = new FmsModuleData();
        var waypoint = new FmsWaypoint(UUID.randomUUID(), "KSEA", "minecraft:overworld", 10, 70, -20);
        assertTrue(waypoints.add(waypoint));
        assertTrue(waypoints.select(waypoint.id()));
        assertTrue(table.placeFmsModule(1, 0, waypoints));
        // Any cell of the FMS footprint finds the module.
        assertTrue(table.setModuleVariant(2, 2, "brass"));
        var fms = table.fmsAt(1, 0).orElseThrow().data();
        assertEquals(1, fms.waypoints().size());
        assertEquals(waypoint.id(), fms.selectedWaypointId().orElseThrow());

        var attitude = table();
        assertTrue(attitude.placeSpanning(PanelCoordinates.ATTITUDE_INDICATOR, 0, 0, 2, 2, null));
        assertTrue(attitude.setAttitudeAltitudeTape(0, 0, false));
        assertTrue(attitude.setAttitudeDisplayMode(0, 0, AttitudeIndicatorData.DisplayMode.NIGHT));
        assertTrue(attitude.setModuleVariant(1, 1, "andesite"));
        var data = attitude.attitudeIndicatorAt(0, 0).orElseThrow();
        assertFalse(data.altitudeTape());
        assertEquals(AttitudeIndicatorData.DisplayMode.NIGHT, data.displayMode());

        var gauges = table();
        assertTrue(gauges.placeGauge(0, 0, false));
        assertTrue(gauges.setGaugeSource(0, 0, "speed:1,2,3"));
        assertTrue(gauges.setModuleVariant(1, 0, "needle"));
        assertEquals("speed:1,2,3", gauges.gaugeSourceAt(0, 0).orElseThrow());
        var restored = restore(gauges.saveWithoutMetadata(REGISTRIES));
        assertEquals("speed:1,2,3", restored.gaugeSourceAt(0, 0).orElseThrow());
        assertEquals("needle", restored.grid().at(0, 0).orElseThrow().variant());
        assertEquals("needle", restored.moduleVariantAt(1, 0).orElseThrow());
    }

    @Test
    void placingWithAVariantMountsItAndRotationAndFootprintAreKept() {
        var table = table();
        assertTrue(table.placeRotated("gauge", 0, 0, 1, null, Direction.NORTH, "needle"));
        var gauge = table.grid().at(0, 0).orElseThrow();
        assertEquals("needle", gauge.variant());
        assertEquals(1, gauge.rotation());
        assertEquals(1, gauge.width());
        assertEquals(2, gauge.height());
        // A look the type does not offer mounts the default instead of failing the placement.
        assertTrue(table.placeRotated("lamp", 1, 0, 0, null, Direction.NORTH, "needle"));
        assertEquals("default", table.grid().at(1, 0).orElseThrow().variant());
        assertTrue(table.placeRotated("fms", 2, 0, 0, new FmsModuleData(), Direction.NORTH, "brass"));
        assertEquals("brass", table.grid().at(2, 0).orElseThrow().variant());
        // The old entry points are the default look.
        assertTrue(table.placeRotated("buzzer", 1, 2, 0, null, Direction.NORTH));
        assertEquals("default", table.grid().at(1, 2).orElseThrow().variant());
    }

    // --- Item component ------------------------------------------------------------------------------

    @Test
    void aRemovedModuleCarriesItsLookInTheItemAndTheDefaultLeavesNoComponent() {
        var table = table();
        assertTrue(table.placeLamp(0, 0));
        assertTrue(table.placeLamp(1, 0));
        assertTrue(table.setModuleVariant(1, 0, "jewel"));
        var plain = table.removeModuleStack(0, 0);
        var jewel = table.removeModuleStack(1, 0);
        assertFalse(plain.has(ModBlocks.MODULE_VARIANT.get()), "A default stack stays plain");
        assertEquals("jewel", jewel.get(ModBlocks.MODULE_VARIANT.get()));
        assertEquals("jewel", ModuleVariantStacks.read(jewel));
        assertEquals("default", ModuleVariantStacks.read(plain));
        assertTrue(ItemStack.isSameItemSameComponents(plain, new ItemStack(ModBlocks.LAMP_MODULE.get())),
                "It still stacks with a freshly crafted lamp");
        assertFalse(ItemStack.isSameItemSameComponents(jewel, plain));
    }

    @Test
    void breakingTheTableDropsEveryModuleWithItsLook() {
        var table = table();
        assertTrue(table.placeFmsModule(0, 0, new FmsModuleData()));
        assertTrue(table.placeSwitch(2, 0));
        assertTrue(table.placeButton(2, 1));
        assertTrue(table.setModuleVariant(2, 0, "guarded"));
        assertTrue(table.setModuleVariant(1, 2, "andesite"));
        var drops = table.drainModuleStacks();
        assertEquals(3, drops.size());
        for (var stack : drops) {
            if (stack.is(ModBlocks.SWITCH_MODULE.get())) {
                assertEquals("guarded", stack.get(ModBlocks.MODULE_VARIANT.get()));
            } else if (stack.is(ModBlocks.FMS_MODULE.get())) {
                assertEquals("andesite", stack.get(ModBlocks.MODULE_VARIANT.get()));
                assertEquals(0, FmsModuleItem.load(stack).waypoints().size());
            } else {
                assertFalse(stack.has(ModBlocks.MODULE_VARIANT.get()), "The default button stays plain");
            }
        }
    }

    @Test
    void installingReadsTheVariantFromTheStackAndIgnoresOnesTheTypeDoesNotOffer() {
        var lamp = new ItemStack(ModBlocks.LAMP_MODULE.get());
        assertEquals("default", ModuleVariantStacks.read(lamp, "lamp"));
        lamp.set(ModBlocks.MODULE_VARIANT.get(), "jewel");
        assertEquals("jewel", ModuleVariantStacks.read(lamp, "lamp"));
        assertEquals("jewel", ModuleVariantStacks.read(lamp));
        lamp.set(ModBlocks.MODULE_VARIANT.get(), "needle");
        assertEquals("default", ModuleVariantStacks.read(lamp, "lamp"));
        assertEquals("default", ModuleVariantStacks.read(ItemStack.EMPTY));
        assertEquals("default", ModuleVariantStacks.read(new ItemStack(Items.STONE)));

        var stack = new ItemStack(ModBlocks.BUZZER_MODULE.get());
        ModuleVariantStacks.write(stack, "horn");
        assertEquals("horn", stack.get(ModBlocks.MODULE_VARIANT.get()));
        ModuleVariantStacks.write(stack, "default");
        assertFalse(stack.has(ModBlocks.MODULE_VARIANT.get()));
        ModuleVariantStacks.write(stack, "jewel");
        assertFalse(stack.has(ModBlocks.MODULE_VARIANT.get()), "Not a buzzer look");
        var stone = new ItemStack(Items.STONE);
        ModuleVariantStacks.write(stone, "brass");
        assertFalse(stone.has(ModBlocks.MODULE_VARIANT.get()), "Only module items wear a look");
    }

    @Test
    void theItemIsBuiltForEveryCatalogEntry() {
        for (String type : ModuleRotation.TYPES) {
            for (var variant : ModuleVariants.forType(type)) {
                var module = new PanelGrid.Module(type, 0, 0, 1, 1, "test", 0.5, "gpws", "gpws.any", 2, 100,
                        Direction.NORTH, 0, variant.id());
                var stack = ModularTableBaseBlock.itemStack(module);
                assertFalse(stack.isEmpty(), type);
                assertEquals(type, TableInteraction.moduleType(stack).orElseThrow());
                assertEquals(variant.id(), ModuleVariantStacks.read(stack, type), type + "/" + variant.id());
                assertEquals(!variant.isDefault(), stack.has(ModBlocks.MODULE_VARIANT.get()));
            }
        }
    }

    // --- Lua and network validation ----------------------------------------------------------------------

    @Test
    void luaSeesTheVariantOfEveryModuleAndSlot() throws LuaException {
        var table = table();
        assertTrue(table.placeBuzzer(0, 0));
        assertTrue(table.placeLamp(1, 0));
        assertTrue(table.setModuleVariant(0, 0, "brass"));
        var peripheral = new TablePeripheral(table);
        var modules = peripheral.getModules();
        assertEquals(2, modules.size());
        for (var module : modules) {
            assertEquals(module.get("type").equals("buzzer") ? "brass" : "default", module.get("variant"));
        }
        assertEquals("brass", peripheral.getSlot(1, 1).get("variant"));
        assertEquals("default", peripheral.getSlot(2, 1).get("variant"));
        assertFalse(peripheral.getSlot(3, 3).containsKey("variant"), "An empty cell has no look");
    }

    @Test
    void theServerChecksTheTokenTheCellAndTheVariantBeforeAcceptingARequest() {
        var table = table();
        assertTrue(table.placeSpanning(PanelCoordinates.ATTITUDE_INDICATOR, 0, 0, 2, 2, null));
        assertTrue(table.placeLamp(2, 2));
        UUID token = table.moduleToken(0, 0);
        assertEquals(token, table.moduleToken(1, 1), "Any cell of the module has its token");
        assertTrue(ModuleVariantNetwork.target(table, 1, 1, token, "brass").isPresent());
        assertTrue(ModuleVariantNetwork.target(table, 0, 0, token, "default").isPresent());
        assertTrue(ModuleVariantNetwork.target(table, 0, 0, UUID.randomUUID(), "brass").isEmpty(), "Wrong token");
        assertTrue(ModuleVariantNetwork.target(table, 0, 0, null, "brass").isEmpty());
        assertTrue(ModuleVariantNetwork.target(table, 2, 0, token, "brass").isEmpty(), "No module there");
        assertTrue(ModuleVariantNetwork.target(table, 0, 0, token, "industrial").isEmpty(), "Not offered");
        assertTrue(ModuleVariantNetwork.target(table, 0, 0, token, null).isEmpty());
        assertTrue(ModuleVariantNetwork.target(table, 3, 0, token, "brass").isEmpty(), "Outside the table");
        assertTrue(ModuleVariantNetwork.target(table, -1, 0, token, "brass").isEmpty());
        assertTrue(ModuleVariantNetwork.target(table, 2, 2, token, "jewel").isEmpty(), "The token is of another module");
        assertTrue(ModuleVariantNetwork.target(table, 2, 2, table.moduleToken(2, 2), "jewel").isPresent());
    }
}
