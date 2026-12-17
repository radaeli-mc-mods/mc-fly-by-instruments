package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasLayout;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData.Page;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData.Widget;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasWidgetType;

import java.util.ArrayList;
import java.util.List;

/**
 * The state of the EICAS editor (docs/eicas-plan.md §7), pure so every gesture is testable: the layout being edited,
 * the page shown, the selected widget and one level of undo. Every edit goes through here and is refused (returns
 * false, nothing changes) when it would overlap another widget, leave the grid or break a type's minimum size; the
 * canvas draws the refused place in red. The server validates again on Apply.
 */
final class EicasEditorModel {
    private EicasScreenData data;
    private EicasScreenData undo;
    private int page;
    private int selected = -1;
    private final int slotsW, slotsH;
    private final EicasScreenData.Limits limits;
    private boolean dirty;

    EicasEditorModel(EicasScreenData data, int slotsW, int slotsH, EicasScreenData.Limits limits) {
        this.data = data.pages().isEmpty() ? data.withPages(List.of(Page.EMPTY)) : data;
        this.slotsW = slotsW;
        this.slotsH = slotsH;
        this.limits = limits;
        this.page = Math.max(0, Math.min(this.data.pages().size() - 1, this.data.activePage()));
    }

    EicasScreenData data() { return data; }

    int page() { return page; }

    Page currentPage() { return data.pages().get(page); }

    List<Widget> widgets() { return currentPage().widgets(); }

    int selected() { return selected; }

    Widget selectedWidget() { return selected >= 0 && selected < widgets().size() ? widgets().get(selected) : null; }

    int slotsW() { return slotsW; }

    int slotsH() { return slotsH; }

    boolean dirty() { return dirty; }

    boolean canUndo() { return undo != null; }

    EicasScreenData.Limits limits() { return limits; }

    /** The layout as it goes to the server: the page shown becomes the active one. */
    EicasScreenData result() { return data.withActivePage(page); }

    /** Replaces the layout by the one the server accepted; keeps the page and drops the undo. */
    void accepted(EicasScreenData value) {
        data = value;
        page = Math.min(page, data.pages().size() - 1);
        if (selected >= widgets().size()) selected = -1;
        undo = null;
        dirty = false;
    }

    // --- Selection --------------------------------------------------------------------------------------------------

    void select(int index) { selected = index >= 0 && index < widgets().size() ? index : -1; }

    /** The visible widget covering a slot, or -1. */
    int widgetAt(int sx, int sy) {
        var list = widgets();
        for (int i = list.size() - 1; i >= 0; i--) {
            Widget w = list.get(i);
            if (!shown(w)) continue;
            if (sx >= w.x() && sx < w.x() + w.w() && sy >= w.y() && sy < w.y() + w.h()) return i;
        }
        return -1;
    }

    /** Drawn on the canvas: a known type, not flagged hidden, inside the current grid. */
    boolean shown(Widget w) {
        return !w.hidden() && w.kind() != null && EicasLayout.visible(w, slotsW, slotsH);
    }

    /** Widgets kept in the layout but not drawn (too big for this screen, overlapping at load, unknown type). */
    List<Integer> hidden() {
        var out = new ArrayList<Integer>();
        for (int i = 0; i < widgets().size(); i++) if (!shown(widgets().get(i))) out.add(i);
        return out;
    }

    // --- Placement --------------------------------------------------------------------------------------------------

    /** Whether {@code candidate} could sit where it says, ignoring widget {@code ignore} (-1 for a new one). */
    boolean fits(Widget candidate, int ignore) {
        if (candidate.kind() == null) return false;
        if (candidate.w() < candidate.kind().minW() || candidate.h() < candidate.kind().minH()) return false;
        return EicasLayout.canPlace(currentPage(), candidate, ignore, slotsW, slotsH);
    }

    boolean full() { return widgets().size() >= limits.maxWidgetsPerPage(); }

    /** A new widget of the type at its palette size with its top-left on the slot; selected when placed. */
    boolean add(EicasWidgetType type, int sx, int sy) {
        return add(Widget.of(type, sx, sy));
    }

    boolean add(Widget widget) {
        if (full() || !fits(widget, -1)) return false;
        change(currentPage().plus(widget));
        selected = widgets().size() - 1;
        return true;
    }

    boolean move(int index, int sx, int sy) {
        Widget w = widgets().get(index);
        if (w.x() == sx && w.y() == sy) return true;
        return replace(index, w.withPosition(sx, sy));
    }

    boolean resize(int index, int x, int y, int w, int h) {
        Widget widget = widgets().get(index);
        if (widget.x() == x && widget.y() == y && widget.w() == w && widget.h() == h) return true;
        return replace(index, widget.withBounds(x, y, w, h));
    }

    /** Edits the properties of a widget (same place); refused only if it no longer fits. */
    boolean update(int index, Widget widget) {
        if (widget.equals(widgets().get(index))) return true;
        return replace(index, widget);
    }

    private boolean replace(int index, Widget widget) {
        if (!widget.hidden() && !fits(widget, index)) return false;
        change(currentPage().withWidget(index, widget));
        return true;
    }

    boolean delete(int index) {
        if (index < 0 || index >= widgets().size()) return false;
        change(currentPage().without(index));
        selected = -1;
        return true;
    }

    /** Brings a hidden widget back at the first free place for its size (shrunk to its type's minimum if needed). */
    boolean unhide(int index) {
        Widget w = widgets().get(index);
        EicasWidgetType type = w.kind();
        if (type == null) return false;
        for (int[] size : List.of(new int[]{Math.min(w.w(), slotsW), Math.min(w.h(), slotsH)},
                new int[]{type.minW(), type.minH()})) {
            int[] spot = freeSpot(size[0], size[1], index);
            if (spot != null) {
                change(currentPage().withWidget(index, w.withHidden(false).withBounds(spot[0], spot[1], size[0], size[1])));
                selected = index;
                return true;
            }
        }
        return false;
    }

    /** The first top-left slot (row by row) where a w x h widget fits, or null. */
    int[] freeSpot(int w, int h, int ignore) {
        for (int y = 0; y + h <= slotsH; y++) {
            for (int x = 0; x + w <= slotsW; x++) {
                if (EicasLayout.canPlace(currentPage(), probe(x, y, w, h), ignore, slotsW, slotsH)) return new int[]{x, y};
            }
        }
        return null;
    }

    private static Widget probe(int x, int y, int w, int h) {
        return Widget.of(EicasWidgetType.LABEL, x, y, w, h);
    }

    // --- Pages ------------------------------------------------------------------------------------------------------

    void showPage(int index) {
        if (index < 0 || index >= data.pages().size() || index == page) return;
        page = index;
        selected = -1;
    }

    boolean addPage() {
        if (data.pages().size() >= limits.maxPages()) return false;
        checkpoint();
        var pages = new ArrayList<>(data.pages());
        pages.add(new Page("", List.of()));
        data = data.withPages(pages);
        page = pages.size() - 1;
        selected = -1;
        return true;
    }

    boolean removePage(int index) {
        if (data.pages().size() <= 1) return false;
        checkpoint();
        var pages = new ArrayList<>(data.pages());
        pages.remove(index);
        data = data.withPages(pages);
        page = Math.min(page, pages.size() - 1);
        selected = -1;
        return true;
    }

    void renamePage(int index, String name) {
        String clean = EicasScreenData.clean(name, EicasScreenData.MAX_PAGE_NAME);
        if (clean.equals(data.pages().get(index).name())) return;
        checkpoint();
        data = data.withPage(index, data.pages().get(index).withName(clean));
    }

    /** Moves a page one place left (-1) or right (+1); the page shown follows it. */
    boolean movePage(int index, int direction) {
        int to = index + direction;
        if (to < 0 || to >= data.pages().size()) return false;
        checkpoint();
        var pages = new ArrayList<>(data.pages());
        pages.add(to, pages.remove(index));
        data = data.withPages(pages);
        if (page == index) page = to;
        else if (page == to) page = index;
        return true;
    }

    void autoPage(boolean on) {
        if (on == data.autoPage()) return;
        checkpoint();
        data = data.withAutoPage(on);
    }

    void mode(EicasScreenData.DisplayMode mode) {
        if (mode == data.mode()) return;
        checkpoint();
        data = data.withMode(mode);
    }

    /** Replaces every page by a preset's (cut to the page limit). */
    void preset(List<Page> pages) {
        if (pages.isEmpty()) return;
        checkpoint();
        data = data.withPages(pages.subList(0, Math.min(pages.size(), limits.maxPages())));
        page = 0;
        selected = -1;
    }

    // --- Undo -------------------------------------------------------------------------------------------------------

    void undo() {
        if (undo == null) return;
        data = undo;
        undo = null;
        page = Math.min(page, data.pages().size() - 1);
        selected = -1;
    }

    private void change(Page value) {
        checkpoint();
        data = data.withPage(page, value);
    }

    private void checkpoint() {
        undo = data;
        dirty = true;
    }
}
