package com.radaeli.aeronauticsflybyinstruments.panel;

import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import com.radaeli.aeronauticsflybyinstruments.sound.CalloutSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** Aural Warning Module settings: defaults, NBT round trip, saves without them and the Minimums dial. */
class AuralWarningDataTest {
    private static final HolderLookup.Provider REGISTRIES = HolderLookup.Provider.create(Stream.empty());

    private static ModularTableBlockEntity table() {
        return new ModularTableBlockEntity(BlockPos.ZERO, ModBlocks.MODULAR_TABLE_BASE.get().defaultBlockState());
    }

    @Test
    void defaultsFollowThePlan() {
        var data = new AuralWarningData();
        assertEquals(100, data.volume());
        assertEquals(AuralWarningData.DEFAULT_RANGE, data.range());
        assertEquals(Set.of(50, 40, 30, 20, 10), data.marks());
        assertEquals(0, data.minimums());
        assertFalse(data.minimumsFromDial());
        assertTrue(data.gpws());
        assertTrue(data.bankAngle());
        assertTrue(data.systemsChime());
        assertEquals(CalloutSettings.DEFAULTS, data.settings(0));
    }

    @Test
    void everySettingSurvivesASave() {
        var data = new AuralWarningData();
        data.setVolume(40);
        data.setRange(48);
        data.setMark(100, true);
        data.setMark(30, false);
        data.setMinimums(25);
        data.setMinimumsFromDial(true);
        data.setGpws(false);
        data.setBankAngle(false);
        data.setSystemsChime(false);
        var restored = AuralWarningData.load(data.save());
        assertEquals(data, restored);
        assertEquals(Set.of(100, 50, 40, 20, 10), restored.marks());
    }

    @Test
    void missingOrBadValuesReadAsDefaults() {
        assertEquals(new AuralWarningData(), AuralWarningData.load(new CompoundTag()));
        var tag = new CompoundTag();
        tag.putInt("Volume", 400);
        tag.putInt("Range", 1);
        tag.putIntArray("Marks", new int[] {50, 7, 5});
        tag.putInt("Minimums", -3);
        var data = AuralWarningData.load(tag);
        assertEquals(100, data.volume());
        assertEquals(AuralWarningData.MIN_RANGE, data.range());
        assertEquals(Set.of(50, 5), data.marks());
        assertEquals(0, data.minimums());
        assertTrue(data.gpws(), "Absent groups keep their default");
        assertFalse(data.setMark(7, true));
    }

    @Test
    void theTableSavesTheModuleWithItsSettings() {
        var original = table();
        assertTrue(original.placeAuralWarning(1, 2));
        assertTrue(original.changeAuralWarning(1, 2, data -> {
            data.setMinimums(30);
            data.setMark(5, true);
            return true;
        }));
        var saved = original.saveWithoutMetadata(REGISTRIES);
        var entry = saved.getList("Modules", Tag.TAG_COMPOUND).getCompound(0);
        assertEquals(ModularTableBlockEntity.AURAL_WARNING, entry.getString("Type"));
        assertTrue(entry.contains("AuralData", Tag.TAG_COMPOUND));

        var restored = table();
        restored.loadCustomOnly(saved, REGISTRIES);
        var data = restored.auralWarningAt(1, 2).orElseThrow();
        assertEquals(30, data.minimums());
        assertTrue(data.mark(5));
        assertEquals(original.auralWarningAt(1, 2).orElseThrow(), data);
    }

    @Test
    void aModuleSavedWithoutSettingsLoadsTheDefaults() {
        var original = table();
        assertTrue(original.placeAuralWarning(0, 0));
        var saved = original.saveWithoutMetadata(REGISTRIES);
        saved.getList("Modules", Tag.TAG_COMPOUND).getCompound(0).remove("AuralData");
        var restored = table();
        restored.loadCustomOnly(saved, REGISTRIES);
        assertEquals(new AuralWarningData(), restored.auralWarningAt(0, 0).orElseThrow());
    }

    @Test
    void removingTheModuleForgetsItsSettingsAndItDropsItsItem() {
        var table = table();
        assertTrue(table.placeAuralWarning(0, 0));
        table.changeAuralWarning(0, 0, data -> {
            data.setVolume(10);
            return true;
        });
        var stack = table.removeModuleStack(0, 0);
        assertEquals(ModBlocks.AURAL_WARNING_MODULE.get(), stack.getItem());
        assertTrue(table.auralWarningAt(0, 0).isEmpty());
        assertTrue(table.placeAuralWarning(0, 0));
        assertEquals(100, table.auralWarningAt(0, 0).orElseThrow().volume());
    }

    @Test
    void minimumsFollowAMinimumsDialOnThePanel() {
        var table = table();
        assertTrue(table.placeAuralWarning(0, 0));
        assertTrue(table.placeDial(1, 0));
        var data = table.auralWarningAt(0, 0).orElseThrow();
        data.setMinimums(40);
        data.setMinimumsFromDial(true);
        assertEquals(40, table.effectiveMinimums(data), "No Minimums dial yet: the typed height stands");

        var dial = new PanelInputData();
        dial.setDialAction(PanelInputData.DialAction.MINIMUMS);
        assertTrue(table.configureInputModule(1, 0, dial));
        assertTrue(table.stepDialModule(1, 0, 1));
        assertTrue(table.stepDialModule(1, 0, 1));
        assertEquals(10, table.effectiveMinimums(data));
        assertEquals(15, table.inputDataAt(1, 0).orElseThrow().effectiveDialSteps());

        data.setMinimumsFromDial(false);
        assertEquals(40, table.effectiveMinimums(data));
    }
}
