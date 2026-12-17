package com.radaeli.aeronauticsflybyinstruments.systems.eicas;

import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData.Page;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData.Widget;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EicasLayoutTest {
    private static Widget w(EicasWidgetType type, int x, int y, int width, int height) {
        return Widget.of(type, x, y, width, height);
    }

    @Test
    void aCellIsTwoSlotsPerAxis() {
        assertEquals(new EicasLayout.Slots(2, 2), EicasLayout.slots(1, 1));
        assertEquals(new EicasLayout.Slots(12, 12), EicasLayout.slots(6, 6));
        assertEquals(new EicasLayout.Slots(6, 4), EicasLayout.slots(3, 2));
    }

    @Test
    void aQuarterTurnSwapsWidthAndHeight() {
        assertEquals(new EicasLayout.Slots(4, 6), EicasLayout.slots(3, 2, 1));
        assertEquals(new EicasLayout.Slots(6, 4), EicasLayout.slots(3, 2, 2));
        assertEquals(new EicasLayout.Slots(4, 6), EicasLayout.slots(3, 2, 3));
        assertEquals(new EicasLayout.Slots(4, 6), EicasLayout.slots(3, 2, -1));
    }

    @Test
    void collisionIsOverlapOfSlotsNotTouching() {
        var a = w(EicasWidgetType.BAR, 0, 0, 2, 2);
        assertTrue(EicasLayout.collides(a, w(EicasWidgetType.BAR, 1, 1, 2, 2)));
        assertFalse(EicasLayout.collides(a, w(EicasWidgetType.BAR, 2, 0, 1, 1)));
        assertFalse(EicasLayout.collides(a, w(EicasWidgetType.BAR, 0, 2, 1, 1)));
        assertTrue(EicasLayout.collides(a, a));
    }

    @Test
    void pageCollisionSkipsTheMovedWidgetItselfAndHiddenOnes() {
        var page = new Page("A", List.of(w(EicasWidgetType.BAR, 0, 0, 1, 1), w(EicasWidgetType.BAR, 2, 0, 1, 1).withHidden(true)));
        assertFalse(EicasLayout.collides(page, w(EicasWidgetType.BAR, 0, 0, 1, 1), 0), "moving a widget over itself");
        assertTrue(EicasLayout.collides(page, w(EicasWidgetType.BAR, 0, 0, 1, 1), -1));
        assertFalse(EicasLayout.collides(page, w(EicasWidgetType.BAR, 2, 0, 1, 1), -1), "hidden widgets do not block");
    }

    @Test
    void typesHaveMinimumSizes() {
        assertFalse(EicasLayout.sizeAllowed(w(EicasWidgetType.ARC, 0, 0, 1, 2)));
        assertTrue(EicasLayout.sizeAllowed(w(EicasWidgetType.ARC, 0, 0, 2, 2)));
        assertFalse(EicasLayout.sizeAllowed(w(EicasWidgetType.BAR_GROUP, 0, 0, 1, 1)));
        assertFalse(EicasLayout.sizeAllowed(w(EicasWidgetType.CAS, 0, 0, 2, 1)));
        assertTrue(EicasLayout.sizeAllowed(w(EicasWidgetType.LABEL, 0, 0, 1, 1)));
        for (EicasWidgetType type : EicasWidgetType.values()) {
            assertTrue(type.defaultW() >= type.minW() && type.defaultH() >= type.minH(), type.id());
        }
    }

    @Test
    void canPlaceChecksSizeBoundsAndCollisions() {
        var page = new Page("A", List.of(w(EicasWidgetType.ARC, 0, 0, 2, 2)));
        assertFalse(EicasLayout.canPlace(page, w(EicasWidgetType.BAR, 1, 1, 1, 1), -1, 4, 4));
        assertTrue(EicasLayout.canPlace(page, w(EicasWidgetType.BAR, 2, 0, 1, 1), -1, 4, 4));
        assertFalse(EicasLayout.canPlace(page, w(EicasWidgetType.BAR, 4, 0, 1, 1), -1, 4, 4), "outside the grid");
        assertFalse(EicasLayout.canPlace(page, w(EicasWidgetType.ARC, 2, 2, 1, 1), -1, 4, 4), "below the minimum");
        assertTrue(EicasLayout.canPlace(page, w(EicasWidgetType.ARC, 0, 0, 2, 2), 0, 4, 4));
    }

    @Test
    void widgetsThatDoNotFitAreHiddenNotDeletedAndComeBackWhenTheScreenGrows() {
        var near = w(EicasWidgetType.BAR, 0, 0, 1, 2);
        var far = w(EicasWidgetType.READOUT, 4, 4, 2, 1);
        var page = new Page("A", List.of(near, far));
        assertEquals(List.of(near, far), EicasLayout.visibleWidgets(page, 6, 6));
        assertEquals(List.of(near), EicasLayout.visibleWidgets(page, 4, 4));
        assertEquals(List.of(far), EicasLayout.hiddenWidgets(page, 4, 4));
        assertEquals(List.of(1), EicasLayout.hiddenIndices(page, 4, 4));
        assertEquals(2, page.widgets().size(), "still in the layout");
        assertEquals(List.of(near, far), EicasLayout.visibleWidgets(page, 6, 6));
    }

    @Test
    void rotatingMayHideWhatNoLongerFits() {
        var wide = w(EicasWidgetType.BAR_GROUP, 2, 0, 4, 2);
        var page = new Page("A", List.of(wide));
        var landscape = EicasLayout.slots(3, 2, 0); // 6x4
        var portrait = EicasLayout.slots(3, 2, 1);  // 4x6
        assertTrue(EicasLayout.visible(wide, landscape.width(), landscape.height()));
        assertFalse(EicasLayout.visible(wide, portrait.width(), portrait.height()));
        assertEquals(List.of(wide), EicasLayout.hiddenWidgets(page, portrait.width(), portrait.height()));
    }

    @Test
    void flaggedAndUnknownWidgetsAreNeverVisible() {
        assertFalse(EicasLayout.visible(w(EicasWidgetType.BAR, 0, 0, 1, 1).withHidden(true), 12, 12));
        var unknown = new Widget("future", 0, 0, 1, 1, List.of(), "", "auto", 0, true, EicasRanges.SOURCE, false, "",
                List.of(), false, 0);
        assertFalse(EicasLayout.visible(unknown, 12, 12));
        assertTrue(EicasLayout.sizeAllowed(unknown));
    }
}
