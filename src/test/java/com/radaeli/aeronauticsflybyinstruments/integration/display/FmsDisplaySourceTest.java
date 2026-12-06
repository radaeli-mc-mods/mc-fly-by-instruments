package com.radaeli.aeronauticsflybyinstruments.integration.display;

import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import com.radaeli.aeronauticsflybyinstruments.fms.FmsModuleData;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.OptionalDouble;

import static com.radaeli.aeronauticsflybyinstruments.integration.display.FmsDisplaySource.Content.BEARING;
import static com.radaeli.aeronauticsflybyinstruments.integration.display.FmsDisplaySource.Content.DISTANCE;
import static com.radaeli.aeronauticsflybyinstruments.integration.display.FmsDisplaySource.Content.FULL;
import static org.junit.jupiter.api.Assertions.assertEquals;

class FmsDisplaySourceTest {
    private static final RenderedText EN = RenderedText.of("en_us");

    private static FmsDisplaySource.Fms airfield(double distance, double degrees, boolean relative) {
        return FmsDisplaySource.Fms.to(new FmsDisplaySource.Navigation("Airfield", OptionalDouble.of(distance),
                OptionalDouble.of(degrees), relative));
    }

    private static List<String> lines(FmsDisplaySource.Fms fms, FmsDisplaySource.Content content, boolean compact,
                                      int rows) {
        return EN.lines(FmsDisplaySource.format(fms, content, compact, rows));
    }

    @Test
    void destinationAndCourseUseTwoRows() {
        assertEquals(List.of("DST: Airfield", "312 m · 045°"), lines(airfield(312.4, 45, false), FULL, false, 4));
        assertEquals(List.of("DST: Airfield 312 m · 045°"), lines(airfield(312.4, 45, false), FULL, false, 1));
    }

    @Test
    void longDistancesSwitchToKilometres() {
        assertEquals(List.of("1.5 km"), lines(airfield(1520, 0, false), DISTANCE, false, 4));
        assertEquals(List.of("1520"), lines(airfield(1520, 0, false), DISTANCE, true, 1));
    }

    @Test
    void bearingFollowsTheModuleReference() {
        assertEquals(List.of("007°"), lines(airfield(10, 7, false), BEARING, false, 1));
        assertEquals(List.of("045° R"), lines(airfield(10, 45, true), BEARING, false, 1));
        assertEquals(List.of("090° L"), lines(airfield(10, -90, true), BEARING, false, 1));
        assertEquals(List.of("000°"), lines(airfield(10, 0, true), BEARING, false, 1));
        assertEquals(List.of("-090"), lines(airfield(10, -90, true), BEARING, true, 1));
    }

    @Test
    void compactModeKeepsOnlyNumbersAndBlanksTheSecondRow() {
        assertEquals(List.of("312 045", ""), lines(airfield(312, 45, false), FULL, true, 4));
        assertEquals(List.of("045"), lines(airfield(312, 45, false), BEARING, true, 1));
    }

    @Test
    void unmeasurableDestinationsShowDashes() {
        var elsewhere = FmsDisplaySource.Fms.to(new FmsDisplaySource.Navigation("Nether base", OptionalDouble.empty(),
                OptionalDouble.empty(), false));
        assertEquals(List.of("DST: Nether base", "--- · ---"), lines(elsewhere, FULL, false, 2));
        assertEquals(List.of("---"), lines(elsewhere, DISTANCE, true, 1));
    }

    @Test
    void missingDestinationsAreNamedAndClearTheSecondRow() {
        assertEquals(List.of("NO DEST", ""), lines(FmsDisplaySource.Fms.idle(), FULL, false, 4));
        assertEquals(List.of("NO FMS", ""), lines(FmsDisplaySource.Fms.missing(), FULL, false, 4));
        assertEquals(List.of("---"), lines(FmsDisplaySource.Fms.idle(), DISTANCE, true, 1));
    }

    @Test
    void tableReadingDistinguishesNoFmsFromNoDestination() {
        var table = new ModularTableBlockEntity(BlockPos.ZERO, ModBlocks.MODULAR_TABLE_BASE.get().defaultBlockState());
        assertEquals(FmsDisplaySource.Fms.missing(), FmsDisplaySource.read(table));
        table.placeFmsModule(0, 0, new FmsModuleData());
        assertEquals(FmsDisplaySource.Fms.idle(), FmsDisplaySource.read(table));
    }
}
