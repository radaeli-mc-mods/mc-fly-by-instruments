package com.radaeli.aeronauticsflybyinstruments.panel;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PanelGridTest {
    @Test
    void nineLampsFitAndAnOccupiedCellCannotBeReused() {
        var grid = new PanelGrid();
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 3; column++) {
                assertTrue(grid.place(new PanelGrid.Module("lamp", column, row, 1, 1)));
                assertFalse(grid.place(new PanelGrid.Module("lamp", column, row, 1, 1)));
            }
        }
        assertEquals(9, grid.modules().size());
        assertTrue(grid.removeAt(1, 1).isPresent());
        assertTrue(grid.canFit(1, 1, 1, 1));
        assertFalse(grid.canFit(0, 0, 2, 2));
    }

    @Test
    void largerFootprintsOwnEveryCellAndRemoveFromAnyCoveredCell() {
        var grid = new PanelGrid();
        var module = new PanelGrid.Module("future_2x2", 0, 0, 2, 2);
        assertTrue(grid.place(module));
        assertEquals(module, grid.at(1, 1).orElseThrow());
        assertFalse(grid.canFit(1, 0, 1, 2));
        assertTrue(grid.canFit(2, 0, 1, 2));
        assertTrue(grid.place(new PanelGrid.Module("future_1x2", 2, 0, 1, 2)));
        assertEquals(module, grid.removeAt(1, 1).orElseThrow());
        assertTrue(grid.canFit(0, 0, 2, 2));
        assertTrue(grid.at(2, 1).isPresent());
    }

    @Test
    void rejectsInvalidFootprintsAndBoundsWithoutChangingTheGrid() {
        var grid = new PanelGrid();
        assertFalse(grid.canFit(-1, 0, 1, 1));
        assertFalse(grid.canFit(0, -1, 1, 1));
        assertFalse(grid.canFit(3, 0, 1, 1));
        assertFalse(grid.canFit(0, 3, 1, 1));
        assertFalse(grid.canFit(2, 2, 2, 2));
        assertFalse(grid.canFit(0, 0, 0, 1));
        assertFalse(grid.canFit(0, 0, Integer.MAX_VALUE, 1));
        assertTrue(grid.modules().isEmpty());
    }

    @Test
    void pointsAModuleAtAViewAndResetsItsTurns() {
        var grid = new PanelGrid();
        assertTrue(grid.place(new PanelGrid.Module("eicas_tile", 0, 0, 1, 1, "test", 0.5, "test", "gpws.any", 2, 100,
                net.minecraft.core.Direction.NORTH, 3)));
        assertTrue(grid.setViewAt(0, 0, net.minecraft.core.Direction.WEST, 0));
        var module = grid.at(0, 0).orElseThrow();
        assertEquals(net.minecraft.core.Direction.WEST, module.view());
        assertEquals(0, module.rotation());
        assertEquals("eicas_tile", module.type());
        assertFalse(grid.setViewAt(0, 0, net.minecraft.core.Direction.UP, 0));
        assertFalse(grid.setViewAt(2, 2, net.minecraft.core.Direction.WEST, 0));
    }

    @Test
    void configuresModuleWithoutChangingItsFootprint() {
        var grid = new PanelGrid();
        assertTrue(grid.place(new PanelGrid.Module("lamp_2x1", 1, 0, 1, 2)));
        assertTrue(grid.configureAt(1, 1, "terrain", 12.5));
        var configured = grid.at(1, 1).orElseThrow();
        assertEquals("terrain", configured.channel());
        assertEquals(12.5, configured.threshold());
        assertEquals(1, configured.width());
        assertEquals(2, configured.height());
        assertEquals("test", configured.outputSource());
    }

    @Test
    void alertRoutingAndBuzzerVolumeAreStoredIndependentlyOfLegacyTestSignals() {
        var grid = new PanelGrid();
        assertTrue(grid.place(new PanelGrid.Module("buzzer", 1, 1, 1, 1,
                "test", 0.5, "gpws", "gpws.any", 2, 100)));
        assertTrue(grid.configureAlertAt(1, 1, "gpws", "gpws.pull_up", 3, "bench", 4.5));
        assertTrue(grid.setBuzzerVolumeAt(1, 1, 37));
        var output = grid.at(1, 1).orElseThrow();
        assertEquals("gpws", output.outputSource());
        assertEquals("gpws.pull_up", output.alertChannel());
        assertEquals(3, output.minimumSeverity());
        assertEquals(37, output.buzzerVolume());
        assertEquals("test", output.channel());
        assertEquals(0.5, output.threshold());
        assertFalse(grid.setBuzzerVolumeAt(1, 1, 101));
    }

    @Test
    void localSignalConfigurationKeepsItsOwnNumericThreshold() {
        var grid = new PanelGrid();
        assertTrue(grid.place(new PanelGrid.Module("lamp", 0, 0, 1, 1,
                "test", 0.5, "gpws", "gpws.any", 2, 100)));
        assertTrue(grid.configureAlertAt(0, 0, "test", "gpws.any", 2, "bench", 8));
        var output = grid.at(0, 0).orElseThrow();
        assertEquals("test", output.outputSource());
        assertEquals("bench", output.channel());
        assertEquals(8, output.threshold());
    }

    @Test
    void fmsOccupiesSixCellsAsOneRemovableModule() {
        var grid = new PanelGrid();
        var fms = new PanelGrid.Module("fms", 1, 0, 2, 3);
        assertTrue(grid.place(fms));
        assertEquals(fms, grid.at(1, 0).orElseThrow());
        assertEquals(fms, grid.at(2, 1).orElseThrow());
        assertEquals(fms, grid.at(2, 2).orElseThrow());
        assertFalse(grid.canFit(0, 0, 2, 3));
        assertFalse(grid.canFit(1, 1, 2, 3));
        assertEquals(fms, grid.removeAt(2, 1).orElseThrow());
        assertTrue(grid.canFit(1, 0, 2, 3));
    }
}
