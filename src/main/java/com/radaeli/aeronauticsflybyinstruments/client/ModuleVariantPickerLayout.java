package com.radaeli.aeronauticsflybyinstruments.client;

/**
 * Geometry and scroll arithmetic of {@link ModuleVariantPickerScreen}: pure integers, so it is tested without a
 * window. One brass-framed panel in two columns: the scrollable list on the left, the 3D viewport with its caption
 * and toggles on the right, and the Done key across the foot.
 */
final class ModuleVariantPickerLayout {
    private ModuleVariantPickerLayout() {}

    static final int MAX_WIDTH = 330, MAX_HEIGHT = 214, SCREEN_MARGIN = 4;
    /** Height of a list row: a 16 px icon with a pixel of air above and below, plus the gap between rows. */
    static final int ROW_HEIGHT = 20;
    static final int ICON = 16;
    /** Width of the list column (the scrollbar sits inside its right edge) and of the scrollbar. */
    static final int LIST_WIDTH = 126, BAR_WIDTH = 3;
    static final int PAD = HudPanel.PAD;
    /** Title plate, as HudPanel draws it. */
    static final int HEADER = 16;
    static final int CAPTION_HEIGHT = 12, TOGGLE_HEIGHT = 16, KEY_HEIGHT = 14, GAP = 4;

    record Rect(int x0, int y0, int x1, int y1) {
        int width() { return x1 - x0; }
        int height() { return y1 - y0; }
        boolean contains(double x, double y) { return x >= x0 && x < x1 && y >= y0 && y < y1; }
    }

    /**
     * Every rectangle of the screen, in GUI coordinates. {@code toggles} is the row of small keys under the viewport
     * (an empty rectangle without them).
     */
    record Frame(Rect panel, Rect list, Rect divider, Rect viewport, Rect caption, Rect toggles, Rect done) {}

    static Frame frame(int screenWidth, int screenHeight, boolean toggles) {
        int width = Math.min(MAX_WIDTH, Math.max(0, screenWidth - 2 * SCREEN_MARGIN));
        int height = Math.min(MAX_HEIGHT, Math.max(0, screenHeight - 2 * SCREEN_MARGIN));
        int x0 = (screenWidth - width) / 2, y0 = (screenHeight - height) / 2;
        Rect panel = new Rect(x0, y0, x0 + width, y0 + height);

        int left = x0 + PAD + 2, right = panel.x1() - PAD - 2;
        int bodyTop = y0 + PAD + HEADER + 2;
        Rect done = new Rect(left, panel.y1() - 6 - KEY_HEIGHT, right, panel.y1() - 6);
        int bodyBottom = done.y0() - GAP;

        int listRight = Math.min(left + LIST_WIDTH, right - 40);
        Rect list = new Rect(left, bodyTop, listRight, bodyBottom);
        Rect divider = new Rect(listRight + 3, bodyTop, listRight + 4, bodyBottom);
        int viewLeft = listRight + 8;

        int togglesTop = toggles ? bodyBottom - TOGGLE_HEIGHT : bodyBottom;
        Rect toggleRow = new Rect(viewLeft, togglesTop, right, bodyBottom);
        Rect caption = new Rect(viewLeft, togglesTop - CAPTION_HEIGHT, right, togglesTop);
        Rect viewport = new Rect(viewLeft, bodyTop, right, Math.max(bodyTop, caption.y0() - 2));
        return new Frame(panel, list, divider, viewport, caption, toggleRow, done);
    }

    // --- List scrolling (pixels) -----------------------------------------------------------

    static int contentHeight(int rows) { return Math.max(0, rows) * ROW_HEIGHT; }

    /** Furthest the list can scroll: its content less the window, never negative. */
    static int maxScroll(int rows, int viewHeight) { return Math.max(0, contentHeight(rows) - viewHeight); }

    static int clampScroll(int scroll, int rows, int viewHeight) {
        return Math.clamp(scroll, 0, maxScroll(rows, viewHeight));
    }

    /** One wheel notch: a row, towards the end for a negative wheel value (wheel down). */
    static int scrollByWheel(int scroll, double wheel, int rows, int viewHeight) {
        if (wheel == 0) return clampScroll(scroll, rows, viewHeight);
        return clampScroll(scroll - (int) Math.signum(wheel) * ROW_HEIGHT, rows, viewHeight);
    }

    /** Scroll that brings a row fully into the window, the least movement from where it is. */
    static int scrollToShow(int row, int scroll, int rows, int viewHeight) {
        int top = row * ROW_HEIGHT, bottom = top + ROW_HEIGHT;
        int next = scroll;
        if (top < next) next = top;
        else if (bottom > next + viewHeight) next = bottom - viewHeight;
        return clampScroll(next, rows, viewHeight);
    }

    /** Index of the row under {@code y}, or -1 outside the list window or past the last row. */
    static int rowAt(double y, int listTop, int viewHeight, int scroll, int rows) {
        if (y < listTop || y >= listTop + viewHeight) return -1;
        int row = (int) Math.floor((y - listTop + scroll) / ROW_HEIGHT);
        return row >= 0 && row < rows ? row : -1;
    }

    static boolean scrollable(int rows, int viewHeight) { return maxScroll(rows, viewHeight) > 0; }

    /** Height of the scrollbar thumb on a track of {@code trackHeight} (never below 6 px, as the HUD lists). */
    static int thumbHeight(int trackHeight, int rows, int viewHeight) {
        return Math.min(trackHeight, HudPanel.thumbHeight(trackHeight, contentHeight(rows), viewHeight));
    }

    /** Top of the thumb for a scroll offset. */
    static int thumbTop(int trackTop, int trackHeight, int scroll, int rows, int viewHeight) {
        int max = maxScroll(rows, viewHeight);
        if (max == 0) return trackTop;
        int travel = trackHeight - thumbHeight(trackHeight, rows, viewHeight);
        return trackTop + Math.round(travel * scroll / (float) max);
    }

    /** Scroll that centres the thumb on the mouse while the bar is pressed or dragged. */
    static int scrollForThumb(double mouseY, int trackTop, int trackHeight, int rows, int viewHeight) {
        int max = maxScroll(rows, viewHeight);
        int thumb = thumbHeight(trackHeight, rows, viewHeight);
        double travel = Math.max(1, trackHeight - thumb);
        double fraction = Math.clamp((mouseY - trackTop - thumb / 2.0) / travel, 0, 1);
        return clampScroll((int) Math.round(fraction * max), rows, viewHeight);
    }
}
