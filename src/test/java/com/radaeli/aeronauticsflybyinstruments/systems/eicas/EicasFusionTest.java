package com.radaeli.aeronauticsflybyinstruments.systems.eicas;

import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasFusion.Cell;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasFusion.Screen;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class EicasFusionTest {
    private static List<Cell> rect(int column, int row, int width, int height, String variant) {
        List<Cell> cells = new ArrayList<>();
        for (int r = 0; r < height; r++) for (int c = 0; c < width; c++) cells.add(new Cell(column + c, row + r, variant));
        return cells;
    }

    private static List<Cell> rect(int column, int row, int width, int height) {
        return rect(column, row, width, height, "standard");
    }

    private static List<Cell> parse(String... rows) {
        List<Cell> cells = new ArrayList<>();
        for (int r = 0; r < rows.length; r++) {
            for (int c = 0; c < rows[r].length(); c++) {
                char ch = rows[r].charAt(c);
                if (ch != '.') cells.add(new Cell(c, r, String.valueOf(ch)));
            }
        }
        return cells;
    }

    private static Screen screen(int c, int r, int w, int h) { return new Screen(c, r, w, h, "standard"); }

    @Test
    void aSingleTileIsAScreen() {
        assertEquals(List.of(screen(2, 1, 1, 1)), EicasFusion.fuse(rect(2, 1, 1, 1), 6));
        assertEquals(List.of(), EicasFusion.fuse(List.of(), 6));
    }

    @Test
    void aRectangleIsOneScreen() {
        assertEquals(List.of(screen(0, 0, 3, 2)), EicasFusion.fuse(rect(0, 0, 3, 2), 6));
    }

    @Test
    void aRowIsOneWideScreen() {
        assertEquals(List.of(screen(0, 0, 5, 1)), EicasFusion.fuse(rect(0, 0, 5, 1), 6));
    }

    @Test
    void anLShapeBecomesTwoScreens() {
        var cells = parse("ss", "s.");
        var screens = EicasFusion.fuse(cells, 6);
        // From (0,0): w=1 -> h=2 (area 2), w=2 -> h=1 (area 2): the tie goes to the wider one.
        assertEquals(List.of(new Screen(0, 0, 2, 1, "s"), new Screen(0, 1, 1, 1, "s")), screens);
    }

    @Test
    void aTieGoesToTheWiderScreen() {
        var screens = EicasFusion.fuse(parse("sss", "s.."), 6);
        assertEquals(new Screen(0, 0, 3, 1, "s"), screens.getFirst());
        assertEquals(new Screen(0, 1, 1, 1, "s"), screens.get(1));
    }

    @Test
    void theLargerAreaBeatsTheWiderRow() {
        var screens = EicasFusion.fuse(parse("ss.", "ss.", "ss."), 6);
        assertEquals(List.of(new Screen(0, 0, 2, 3, "s")), screens);
    }

    @Test
    void aTShapeSplitsInTwoOrThree() {
        var screens = EicasFusion.fuse(parse("sss", ".s.", ".s."), 6);
        // (0,0): w=3 area 3, w=1 area 3 (h=3 not reachable: (0,1) is empty -> w=1 h=1). So the row wins.
        assertEquals(new Screen(0, 0, 3, 1, "s"), screens.getFirst());
        assertEquals(new Screen(1, 1, 1, 2, "s"), screens.get(1));
        assertEquals(2, screens.size());
    }

    @Test
    void theLimitCapsBothAxes() {
        var screens = EicasFusion.fuse(rect(0, 0, 5, 4), 3);
        assertEquals(new Screen(0, 0, 3, 3, "standard"), screens.getFirst());
        assertTrue(screens.stream().allMatch(s -> s.width() <= 3 && s.height() <= 3));
        assertEquals(20, screens.stream().mapToInt(Screen::area).sum(), "every tile ends up in a screen");
        assertEquals(List.of(screen(0, 0, 1, 1), screen(1, 0, 1, 1)), EicasFusion.fuse(rect(0, 0, 2, 1), 1));
    }

    @Test
    void aTileOfAnotherVariantSeparatesScreens() {
        var cells = rect(0, 0, 4, 1, "standard");
        cells.set(2, new Cell(2, 0, "brass"));
        var screens = EicasFusion.fuse(cells, 6);
        assertEquals(List.of(screen(0, 0, 2, 1), new Screen(2, 0, 1, 1, "brass"), screen(3, 0, 1, 1)), screens);
    }

    @Test
    void fusionCrossesTableJoinsBecauseCellsAreInPanelCoordinates() {
        // Two tables side by side in the panel frame: columns 0..2 and 3..5.
        assertEquals(List.of(screen(1, 0, 4, 2)), EicasFusion.fuse(rect(1, 0, 4, 2), 6));
    }

    @Test
    void theOrderOfTheInputDoesNotMatter() {
        var cells = parse("ss.s", "ssss", ".sss", "ss..");
        var expected = EicasFusion.fuse(cells, 6);
        var random = new Random(7);
        for (int i = 0; i < 20; i++) {
            var shuffled = new ArrayList<>(cells);
            Collections.shuffle(shuffled, random);
            assertEquals(expected, EicasFusion.fuse(shuffled, 6));
        }
    }

    @Test
    void screensNeverOverlapAndCoverEveryTile() {
        var random = new Random(3);
        for (int round = 0; round < 50; round++) {
            List<Cell> cells = new ArrayList<>();
            for (int r = 0; r < 8; r++) for (int c = 0; c < 9; c++) {
                if (random.nextInt(4) != 0) cells.add(new Cell(c, r, random.nextInt(5) == 0 ? "brass" : "standard"));
            }
            var screens = EicasFusion.fuse(cells, 4);
            int[][] owner = new int[8][9];
            for (int index = 0; index < screens.size(); index++) {
                Screen s = screens.get(index);
                assertTrue(s.width() <= 4 && s.height() <= 4);
                for (int r = s.row(); r < s.row() + s.height(); r++) for (int c = s.column(); c < s.column() + s.width(); c++) {
                    assertEquals(0, owner[r][c], "overlap at " + c + "," + r);
                    owner[r][c] = index + 1;
                }
            }
            for (Cell cell : cells) {
                int index = owner[cell.row()][cell.column()];
                assertTrue(index > 0);
                assertEquals(cell.variant(), screens.get(index - 1).variant());
            }
        }
    }

    // ---- diff ---------------------------------------------------------------------------------------------------

    @Test
    void aNewMasterInheritsFromTheScreenItSharesTheMostCellsWith() {
        var before = List.of(screen(0, 0, 2, 2), screen(3, 0, 1, 1));
        var after = List.of(screen(1, 0, 3, 2)); // the 2x2 shifted its master; shares 2 cells
        var result = EicasFusion.diff(before, after, s -> s.column() == 0 && s.row() == 0 || s.column() == 3 && s.row() == 0);
        assertEquals(1, result.size());
        assertEquals(after.getFirst(), result.getFirst().target());
        assertEquals(before.getFirst(), result.getFirst().source());
        assertEquals(2, result.getFirst().commonCells());
    }

    @Test
    void aMasterThatAlreadyHasDataKeepsIt() {
        var before = List.of(screen(0, 0, 2, 1));
        var after = List.of(screen(0, 0, 4, 1));
        assertEquals(List.of(), EicasFusion.diff(before, after, s -> true));
    }

    @Test
    void aSplitGivesTheOtherHalfNothingAndTheOldAnchorStaysPut() {
        var before = List.of(screen(0, 0, 4, 1));
        var after = List.of(screen(0, 0, 2, 1), screen(3, 0, 1, 1)); // tile 2 removed
        var result = EicasFusion.diff(before, after, s -> s.column() == 0);
        assertEquals(1, result.size(), "the right half has no data and takes the old layout");
        assertEquals(screen(3, 0, 1, 1), result.getFirst().target());
        assertEquals(1, result.getFirst().commonCells());
    }

    @Test
    void screensWithoutDataOrWithoutOverlapInheritNothing() {
        assertEquals(List.of(), EicasFusion.diff(List.of(screen(0, 0, 1, 1)), List.of(screen(5, 5, 1, 1)), s -> true));
        assertEquals(List.of(), EicasFusion.diff(List.of(screen(0, 0, 2, 1)), List.of(screen(1, 0, 1, 1)), s -> false));
    }

    @Test
    void mergingTwoScreensWithDataInheritsFromTheOneWithMostCells() {
        var before = List.of(screen(0, 0, 1, 1), screen(1, 0, 3, 1));
        var after = List.of(screen(0, 0, 4, 1));
        // Only the 3-cell screen has data (the 1-cell master was blanked), so the merged master takes that one.
        var result = EicasFusion.diff(before, after, s -> s.column() == 1);
        assertEquals(1, result.size());
        assertEquals(screen(1, 0, 3, 1), result.getFirst().source());
        // With data on both, the bigger overlap wins.
        assertEquals(screen(1, 0, 3, 1), EicasFusion.diff(before, after, s -> s.column() != 0)
                .stream().findFirst().map(EicasFusion.Inheritance::source).orElse(null));
    }
}
