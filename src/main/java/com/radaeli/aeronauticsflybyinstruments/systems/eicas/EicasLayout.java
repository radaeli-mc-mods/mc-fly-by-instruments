package com.radaeli.aeronauticsflybyinstruments.systems.eicas;

import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData.Page;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData.Widget;

import java.util.ArrayList;
import java.util.List;

/**
 * Slot-grid rules of an EICAS screen: size in slots, rotation, collisions and what is visible. Pure. Slots are 2 per
 * cell per axis; widget coordinates belong to the grid of the screen as rotated (the editor edits that grid, so a
 * quarter turn swaps width and height and moves nothing).
 */
public final class EicasLayout {
    private EicasLayout() {}

    /** Size of the slot grid. */
    public record Slots(int width, int height) {
        public Slots {
            width = Math.max(0, width);
            height = Math.max(0, height);
        }
    }

    /** Slot grid of a screen of {@code cellsW x cellsH} cells turned by {@code quarterTurns} (any integer; 1 = 90 deg). */
    public static Slots slots(int cellsW, int cellsH, int quarterTurns) {
        int w = cellsW * EicasScreenData.SLOTS_PER_CELL, h = cellsH * EicasScreenData.SLOTS_PER_CELL;
        return Math.floorMod(quarterTurns, 2) == 1 ? new Slots(h, w) : new Slots(w, h);
    }

    public static Slots slots(int cellsW, int cellsH) { return slots(cellsW, cellsH, 0); }

    /** Whether two widgets share a slot. */
    public static boolean collides(Widget first, Widget second) {
        return first.x() < second.x() + second.w() && second.x() < first.x() + first.w()
                && first.y() < second.y() + second.h() && second.y() < first.y() + first.h();
    }

    /** Whether the candidate overlaps any widget of the page that is not hidden, skipping index {@code ignore}. */
    public static boolean collides(Page page, Widget candidate, int ignore) {
        for (int index = 0; index < page.widgets().size(); index++) {
            Widget other = page.widgets().get(index);
            if (index != ignore && !other.hidden() && collides(candidate, other)) return true;
        }
        return false;
    }

    /** Whether the widget's type allows its size. Unknown types allow any size. */
    public static boolean sizeAllowed(Widget widget) {
        EicasWidgetType kind = widget.kind();
        return widget.w() >= 1 && widget.h() >= 1
                && (kind == null || widget.w() >= kind.minW() && widget.h() >= kind.minH());
    }

    /** Whether the widget lies inside a grid of the given size. */
    public static boolean fits(Widget widget, int slotsW, int slotsH) {
        return widget.x() >= 0 && widget.y() >= 0 && widget.x() + widget.w() <= slotsW
                && widget.y() + widget.h() <= slotsH;
    }

    /** Whether the candidate may be dropped or moved there: allowed size, inside the grid, free (editor rule). */
    public static boolean canPlace(Page page, Widget candidate, int ignore, int slotsW, int slotsH) {
        return sizeAllowed(candidate) && fits(candidate, slotsW, slotsH) && !collides(page, candidate, ignore);
    }

    /** Whether the renderer and the payload include the widget: known type, not hidden, inside the current grid. */
    public static boolean visible(Widget widget, int slotsW, int slotsH) {
        return !widget.hidden() && widget.kind() != null && fits(widget, slotsW, slotsH);
    }

    /** Indices (into the page) of the widgets that are drawn, in layout order. */
    public static List<Integer> visibleIndices(Page page, int slotsW, int slotsH) {
        List<Integer> result = new ArrayList<>();
        for (int index = 0; index < page.widgets().size(); index++) {
            if (visible(page.widgets().get(index), slotsW, slotsH)) result.add(index);
        }
        return result;
    }

    public static List<Widget> visibleWidgets(Page page, int slotsW, int slotsH) {
        return visibleIndices(page, slotsW, slotsH).stream().map(page.widgets()::get).toList();
    }

    /** Indices of the widgets the screen does not draw: the editor's "hidden" strip. */
    public static List<Integer> hiddenIndices(Page page, int slotsW, int slotsH) {
        List<Integer> result = new ArrayList<>();
        for (int index = 0; index < page.widgets().size(); index++) {
            if (!visible(page.widgets().get(index), slotsW, slotsH)) result.add(index);
        }
        return result;
    }

    public static List<Widget> hiddenWidgets(Page page, int slotsW, int slotsH) {
        return hiddenIndices(page, slotsW, slotsH).stream().map(page.widgets()::get).toList();
    }
}
