package com.radaeli.aeronauticsflybyinstruments.client;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

/**
 * Lays the creative tab grid out in sections: an empty row (the banner) before each section with items, then the
 * section's items padded with empty slots to a full row of 9. Items in no section (added to the tab by another mod)
 * go last, without a banner, so they never disappear. Pure: the client feeds it the menu's stacks.
 */
public final class CreativeTabSectionLayout {
    public static final int COLUMNS = 9;

    /** A banner over grid row {@code row} titled by section {@code section}. */
    public record Banner(int section, int row) {}

    /** The laid-out grid (a multiple of 9 long) and its banners, top to bottom. */
    public record Result<T>(List<T> slots, List<Banner> banners) {}

    /**
     * @param items     the tab's items in tab order
     * @param sectionOf section index of an item, or -1 for none
     * @param sections  number of sections
     * @param empty     the empty slot value
     */
    public static <T> Result<T> layout(List<T> items, ToIntFunction<T> sectionOf, int sections, T empty) {
        List<List<T>> bySection = new ArrayList<>();
        for (int i = 0; i < sections; i++) bySection.add(new ArrayList<>());
        List<T> loose = new ArrayList<>();
        for (T item : items) {
            int section = sectionOf.applyAsInt(item);
            if (section >= 0 && section < sections) bySection.get(section).add(item);
            else loose.add(item);
        }
        List<T> slots = new ArrayList<>();
        List<Banner> banners = new ArrayList<>();
        for (int i = 0; i < sections; i++) {
            var sectionItems = bySection.get(i);
            if (sectionItems.isEmpty()) continue;
            banners.add(new Banner(i, slots.size() / COLUMNS));
            pad(slots, COLUMNS, empty);
            slots.addAll(sectionItems);
            pad(slots, (COLUMNS - sectionItems.size() % COLUMNS) % COLUMNS, empty);
        }
        slots.addAll(loose);
        return new Result<>(List.copyOf(slots), List.copyOf(banners));
    }

    private static <T> void pad(List<T> slots, int count, T empty) {
        for (int i = 0; i < count; i++) slots.add(empty);
    }

    private CreativeTabSectionLayout() {}
}
