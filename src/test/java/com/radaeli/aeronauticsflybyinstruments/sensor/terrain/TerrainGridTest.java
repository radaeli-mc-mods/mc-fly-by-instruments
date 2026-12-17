package com.radaeli.aeronauticsflybyinstruments.sensor.terrain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TerrainGridTest {
    @Test
    void clearanceColoursFollowTheAircraftAltitude() {
        assertEquals(TerrainClearance.RED, TerrainClearance.of(100, 100));
        assertEquals(TerrainClearance.RED, TerrainClearance.of(100, 130));
        assertEquals(TerrainClearance.AMBER, TerrainClearance.of(100, 99));
        assertEquals(TerrainClearance.AMBER, TerrainClearance.of(100, 81));
        assertEquals(TerrainClearance.GREEN, TerrainClearance.of(100, 80));
        assertEquals(TerrainClearance.GREEN, TerrainClearance.of(100, 51));
        assertEquals(TerrainClearance.NONE, TerrainClearance.of(100, 50));
        assertEquals(TerrainClearance.UNKNOWN, TerrainClearance.of(100, TerrainColumns.UNKNOWN));
        assertEquals(TerrainClearance.UNKNOWN, TerrainClearance.of(Double.NaN, 60));
    }

    @Test
    void narrowPeakIsKeptAsTheCellMaximum() {
        // Flat ground at 64 with a 2x2 spire at x=100..101, z=40..41: the sub-samples are two blocks apart.
        TerrainColumns columns = (x, z) -> (x == 100 || x == 101) && (z == 40 || z == 41) ? 120 : 64;
        var grid = TerrainGrid.sample(columns, 100, 40, 125, 48, 1_000_000);
        int i = (100 - grid.originX()) / grid.cellSize();
        int j = (40 - grid.originZ()) / grid.cellSize();
        assertEquals(120, grid.surface(i, j));
        assertEquals(64, grid.surface(0, 0));
    }

    @Test
    void cellsSnapToWorldMultiplesSoTheSameTerrainStaysInTheSameCell() {
        TerrainColumns flat = (x, z) -> 64;
        var a = TerrainGrid.sample(flat, 10.2, -3.7, 250, 48, 100_000);
        var b = TerrainGrid.sample(flat, 13.9, -5.9, 250, 48, 100_000);
        assertEquals(0, Math.floorMod(a.originX(), a.cellSize()));
        assertEquals(0, Math.floorMod(a.originZ(), a.cellSize()));
        assertEquals(a.originX(), b.originX());
        assertEquals(a.originZ(), b.originZ());
    }

    @Test
    void theSnappedSquareCoversTheWholeRange() {
        TerrainColumns flat = (x, z) -> 64;
        var grid = TerrainGrid.sample(flat, 7.5, 7.5, 125, 48, 100_000);
        assertTrue(grid.originX() <= 7.5 - 125);
        assertTrue(grid.originZ() <= 7.5 - 125);
        assertTrue(grid.originX() + grid.size() * grid.cellSize() >= 7.5 + 125);
        assertTrue(grid.originZ() + grid.size() * grid.cellSize() >= 7.5 + 125);
    }

    @Test
    void unloadedColumnsAreUnknownAndPartlyLoadedCellsKeepWhatIsKnown() {
        // Only x >= 0 is loaded.
        TerrainColumns half = (x, z) -> x >= 0 ? 70 : TerrainColumns.UNKNOWN;
        var grid = TerrainGrid.sample(half, 0, 0, 64, 16, 100_000);
        assertEquals(TerrainColumns.UNKNOWN, grid.surface(0, 0));
        assertEquals(70, grid.surface(grid.size() - 1, 0));
        assertEquals(TerrainClearance.UNKNOWN, grid.clearance(0, 0, 100));
    }

    @Test
    void readBudgetThinsTheSubSamplesButNeverDropsACell() {
        TerrainColumns flat = (x, z) -> 64;
        var generous = TerrainGrid.sample(flat, 0, 0, 2000, 48, 10_000_000);
        var tight = TerrainGrid.sample(flat, 0, 0, 2000, 48, 5_000);
        assertTrue(generous.reads() > tight.reads());
        // One read per cell is the floor, whatever the budget.
        assertEquals(tight.size() * tight.size(), tight.reads());
        assertEquals(64, tight.surface(tight.size() - 1, tight.size() - 1));
    }
}
