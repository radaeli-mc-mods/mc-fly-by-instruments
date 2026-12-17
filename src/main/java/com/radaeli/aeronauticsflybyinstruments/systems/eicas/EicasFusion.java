package com.radaeli.aeronauticsflybyinstruments.systems.eicas;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Fuses EICAS tiles into screens: rectangles of tiles of the same variant, at most {@code M x M}. Pure and
 * deterministic: the result depends only on the set of cells, not on the order they are given in or on which table
 * holds them (cells are in the coordinates of the panel).
 */
public final class EicasFusion {
    private EicasFusion() {}

    /** One tile in panel coordinates. */
    public record Cell(int column, int row, String variant) {
        public Cell {
            variant = variant == null ? "" : variant;
        }
    }

    /** A fused screen; the master (anchor) is the cell {@code (column, row)}, the top-left one. */
    public record Screen(int column, int row, int width, int height, String variant) {
        public int area() { return width * height; }

        public boolean contains(int c, int r) {
            return c >= column && c < column + width && r >= row && r < row + height;
        }

        /** Cells both screens cover. */
        public int common(Screen other) {
            int w = Math.min(column + width, other.column + other.width) - Math.max(column, other.column);
            int h = Math.min(row + height, other.row + other.height) - Math.max(row, other.row);
            return w > 0 && h > 0 ? w * h : 0;
        }
    }

    /** A new screen whose master has no data, and the old screen it takes its data from. */
    public record Inheritance(Screen target, Screen source, int commonCells) {}

    private record Key(int column, int row) {}

    /**
     * Greedy fusion. Cells go by (row, column); each free cell anchors a screen: the widest run to the right that is
     * free and of the anchor's variant, then the tallest block of that width; the (w, h) of largest area wins, a tie
     * going to the larger width. Duplicate positions keep the first cell in (row, column, variant) order.
     */
    public static List<Screen> fuse(Iterable<Cell> cells, int max) {
        int limit = Math.max(1, max);
        Map<Key, String> tiles = new HashMap<>();
        List<Cell> ordered = new ArrayList<>();
        for (Cell cell : cells) ordered.add(cell);
        ordered.sort(Comparator.comparingInt(Cell::row).thenComparingInt(Cell::column).thenComparing(Cell::variant));
        List<Cell> unique = new ArrayList<>();
        for (Cell cell : ordered) {
            if (tiles.putIfAbsent(new Key(cell.column(), cell.row()), cell.variant()) == null) unique.add(cell);
        }
        Set<Key> used = new HashSet<>();
        List<Screen> screens = new ArrayList<>();
        for (Cell anchor : unique) {
            if (used.contains(new Key(anchor.column(), anchor.row()))) continue;
            int bestW = 1, bestH = 1, bestArea = 0;
            for (int w = 1; w <= limit; w++) {
                if (!free(tiles, used, anchor, anchor.column() + w - 1, anchor.row())) break;
                int h = 1;
                while (h < limit && rowFree(tiles, used, anchor, anchor.column(), w, anchor.row() + h)) h++;
                int area = w * h;
                if (area >= bestArea) {
                    bestArea = area;
                    bestW = w;
                    bestH = h;
                }
            }
            for (int c = 0; c < bestW; c++) {
                for (int r = 0; r < bestH; r++) used.add(new Key(anchor.column() + c, anchor.row() + r));
            }
            screens.add(new Screen(anchor.column(), anchor.row(), bestW, bestH, anchor.variant()));
        }
        return List.copyOf(screens);
    }

    private static boolean rowFree(Map<Key, String> tiles, Set<Key> used, Cell anchor, int column, int width, int row) {
        for (int c = 0; c < width; c++) if (!free(tiles, used, anchor, column + c, row)) return false;
        return true;
    }

    private static boolean free(Map<Key, String> tiles, Set<Key> used, Cell anchor, int column, int row) {
        Key key = new Key(column, row);
        return !used.contains(key) && anchor.variant().equals(tiles.get(key));
    }

    /**
     * For each screen of {@code after} whose master has no data, the old screen with the most cells in common (ties:
     * larger old area, then top-left first), to take its data from. Only old screens that have data count; a new
     * screen with the same master as the old one, or sharing no cell with any, inherits nothing.
     *
     * @param hasData whether the table holds data for the screen with that master (called with the screen's
     *                {@code column}/{@code row})
     */
    public static List<Inheritance> diff(List<Screen> before, List<Screen> after, Predicate<Screen> hasData) {
        List<Inheritance> result = new ArrayList<>();
        for (Screen target : after) {
            if (hasData.test(target)) continue;
            Screen best = null;
            int bestCommon = 0;
            for (Screen old : before) {
                if (old.column() == target.column() && old.row() == target.row()) continue;
                if (!hasData.test(old)) continue;
                int common = old.common(target);
                if (common == 0) continue;
                if (best == null || common > bestCommon || common == bestCommon && better(old, best)) {
                    best = old;
                    bestCommon = common;
                }
            }
            if (best != null) result.add(new Inheritance(target, best, bestCommon));
        }
        return List.copyOf(result);
    }

    private static boolean better(Screen candidate, Screen current) {
        if (candidate.area() != current.area()) return candidate.area() > current.area();
        if (candidate.row() != current.row()) return candidate.row() < current.row();
        return candidate.column() < current.column();
    }
}
