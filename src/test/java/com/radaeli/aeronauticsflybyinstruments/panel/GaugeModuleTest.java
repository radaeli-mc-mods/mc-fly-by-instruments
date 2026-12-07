package com.radaeli.aeronauticsflybyinstruments.panel;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import com.radaeli.aeronauticsflybyinstruments.block.ModularTableBaseBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** Gauge Module on the table: footprint, rotation, source, save, client sync and assets. */
class GaugeModuleTest {
    private static final HolderLookup.Provider REGISTRIES = HolderLookup.Provider.create(Stream.empty());
    private static final String ROOT = "/assets/aeronautics_fly_by_instruments/";

    private static ModularTableBlockEntity table(Direction facing) {
        return new ModularTableBlockEntity(BlockPos.ZERO, ModBlocks.MODULAR_TABLE_BASE.get().defaultBlockState()
                .setValue(ModularTableBaseBlock.FACING, facing));
    }

    @Test
    void itIsATwoByOneThatTurnsAlongTheRows() {
        assertTrue(ModuleRotation.TYPES.contains("gauge"));
        assertEquals(new ModuleRotation.Size(2, 1), ModuleRotation.baseSize("gauge"));
        assertEquals(new ModuleRotation.Size(1, 2), ModuleRotation.footprint("gauge", 1));
        assertEquals(1, ModuleRotation.implied("gauge", 1, 2));
        assertEquals(0, ModuleRotation.implied("gauge", 2, 1));
    }

    @Test
    void mountsAtEveryOriginAndTurnOnTablesFacingAnyWay() {
        for (Direction facing : Direction.values()) for (int rotation = 0; rotation < 4; rotation++) {
            var size = ModuleRotation.footprint("gauge", rotation);
            for (int row = 0; row < 3; row++) for (int column = 0; column < 3; column++) {
                var table = table(facing);
                if (column + size.width() > 3 || row + size.height() > 3) continue;
                assertTrue(table.placeRotated("gauge", column, row, rotation, null, Direction.NORTH),
                        facing + " r" + rotation + " @" + column + "," + row);
                var placed = table.grid().modules().getFirst();
                assertEquals(rotation, placed.rotation());
                assertEquals(size.width(), placed.width());
                for (int y = row; y < row + size.height(); y++) for (int x = column; x < column + size.width(); x++) {
                    assertEquals("gauge", table.grid().at(x, y).orElseThrow().type());
                    assertTrue(table.gaugeSourceAt(x, y).isPresent());
                }
                assertTrue(ItemStack.isSameItem(new ItemStack(ModBlocks.GAUGE_MODULE.get()),
                        table.moduleStack(table.grid().modules().getFirst())), "drops itself");
            }
        }
    }

    @Test
    void theSourceIsValidatedPersistedAndDiesWithTheModule() {
        var table = table(Direction.UP);
        assertTrue(table.placeGauge(0, 1, false));
        assertEquals("", table.gaugeSourceAt(1, 1).orElseThrow(), "auto by default");
        assertTrue(table.setGaugeSource(1, 1, "probe:Left tank"));
        assertFalse(table.setGaugeSource(0, 1, "probe:"));
        assertFalse(table.setGaugeSource(2, 2, "probe:Fuel"), "no gauge there");
        for (var data : new CompoundTag[]{table.saveWithoutMetadata(REGISTRIES), table.getUpdateTag(REGISTRIES)}) {
            var restored = table(Direction.UP);
            restored.loadCustomOnly(data, REGISTRIES);
            assertEquals(table.grid().modules(), restored.grid().modules());
            assertEquals("probe:Left tank", restored.gaugeSourceAt(0, 1).orElseThrow());
        }
        assertTrue(table.removeModule(1, 1));
        assertTrue(table.placeGauge(0, 1, true));
        assertEquals("", table.gaugeSourceAt(0, 2).orElseThrow(), "a new gauge starts on auto");
    }

    @Test
    void clientsReadTheSyncedDisplay() {
        var table = table(Direction.NORTH);
        assertTrue(table.placeGauge(1, 0, true));
        CompoundTag update = table.getUpdateTag(REGISTRIES);
        var entry = new CompoundTag();
        entry.putInt("Column", 1);
        entry.putInt("Row", 0);
        entry.putString("Status", "ok");
        entry.putString("Kind", "fluid");
        entry.putString("Label", "Fuel");
        entry.putFloat("Ratio", 0.4f);
        entry.putInt("Severity", 2);
        var list = new ListTag();
        list.add(entry);
        update.put("GaugeDisplays", list);
        var client = table(Direction.NORTH);
        client.loadCustomOnly(update, REGISTRIES);
        var display = client.gaugeDisplayAt(1, 1);
        assertEquals(0.4f, display.ratio(), 1e-6);
        assertEquals(2, display.severity());
        assertEquals("Fuel", display.label());
        assertEquals("no_source", client.gaugeDisplayAt(0, 0).status());
    }

    @Test
    void savedGaugesWithAWrongFootprintAreIgnored() {
        var table = table(Direction.UP);
        assertTrue(table.placeGauge(0, 0, false));
        var data = table.saveWithoutMetadata(REGISTRIES);
        var modules = data.getList("Modules", Tag.TAG_COMPOUND);
        modules.getCompound(0).putInt("Height", 2);
        var restored = table(Direction.UP);
        restored.loadCustomOnly(data, REGISTRIES);
        assertTrue(restored.grid().modules().isEmpty());
    }

    @Test
    void theHousingIsATenByFourCubeCentredOnTheCell() throws Exception {
        JsonObject model;
        try (var input = getClass().getResourceAsStream(ROOT + "models/block/gauge_module_2x1.json")) {
            assertNotNull(input);
            model = JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
        }
        var elements = model.getAsJsonArray("elements");
        assertTrue(elements.size() >= 1 && elements.size() <= 8, "2x1 modules use up to 8 cubes");
        var cube = elements.get(0).getAsJsonObject();
        assertEquals("[3,0,6]", cube.get("from").toString());
        assertEquals("[13,2,10]", cube.get("to").toString());
        assertEquals("aeronautics_fly_by_instruments:block/gauge_module",
                model.getAsJsonObject("textures").get("0").getAsString());
        try (var input = getClass().getResourceAsStream(ROOT + "models/item/gauge_module.json")) {
            assertNotNull(input, "item model");
        }
        try (var input = getClass().getResourceAsStream(
                "/data/aeronautics_fly_by_instruments/recipe/gauge_module.json")) {
            assertNotNull(input, "recipe");
        }
    }
}
