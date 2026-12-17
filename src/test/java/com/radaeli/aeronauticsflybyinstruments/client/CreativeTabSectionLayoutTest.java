package com.radaeli.aeronauticsflybyinstruments.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.radaeli.aeronauticsflybyinstruments.client.CreativeTabSectionLayout.Banner;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CreativeTabSectionLayoutTest {
    private static final String E = "";

    private static CreativeTabSectionLayout.Result<String> layout(List<String> items, Map<String, Integer> sections,
            int count) {
        return CreativeTabSectionLayout.layout(items, item -> sections.getOrDefault(item, -1), count, E);
    }

    @Test
    void eachSectionGetsABannerRowAndIsPaddedToFullRows() {
        var items = new ArrayList<String>();
        var sections = new java.util.HashMap<String, Integer>();
        for (int i = 0; i < 5; i++) { items.add("a" + i); sections.put("a" + i, 0); }
        for (int i = 0; i < 10; i++) { items.add("b" + i); sections.put("b" + i, 1); }
        var result = layout(items, sections, 2);
        // a: banner row 0, items row 1; b: banner row 2, items rows 3-4.
        assertEquals(List.of(new Banner(0, 0), new Banner(1, 2)), result.banners());
        assertEquals(5 * 9, result.slots().size());
        assertEquals(Collections.nCopies(9, E), result.slots().subList(0, 9), "banner row is empty");
        assertEquals(List.of("a0", "a1", "a2", "a3", "a4", E, E, E, E), result.slots().subList(9, 18));
        assertEquals(Collections.nCopies(9, E), result.slots().subList(18, 27));
        assertEquals("b0", result.slots().get(27));
        assertEquals("b9", result.slots().get(36));
        assertEquals(Collections.nCopies(8, E), result.slots().subList(37, 45));
    }

    @Test
    void aFullRowNeedsNoPadding() {
        var items = new ArrayList<String>();
        var sections = new java.util.HashMap<String, Integer>();
        for (int i = 0; i < 9; i++) { items.add("a" + i); sections.put("a" + i, 0); }
        assertEquals(18, layout(items, sections, 1).slots().size());
    }

    @Test
    void sectionsFollowSectionOrderAndKeepItemOrderInside() {
        var result = layout(List.of("b1", "a1", "b2", "a2"), Map.of("a1", 0, "a2", 0, "b1", 1, "b2", 1), 2);
        assertEquals(List.of("a1", "a2"), result.slots().subList(9, 11));
        assertEquals(List.of("b1", "b2"), result.slots().subList(27, 29));
    }

    @Test
    void emptySectionsGetNoBannerAndLooseItemsGoLast() {
        var result = layout(List.of("x", "a1", "y"), Map.of("a1", 1), 3);
        assertEquals(List.of(new Banner(1, 0)), result.banners());
        assertEquals(List.of("x", "y"), result.slots().subList(18, 20));
        assertEquals(20, result.slots().size());
    }

    @Test
    void noItemsNoSlots() {
        var result = layout(List.of(), Map.of(), 5);
        assertTrue(result.slots().isEmpty());
        assertTrue(result.banners().isEmpty());
    }
}
