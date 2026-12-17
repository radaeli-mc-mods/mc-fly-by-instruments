package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.systems.SystemSource;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasLayout;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData.Page;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasWidgetType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Editor gestures (docs/eicas-plan.md §7) and the presets. */
class EicasEditorModelTest {
    private static EicasEditorModel model(int w, int h) {
        return new EicasEditorModel(EicasScreenData.EMPTY, w, h, EicasScreenData.Limits.DEFAULT);
    }

    @Test
    void dropsRefuseOverlapsAndTheEdge() {
        var m = model(6, 4);
        assertTrue(m.add(EicasWidgetType.ARC, 0, 0));
        assertEquals(0, m.selected());
        assertFalse(m.add(EicasWidgetType.READOUT, 1, 1), "overlaps the arc");
        assertFalse(m.add(EicasWidgetType.ARC, 5, 0), "leaves the grid");
        assertTrue(m.add(EicasWidgetType.READOUT, 2, 0));
        assertEquals(1, m.widgetAt(3, 0));
        assertEquals(0, m.widgetAt(1, 1));
        assertEquals(-1, m.widgetAt(5, 3));
    }

    @Test
    void moveResizeRespectMinimumsAndUndoGoesBackOneStep() {
        var m = model(6, 4);
        m.add(EicasWidgetType.ARC, 0, 0);
        assertFalse(m.resize(0, 0, 0, 1, 1), "an arc is at least 2 x 2");
        assertTrue(m.resize(0, 0, 0, 3, 3));
        assertTrue(m.move(0, 3, 1));
        assertEquals(3, m.widgets().get(0).x());
        m.undo();
        assertEquals(0, m.widgets().get(0).x());
        assertFalse(m.canUndo());
        assertTrue(m.dirty());
    }

    @Test
    void hiddenWidgetsComeBackWhereThereIsRoom() {
        var big = EicasScreenData.Widget.of(EicasWidgetType.BAR_GROUP, 8, 0, 4, 2);
        var data = EicasScreenData.EMPTY.withPages(List.of(new Page("", List.of(big))));
        var m = new EicasEditorModel(data, 6, 4, EicasScreenData.Limits.DEFAULT);
        assertEquals(List.of(0), m.hidden());
        assertTrue(m.unhide(0));
        assertTrue(m.hidden().isEmpty());
        assertTrue(EicasLayout.visible(m.widgets().get(0), 6, 4));
    }

    @Test
    void pagesAddMoveRenameAndKeepOne() {
        var m = model(4, 4);
        assertFalse(m.removePage(0), "the last page stays");
        assertTrue(m.addPage());
        assertEquals(1, m.page());
        m.renamePage(1, "fuel tanks");
        assertEquals("fuel t", m.data().pages().get(1).name());
        assertTrue(m.movePage(1, -1));
        assertEquals(0, m.page(), "the page shown follows the move");
        assertEquals(1, m.result().activePage() + 1);
        for (int i = 0; i < 10; i++) m.addPage();
        assertEquals(EicasScreenData.Limits.DEFAULT.maxPages(), m.data().pages().size());
    }

    @Test
    void presetsFitTheScreenAndAreValid() {
        var sources = List.of(new EicasPresets.Source("speed:0,1,2", "", SystemSource.SPEED),
                new EicasPresets.Source("speed:1,1,2", "", SystemSource.SPEED),
                new EicasPresets.Source("stress:0,0,0", "", SystemSource.STRESS),
                new EicasPresets.Source("probe:Fuel L", "Fuel L", SystemSource.FLUID),
                new EicasPresets.Source("probe:Fuel R", "Fuel R", SystemSource.FLUID),
                new EicasPresets.Source("probe:Batt", "Batt", SystemSource.ENERGY));
        for (int[] size : new int[][]{{2, 2}, {6, 4}, {12, 8}}) {
            var pages = EicasPresets.build(EicasPresets.Preset.AUTO, sources, size[0], size[1]);
            assertEquals(List.of("ENG", "FUEL", "ELEC"), pages.stream().map(Page::name).toList());
            var data = EicasScreenData.EMPTY.withPages(pages);
            assertTrue(data.validate(EicasScreenData.Limits.DEFAULT).ok(), data.validate(EicasScreenData.Limits.DEFAULT).reason());
            for (var page : pages) for (var w : page.widgets()) assertTrue(EicasLayout.visible(w, size[0], size[1]));
        }
        var engines = EicasPresets.build(EicasPresets.Preset.ENGINES, sources, 6, 4).get(0).widgets();
        assertTrue(engines.stream().anyMatch(w -> w.kind() == EicasWidgetType.CAS));
        assertEquals(3, engines.stream().filter(w -> w.kind() == EicasWidgetType.ARC).count(), "an arc per gauge");
        // On a small screen the arcs stop before the CAS loses its 2 x 2.
        var small = EicasPresets.build(EicasPresets.Preset.ENGINES, sources, 4, 2).get(0).widgets();
        assertEquals(1, small.stream().filter(w -> w.kind() == EicasWidgetType.ARC).count());
        var cas = small.stream().filter(w -> w.kind() == EicasWidgetType.CAS).findFirst().orElseThrow();
        assertTrue(cas.w() >= 2 && cas.h() >= 2, "CAS keeps 2 x 2");
    }
}
