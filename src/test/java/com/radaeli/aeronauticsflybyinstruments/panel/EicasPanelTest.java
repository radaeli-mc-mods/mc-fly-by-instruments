package com.radaeli.aeronauticsflybyinstruments.panel;

import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import com.radaeli.aeronauticsflybyinstruments.block.ModularTableBaseBlock;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasWidgetType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** Fusion in the panel frame, the hand-over of layouts and what is saved and synced. */
class EicasPanelTest {
    @Test
    void onlyAFusionOfSeveralCellsIsFacedOnPlacement() {
        assertFalse(EicasPanel.spansSeveralCells(1, 1));
        assertTrue(EicasPanel.spansSeveralCells(2, 1));
        assertTrue(EicasPanel.spansSeveralCells(3, 2));
    }

    private static final HolderLookup.Provider REGISTRIES = HolderLookup.Provider.create(Stream.empty());
    private final Map<BlockPos, ModularTableBlockEntity> world = new HashMap<>();
    private TablePanel.Lookup original;

    @BeforeEach
    void useFakeWorld() {
        original = TablePanel.lookup;
        TablePanel.lookup = (from, pos) -> world.get(pos);
    }

    @AfterEach
    void restoreLookup() {
        TablePanel.lookup = original;
    }

    private ModularTableBlockEntity table(int x) {
        var pos = new BlockPos(x, 0, 0);
        var table = new ModularTableBlockEntity(pos, ModBlocks.MODULAR_TABLE_BASE.get().defaultBlockState()
                .setValue(ModularTableBaseBlock.FACING, Direction.UP));
        world.put(pos, table);
        return table;
    }

    private static boolean tile(ModularTableBlockEntity table, int column, int row) {
        return table.placeSpanning(PanelCoordinates.EICAS_TILE, column, row, 1, 1, null);
    }

    private static EicasScreenData stressLayout() {
        return new EicasScreenData(1, 3, List.of(new EicasScreenData.Page("A", List.of(
                EicasScreenData.Widget.of(EicasWidgetType.BAR, 0, 0, 1, 1)
                        .withSources(List.of("stress:1,2,3", "probe:Fuel"))))), 0, false,
                EicasScreenData.DisplayMode.AUTO);
    }

    @Test
    void tilesAcrossTwoTablesFuseIntoOneScreenMasteredByTheTopLeftOne() {
        var left = table(0);
        var right = table(1);
        assertTrue(tile(left, 2, 0));
        assertTrue(tile(right, 0, 0));
        var screens = EicasPanel.of(TablePanel.of(left));
        assertEquals(1, screens.size());
        var screen = screens.get(0);
        assertEquals(2, screen.width());
        assertSame(left, screen.owner());
        assertEquals(1, EicasPanel.mastered(TablePanel.of(left), left).size());
        assertTrue(EicasPanel.mastered(TablePanel.of(right), right).isEmpty());
        assertTrue(EicasPanel.screenAt(TablePanel.of(right), 3, 0).isPresent());
    }

    @Test
    void fusionIsRecomputedWhenATileChanges() {
        var left = table(0);
        assertTrue(tile(left, 0, 0));
        assertEquals(1, EicasPanel.of(TablePanel.of(left)).size());
        assertEquals(1, EicasPanel.of(TablePanel.of(left)).get(0).width());
        assertTrue(tile(left, 1, 0));
        assertEquals(2, EicasPanel.of(TablePanel.of(left)).get(0).width());
    }

    @Test
    void cacheKeyIsTheWorldVersionAndTheTileSignature() {
        var cache = new EicasPanel.Cache(4, 99L, List.of());
        assertTrue(cache.matches(4, 99L));
        assertFalse(cache.matches(5, 99L));
        assertFalse(cache.matches(4, 100L));
    }

    @Test
    void aNewMasterInheritsTheLayoutRebasedByTableOffsetAndTheOldOneKeepsItsOwn() {
        var left = table(0);
        var right = table(1);
        assertTrue(tile(right, 0, 0));
        EicasPanel.reflow(TablePanel.of(left));
        right.applyEicasEdit(0, 0, stressLayout());
        EicasPanel.reflow(TablePanel.of(left));

        // A tile placed to the left of the screen becomes its master, in another table.
        assertTrue(tile(left, 2, 0));
        EicasPanel.reflow(TablePanel.of(left));
        var screen = EicasPanel.of(TablePanel.of(left)).get(0);
        assertSame(left, screen.owner());
        var inherited = left.eicasDataAt(2, 0).orElseThrow();
        assertEquals(List.of("stress:2,2,3", "probe:Fuel"), inherited.pages().get(0).widgets().get(0).sources());
        assertNotEquals(3, inherited.revision(), "a new lineage does not reuse the revision a client may hold");
        assertTrue(right.eicasDataAt(0, 0).isPresent(), "the old master keeps its data, dormant");
    }

    @Test
    void breakingTheMasterTakesTheLayoutWithTheItem() {
        var left = table(0);
        assertTrue(tile(left, 0, 0));
        assertTrue(tile(left, 1, 0));
        EicasPanel.reflow(TablePanel.of(left));
        left.applyEicasEdit(0, 0, stressLayout());
        var stack = left.removeModuleStack(0, 0);
        assertNotNull(stack.get(ModBlocks.EICAS_LAYOUT.get()));
        EicasPanel.reflow(TablePanel.of(left));
        assertEquals(1, EicasPanel.of(TablePanel.of(left)).size());
        assertTrue(left.eicasDataAt(1, 0).isEmpty());
    }

    @Test
    void aMasterThatStopsBeingOneKeepsItsDormantLayout() {
        var left = table(0);
        assertTrue(tile(left, 0, 0));
        assertTrue(tile(left, 1, 0));
        EicasPanel.reflow(TablePanel.of(left));
        left.applyEicasEdit(1, 0, stressLayout());
        // (1,0) is not the master of the fused pair, yet its data stays.
        assertTrue(left.eicasData(ModularTableBlockEntity.cellKey(1, 0)) != null);
        assertEquals(1, EicasPanel.of(TablePanel.of(left)).size());
    }

    @Test
    void theDiskSaveCarriesTheLayoutAndTheUpdateTagOnlyItsRevision() {
        var original = table(0);
        assertTrue(tile(original, 0, 0));
        EicasPanel.reflow(TablePanel.of(original));
        var stored = original.applyEicasEdit(0, 0, stressLayout());

        var disk = original.saveWithoutMetadata(REGISTRIES);
        var entry = disk.getList("EicasScreens", 10).getCompound(0);
        assertTrue(entry.contains("Data"));
        var restored = table(0);
        restored.loadCustomOnly(disk, REGISTRIES);
        assertEquals(stored.revision(), restored.eicasRevision(0, 0));
        assertTrue(restored.eicasDataAt(0, 0).isPresent());

        CompoundTag sync = original.getUpdateTag(REGISTRIES);
        var syncEntry = sync.getList("EicasScreens", 10).getCompound(0);
        assertFalse(syncEntry.contains("Data"), "the layout does not travel in the table's update tag");
        assertEquals(stored.revision(), syncEntry.getInt("Revision"));
        var client = table(0);
        client.loadCustomOnly(sync, REGISTRIES);
        assertEquals(stored.revision(), client.eicasRevision(0, 0));
        assertTrue(client.eicasDataAt(0, 0).isEmpty());
    }

    @Test
    void editsBumpTheRevision() {
        var table = table(0);
        assertTrue(tile(table, 0, 0));
        EicasPanel.reflow(TablePanel.of(table));
        var first = table.applyEicasEdit(0, 0, stressLayout());
        var second = table.applyEicasEdit(0, 0, stressLayout());
        assertEquals(first.revision() + 1, second.revision());
    }

    @Test
    void theItemKeepsTheLayoutOfTheMasterAndAdoptingItAppliesIt() {
        var table = table(0);
        assertTrue(tile(table, 0, 0));
        EicasPanel.reflow(TablePanel.of(table));
        table.applyEicasEdit(0, 0, stressLayout());
        var stack = table.removeModuleStack(0, 0);
        var layout = stack.get(ModBlocks.EICAS_LAYOUT.get());
        assertNotNull(layout);

        assertTrue(tile(table, 0, 0));
        EicasPanel.reflow(TablePanel.of(table));
        table.adoptEicasLayout(0, 0, layout);
        var adopted = table.eicasDataAt(0, 0).orElseThrow();
        assertEquals("stress:1,2,3", adopted.pages().get(0).widgets().get(0).sources().get(0));
    }
}
