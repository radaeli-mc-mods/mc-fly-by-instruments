package com.radaeli.aeronauticsflybyinstruments.client;

import org.junit.jupiter.api.Test;

import static com.radaeli.aeronauticsflybyinstruments.client.ModuleVariantPickerLayout.*;
import static org.junit.jupiter.api.Assertions.*;

/** The picker's geometry and list scrolling, in pure integers. */
class ModuleVariantPickerLayoutTest {
    @Test
    void thePanelFitsEveryScreenAndKeepsItsColumnsApart() {
        for (int[] size : new int[][] {{854, 480}, {427, 240}, {320, 180}, {1920, 1080}}) {
            for (boolean toggles : new boolean[] {false, true}) {
                var frame = frame(size[0], size[1], toggles);
                var panel = frame.panel();
                assertTrue(panel.x0() >= 0 && panel.y0() >= 0 && panel.x1() <= size[0] && panel.y1() <= size[1],
                        "inside the screen " + size[0] + "x" + size[1]);
                assertTrue(frame.list().x1() < frame.divider().x0(), "list left of the divider");
                assertTrue(frame.divider().x1() <= frame.viewport().x0(), "divider left of the viewport");
                assertTrue(frame.viewport().y1() <= frame.caption().y0(), "viewport above its caption");
                assertTrue(frame.caption().y1() <= frame.toggles().y0() || !toggles);
                assertTrue(frame.viewport().y1() <= frame.done().y0() && frame.list().y1() <= frame.done().y0());
                assertTrue(frame.viewport().x1() <= panel.x1() && frame.done().y1() <= panel.y1());
                assertTrue(frame.viewport().width() > 0 && frame.viewport().height() > 0);
            }
        }
    }

    @Test
    void thePanelIsCappedOnBigScreensAndCentred() {
        var frame = frame(1920, 1080, true);
        assertEquals(MAX_WIDTH, frame.panel().width());
        assertEquals(MAX_HEIGHT, frame.panel().height());
        assertEquals((1920 - MAX_WIDTH) / 2, frame.panel().x0());
        assertEquals((1080 - MAX_HEIGHT) / 2, frame.panel().y0());
    }

    @Test
    void theToggleRowOnlyTakesRoomWhenThereAreToggles() {
        assertEquals(0, frame(854, 480, false).toggles().height());
        assertEquals(TOGGLE_HEIGHT, frame(854, 480, true).toggles().height());
        assertTrue(frame(854, 480, false).viewport().height() > frame(854, 480, true).viewport().height());
    }

    @Test
    void scrollNeverLeavesTheContent() {
        assertEquals(0, maxScroll(5, 200), "five rows fit in 200 px");
        assertEquals(5 * ROW_HEIGHT - 60, maxScroll(5, 60));
        assertEquals(0, clampScroll(-30, 5, 60));
        assertEquals(maxScroll(5, 60), clampScroll(999, 5, 60));
        assertFalse(scrollable(5, 200));
        assertTrue(scrollable(5, 60));
    }

    @Test
    void theWheelMovesARowAndStopsAtTheEnds() {
        assertEquals(0, scrollByWheel(0, 1, 5, 60), "wheel up at the top");
        assertEquals(ROW_HEIGHT, scrollByWheel(0, -1, 5, 60), "wheel down one row");
        assertEquals(maxScroll(5, 60), scrollByWheel(maxScroll(5, 60), -1, 5, 60));
        assertEquals(ROW_HEIGHT, scrollByWheel(2 * ROW_HEIGHT, 3.5, 5, 60), "wheel up goes back one row");
        assertEquals(30, scrollByWheel(30, 0, 5, 60));
    }

    @Test
    void aSelectedRowIsScrolledIntoViewWithTheLeastMovement() {
        assertEquals(0, scrollToShow(0, 0, 5, 60));
        assertEquals(ROW_HEIGHT, scrollToShow(3, 0, 5, 60), "row 3 ends at 80, window shows 20..80");
        assertEquals(40, scrollToShow(2, 40, 5, 60), "already in view");
        assertEquals(0, scrollToShow(0, 40, 5, 60), "scrolled back up to the first row");
        assertEquals(maxScroll(5, 60), scrollToShow(4, 0, 5, 60));
    }

    @Test
    void aClickFindsTheRowUnderTheMouse() {
        assertEquals(0, rowAt(100, 100, 60, 0, 5));
        assertEquals(1, rowAt(100 + ROW_HEIGHT, 100, 60, 0, 5));
        assertEquals(3, rowAt(100 + 5, 100, 60, 3 * ROW_HEIGHT, 5), "scrolled by three rows");
        assertEquals(-1, rowAt(99, 100, 60, 0, 5), "above the list");
        assertEquals(-1, rowAt(160, 100, 60, 0, 5), "below the list window");
        assertEquals(-1, rowAt(150, 100, 100, 0, 2), "past the last row");
    }

    @Test
    void theThumbTracksTheScrollAndDraggingInvertsIt() {
        int track = 100, rows = 5, view = 60, max = maxScroll(rows, view);
        int thumb = thumbHeight(track, rows, view);
        assertTrue(thumb >= 6 && thumb < track);
        assertEquals(10, thumbTop(10, track, 0, rows, view));
        assertEquals(10 + track - thumb, thumbTop(10, track, max, rows, view));
        assertEquals(0, scrollForThumb(0, 10, track, rows, view), "above the track");
        assertEquals(max, scrollForThumb(500, 10, track, rows, view), "below the track");
        int middle = scrollForThumb(10 + track / 2.0, 10, track, rows, view);
        assertTrue(middle > 0 && middle < max);
        assertEquals(10, thumbTop(10, track, 0, 2, 200), "a list that fits has no thumb travel");
    }
}
