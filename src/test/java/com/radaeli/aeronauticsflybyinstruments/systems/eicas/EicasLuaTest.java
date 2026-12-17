package com.radaeli.aeronauticsflybyinstruments.systems.eicas;

import com.radaeli.aeronauticsflybyinstruments.systems.EicasReading;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData.Page;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData.Widget;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** The layout as a script sees it: counted from 1, and a copy of it is accepted back as it is. */
class EicasLuaTest {
    private static EicasScreenData layout() {
        var arc = Widget.of(EicasWidgetType.ARC, 2, 2).withSources(List.of("stress:1,2,3"))
                .withLabel("N1").withRanges(EicasRanges.custom(80, 95, true));
        return new EicasScreenData(1, 9, List.of(new Page("ENG", List.of(arc)), new Page("", List.of(
                Widget.of(EicasWidgetType.CAS, 0, 0)))), 1, true, EicasScreenData.DisplayMode.NIGHT);
    }

    /** What CC hands over for a Lua table: numbers as Double, arrays as maps keyed 1..n. */
    private static Object lua(Object value) {
        if (value instanceof Map<?, ?> map) {
            Map<Object, Object> copy = new HashMap<>();
            map.forEach((key, item) -> copy.put(key, lua(item)));
            return copy;
        }
        if (value instanceof List<?> list) {
            Map<Object, Object> copy = new HashMap<>();
            for (int index = 0; index < list.size(); index++) copy.put((double) (index + 1), lua(list.get(index)));
            return copy;
        }
        if (value instanceof Integer number) return number.doubleValue();
        return value;
    }

    @Test
    void thePagesAndSlotsCountFromOne() {
        var table = EicasLua.layout(layout());
        assertEquals(2, table.get("activePage"));
        assertEquals(true, table.get("autoPage"));
        assertEquals("night", table.get("mode"));
        var pages = (List<?>) table.get("pages");
        var widget = (Map<?, ?>) ((List<?>) ((Map<?, ?>) pages.get(0)).get("widgets")).get(0);
        assertEquals(3, widget.get("x"), "slot 2 from 0 is 3 from 1");
        assertEquals("arc", widget.get("type"));
        assertEquals("custom", ((Map<?, ?>) widget.get("ranges")).get("mode"));
    }

    @Test
    void aLayoutReadThenWrittenBackIsTheSameLayout() {
        var original = layout();
        var parsed = EicasLua.parse(lua(EicasLua.layout(original)), original);
        assertTrue(parsed.ok(), parsed.error());
        assertEquals(original, parsed.data());
        assertTrue(parsed.data().validate(EicasScreenData.Limits.DEFAULT).ok());
    }

    @Test
    void aWidgetScaleRoundTripsAndABadOneIsRefused() {
        var scaled = layout().withPage(0, new Page("ENG", List.of(Widget.of(EicasWidgetType.READOUT, 0, 0)
                .withScale(150))));
        var table = EicasLua.layout(scaled);
        var widget = (Map<?, ?>) ((List<?>) ((Map<?, ?>) ((List<?>) table.get("pages")).get(0)).get("widgets")).get(0);
        assertEquals(150, widget.get("scale"));
        var parsed = EicasLua.parse(lua(table), layout());
        assertTrue(parsed.ok(), parsed.error());
        assertEquals(scaled, parsed.data());
        var fractional = Map.of("pages", Map.of(1.0, Map.of("widgets", Map.of(1.0, Map.of("type", "bar", "x", 1.0,
                "y", 1.0, "w", 1.0, "h", 1.0, "scale", 1.5)))));
        assertTrue(EicasLua.parse(fractional, layout()).error().contains("scale must be a whole number"));
        var missing = Map.of("pages", Map.of(1.0, Map.of("widgets", Map.of(1.0, Map.of("type", "bar", "x", 1.0,
                "y", 1.0, "w", 1.0, "h", 1.0)))));
        var ok = EicasLua.parse(missing, layout().withActivePage(0));
        assertTrue(ok.ok(), ok.error());
        assertEquals(0, ok.data().pages().getFirst().widgets().getFirst().scale());
    }

    @Test
    void whatIsLeftOutKeepsTheCurrentSettings() {
        Map<String, Object> table = new HashMap<>();
        table.put("pages", Map.of(1.0, Map.of("widgets", Map.of())));
        var parsed = EicasLua.parse(table, layout().withActivePage(0));
        assertTrue(parsed.ok(), parsed.error());
        assertEquals(1, parsed.data().pages().size());
        assertTrue(parsed.data().autoPage());
        assertEquals(EicasScreenData.DisplayMode.NIGHT, parsed.data().mode());
        assertEquals(9, parsed.data().revision(), "the revision is the table's to move");
    }

    @Test
    void whatIsNotALayoutIsRefusedWithAReason() {
        assertFalse(EicasLua.parse("x", layout()).ok());
        assertFalse(EicasLua.parse(Map.of(), layout()).ok());
        assertFalse(EicasLua.parse(Map.of("pages", Map.of()), layout()).ok(), "no pages");
        assertTrue(EicasLua.parse(Map.of("pages", Map.of(2.0, Map.of())), layout()).error().contains("holes"));
        var badWidget = Map.of("pages", Map.of(1.0, Map.of("widgets", Map.of(1.0, Map.of("type", "bar", "x", 1.5,
                "y", 1.0, "w", 1.0, "h", 1.0)))));
        assertTrue(EicasLua.parse(badWidget, layout()).error().contains("whole number"));
        assertTrue(EicasLua.parse(Map.of("pages", Map.of(1.0, Map.of()), "activePage", 3.0), layout()).error()
                .contains("out of range"));
    }

    @Test
    void theSameValidationAsTheEditorRefusesWhatDoesNotFit() {
        var table = lua(EicasLua.layout(layout()));
        var parsed = EicasLua.parse(table, layout());
        var tooMany = parsed.data().withPage(0, new Page("", java.util.Collections.nCopies(40, Widget.of(
                EicasWidgetType.LABEL, 0, 0).withText("A").withHidden(true))));
        assertFalse(tooMany.validate(EicasScreenData.Limits.DEFAULT).ok());
    }

    @Test
    void aReadingLeavesOutWhatIsNotKnown() {
        var known = EicasLua.reading(new EicasReading("ok", "fluid", "Fuel", 0.5f, 500, 1000, "mB", 2));
        assertEquals("caution", known.get("severity"));
        assertEquals(500.0, known.get("value"));
        var none = EicasLua.reading(EicasReading.NO_SOURCE);
        assertFalse(none.containsKey("value"));
        assertFalse(none.containsKey("capacity"));
        assertEquals("none", none.get("severity"));
    }
}
