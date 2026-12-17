package com.radaeli.aeronauticsflybyinstruments.systems.eicas;

import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData.DisplayMode;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData.Limits;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData.Page;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData.Widget;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EicasScreenDataTest {
    private static final Limits LIMITS = Limits.DEFAULT;

    private static EicasScreenData sample() {
        Widget bar = Widget.of(EicasWidgetType.BAR, 0, 0).withSources(List.of("probe:Fuel")).withLabel("FUEL")
                .withRanges(EicasRanges.custom(30, 10, false)).withVertical(false);
        Widget group = Widget.of(EicasWidgetType.BAR_GROUP, 2, 0).withSources(List.of("stress:1,2,3", "speed:4,5,6"))
                .withSubLabels(List.of("N1", "N2"));
        Widget readout = Widget.of(EicasWidgetType.READOUT, 0, 2).withSources(List.of("probe:Battery"))
                .withUnit("%").withDecimals(1);
        Widget cas = Widget.of(EicasWidgetType.CAS, 4, 2).withIncludeGpws(true);
        Widget label = Widget.of(EicasWidgetType.LABEL, 0, 4).withText("ENGINES");
        return new EicasScreenData(1, 7, List.of(new Page("ENG", List.of(bar, group, readout)),
                new Page("SYS", List.of(cas, label))), 1, true, DisplayMode.NIGHT);
    }

    private static CompoundTag widgetTag(String type, int x, int y, int w, int h) {
        CompoundTag tag = new CompoundTag();
        tag.putString("Type", type);
        tag.putInt("X", x);
        tag.putInt("Y", y);
        tag.putInt("W", w);
        tag.putInt("H", h);
        return tag;
    }

    private static CompoundTag screenTag(CompoundTag... widgets) {
        CompoundTag tag = new CompoundTag();
        ListTag pages = new ListTag();
        CompoundTag page = new CompoundTag();
        page.putString("Name", "P");
        ListTag list = new ListTag();
        for (CompoundTag widget : widgets) list.add(widget);
        page.put("Widgets", list);
        pages.add(page);
        tag.put("Pages", pages);
        return tag;
    }

    @Test
    void widgetScaleRoundTripsAndIsValidated() {
        var plain = Widget.of(EicasWidgetType.READOUT, 0, 0);
        var scaled = Widget.of(EicasWidgetType.READOUT, 2, 0).withScale(125);
        var data = EicasScreenData.EMPTY.withPage(0, new Page("P", List.of(plain, scaled)));
        var tag = data.save();
        var widgets = tag.getList("Pages", 10).getCompound(0).getList("Widgets", 10);
        assertFalse(widgets.getCompound(0).contains("Scale"), "auto is not stored");
        assertEquals(125, widgets.getCompound(1).getInt("Scale"));
        var again = EicasScreenData.load(tag, LIMITS);
        assertEquals(0, again.pages().getFirst().widgets().get(0).scale());
        assertEquals(125, again.pages().getFirst().widgets().get(1).scale());
        assertEquals(125, scaled.withLabel("X").withHidden(false).withSize(3, 2).scale(), "with* keep the scale");
        for (int bad : new int[] {40, 310}) {
            assertFalse(EicasScreenData.EMPTY.withPage(0, new Page("P", List.of(plain.withScale(bad))))
                    .validate(LIMITS).ok(), "scale " + bad);
        }
        assertTrue(EicasScreenData.EMPTY.withPage(0, new Page("P", List.of(plain.withScale(0), scaled)))
                .validate(LIMITS).ok());
        var low = widgetTag("readout", 0, 0, 3, 2);
        low.putInt("Scale", 10);
        var high = widgetTag("readout", 4, 0, 3, 2);
        high.putInt("Scale", 999);
        var negative = widgetTag("readout", 8, 0, 3, 2);
        negative.putInt("Scale", -5);
        var loaded = EicasScreenData.load(screenTag(low, high, negative), LIMITS).pages().getFirst().widgets();
        assertEquals(50, loaded.get(0).scale());
        assertEquals(300, loaded.get(1).scale());
        assertEquals(0, loaded.get(2).scale());
    }

    @Test
    void nbtRoundTripKeepsEverything() {
        var data = sample();
        assertTrue(data.validate(LIMITS).ok(), data.validate(LIMITS).reason());
        assertEquals(data, EicasScreenData.load(data.save(), LIMITS));
    }

    @Test
    void versionAndRevisionAreSaved() {
        var tag = sample().save();
        assertEquals(1, tag.getInt("Version"));
        assertEquals(7, tag.getInt("Revision"));
        assertEquals(8, EicasScreenData.load(tag).bumped().revision());
        assertEquals(1, EicasScreenData.load(new CompoundTag()).version());
    }

    @Test
    void anEmptyOrMissingTagLoadsOneEmptyPage() {
        assertEquals(1, EicasScreenData.load(new CompoundTag()).pages().size());
        assertEquals(EicasScreenData.EMPTY, EicasScreenData.load(null));
        assertFalse(EicasScreenData.EMPTY.hasContent());
        assertTrue(sample().hasContent());
    }

    @Test
    void anUnknownTypeIsKeptButHiddenAndSurvivesASave() {
        var tag = screenTag(widgetTag("future_gauge", 0, 0, 2, 2), widgetTag("bar", 3, 0, 1, 1));
        var data = EicasScreenData.load(tag, LIMITS);
        var future = data.pages().getFirst().widgets().getFirst();
        assertEquals("future_gauge", future.type());
        assertTrue(future.hidden());
        assertNull(future.kind());
        assertFalse(data.pages().getFirst().widgets().get(1).hidden());
        assertTrue(data.validate(LIMITS).ok());
        var again = EicasScreenData.load(data.save(), LIMITS);
        assertEquals("future_gauge", again.pages().getFirst().widgets().getFirst().type());
        assertFalse(EicasScreenData.EMPTY.withPage(0, Page.EMPTY.plus(
                new Widget("future_gauge", 0, 0, 1, 1, List.of(), "", "auto", 0, true, EicasRanges.SOURCE, false, "",
                        List.of(), false, 0))).validate(LIMITS).ok(), "an edit may not introduce an unknown type");
    }

    @Test
    void anOverlappingWidgetLoadsHidden() {
        var tag = screenTag(widgetTag("arc", 0, 0, 2, 2), widgetTag("bar", 1, 1, 1, 1), widgetTag("bar", 2, 0, 1, 1));
        var widgets = EicasScreenData.load(tag, LIMITS).pages().getFirst().widgets();
        assertFalse(widgets.get(0).hidden());
        assertTrue(widgets.get(1).hidden());
        assertFalse(widgets.get(2).hidden());
        assertTrue(EicasScreenData.load(tag, LIMITS).validate(LIMITS).ok());
    }

    @Test
    void widgetsOutsideTheGridAreDropped() {
        var tag = screenTag(widgetTag("bar", -1, 0, 1, 1), widgetTag("bar", 11, 0, 2, 1), widgetTag("bar", 0, 0, 0, 1),
                widgetTag("", 0, 0, 1, 1), widgetTag("bar", 11, 11, 1, 1));
        var widgets = EicasScreenData.load(tag, LIMITS).pages().getFirst().widgets();
        assertEquals(2, widgets.size(), "a zero width grows to the type minimum; the rest are out of the grid");
        assertEquals(List.of(0, 11), widgets.stream().map(Widget::x).toList());
        assertEquals(1, EicasScreenData.load(tag, new Limits(2, 6, 32)).pages().getFirst().widgets().size());
    }

    @Test
    void sizesBelowTheTypeMinimumGrowToIt() {
        var widget = EicasScreenData.load(screenTag(widgetTag("arc", 0, 0, 1, 1)), LIMITS).pages().getFirst().widgets().getFirst();
        assertEquals(2, widget.w());
        assertEquals(2, widget.h());
    }

    @Test
    void invalidKeysAndFieldsAreDiscardedOnLoad() {
        CompoundTag tag = widgetTag("bar_group", 0, 0, 4, 2);
        ListTag sources = new ListTag();
        for (String key : List.of("probe:Fuel", "bogus", "", "stress:1,2", "speed:1,2,3", "probe:A;B")) {
            sources.add(StringTag.valueOf(key));
        }
        tag.put("Sources", sources);
        tag.putString("Label", "x".repeat(40));
        tag.putInt("Decimals", 9);
        CompoundTag ranges = new CompoundTag();
        ranges.putString("Mode", "custom");
        ranges.putInt("Caution", 5);
        ranges.putInt("Warning", 50);
        tag.put("Ranges", ranges);
        var widget = EicasScreenData.load(screenTag(tag), LIMITS).pages().getFirst().widgets().getFirst();
        assertEquals(List.of("probe:Fuel", "speed:1,2,3"), widget.sources());
        assertEquals(EicasScreenData.MAX_LABEL, widget.label().length());
        assertEquals(2, widget.decimals());
        assertTrue(widget.ranges().valid(), "out-of-order thresholds fall back to the defaults");
    }

    @Test
    void sourcesBeyondTheTypeMaximumAreTrimmed() {
        CompoundTag tag = widgetTag("bar", 0, 0, 1, 1);
        ListTag sources = new ListTag();
        sources.add(StringTag.valueOf("probe:A"));
        sources.add(StringTag.valueOf("probe:B"));
        tag.put("Sources", sources);
        assertEquals(List.of("probe:A"), EicasScreenData.load(screenTag(tag), LIMITS).pages().getFirst().widgets().getFirst().sources());
    }

    @Test
    void pagesAndWidgetsBeyondTheLimitsAreDropped() {
        CompoundTag tag = new CompoundTag();
        ListTag pages = new ListTag();
        for (int p = 0; p < 9; p++) {
            CompoundTag page = new CompoundTag();
            ListTag list = new ListTag();
            for (int i = 0; i < 40; i++) list.add(widgetTag("label", i % 12, i / 12, 1, 1));
            page.put("Widgets", list);
            pages.add(page);
        }
        tag.put("Pages", pages);
        tag.putInt("Active", 99);
        var data = EicasScreenData.load(tag, LIMITS);
        assertEquals(6, data.pages().size());
        assertEquals(32, data.pages().getFirst().widgets().size());
        assertEquals(5, data.activePage());
        var small = EicasScreenData.load(tag, new Limits(6, 2, 4));
        assertEquals(2, small.pages().size());
        assertEquals(4, small.pages().getFirst().widgets().size());
    }

    @Test
    void validateExplainsWhatIsWrong() {
        var data = sample();
        var tooMany = data.withPage(0, new Page("X", java.util.Collections.nCopies(3, Widget.of(EicasWidgetType.LABEL, 0, 0))));
        assertFalse(tooMany.validate(LIMITS).ok(), "three labels on the same slots overlap");
        assertTrue(tooMany.validate(LIMITS).reason().contains("overlap"));
        assertFalse(data.validate(new Limits(6, 1, 32)).ok());
        assertFalse(data.validate(new Limits(6, 6, 2)).ok());
        assertFalse(data.validate(new Limits(1, 6, 32)).ok(), "a 1-cell cap puts the second widget outside the grid");
        assertFalse(data.withPage(0, data.pages().getFirst().withName("TOOLONG")).validate(LIMITS).ok());
        var badKey = data.withPage(0, Page.EMPTY.plus(Widget.of(EicasWidgetType.BAR, 0, 0).withSources(List.of("nope"))));
        assertTrue(badKey.validate(LIMITS).reason().contains("invalid source"));
        var emptyKey = data.withPage(0, Page.EMPTY.plus(Widget.of(EicasWidgetType.BAR, 0, 0).withSources(List.of(""))));
        assertFalse(emptyKey.validate(LIMITS).ok(), "there is no automatic source on the EICAS");
        var small = data.withPage(0, Page.EMPTY.plus(Widget.of(EicasWidgetType.ARC, 0, 0, 1, 1)));
        assertFalse(small.validate(LIMITS).ok());
        var twoSources = data.withPage(0, Page.EMPTY.plus(Widget.of(EicasWidgetType.BAR, 0, 0).withSources(List.of("probe:A", "probe:B"))));
        assertFalse(twoSources.validate(LIMITS).ok());
        var badRanges = data.withPage(0, Page.EMPTY.plus(Widget.of(EicasWidgetType.BAR, 0, 0)
                .withRanges(EicasRanges.custom(5, 50, false))));
        assertFalse(badRanges.validate(LIMITS).ok());
        assertFalse(data.withPage(0, Page.EMPTY.plus(Widget.of(EicasWidgetType.BAR, 0, 0).withDecimals(3))).validate(LIMITS).ok());
    }

    @Test
    void hiddenWidgetsMayShareSlotsButStayInTheGrid() {
        var data = EicasScreenData.EMPTY.withPage(0, Page.EMPTY
                .plus(Widget.of(EicasWidgetType.BAR, 0, 0))
                .plus(Widget.of(EicasWidgetType.BAR, 0, 0).withHidden(true)));
        assertTrue(data.validate(LIMITS).ok());
    }

    @Test
    void rebasedShiftsOnlyKineticKeys() {
        var moved = sample().rebased(10, -2, 3);
        var group = moved.pages().getFirst().widgets().get(1);
        assertEquals(List.of("stress:11,0,6", "speed:14,3,9"), group.sources());
        assertEquals(List.of("probe:Fuel"), moved.pages().getFirst().widgets().getFirst().sources());
        assertSame(sample().pages().getFirst().widgets().getFirst().sources().getClass(),
                moved.pages().getFirst().widgets().getFirst().sources().getClass());
        var data = sample();
        assertSame(data, data.rebased(0, 0, 0));
        assertEquals(data, moved.rebased(-10, 2, -3));
    }

    @Test
    void witherLeavesTheOriginalAlone() {
        var data = sample();
        var edited = data.withActivePage(0).withAutoPage(false).withMode(DisplayMode.DAY);
        assertEquals(1, data.activePage());
        assertTrue(data.autoPage());
        assertEquals(0, edited.activePage());
        assertEquals(DisplayMode.DAY, edited.mode());
        assertEquals(0, data.withActivePage(-4).activePage());
        assertEquals(1, data.withActivePage(40).activePage());
        assertEquals(data.pages().getFirst().keys(), java.util.Set.of("probe:Fuel", "stress:1,2,3", "speed:4,5,6", "probe:Battery"));
    }

    @Test
    void limitsDefaultToTheConfigDefaults() {
        assertEquals(new Limits(6, 6, 32), Limits.DEFAULT);
        assertEquals(12, Limits.DEFAULT.maxSlots());
        assertEquals(new Limits(1, 1, 1), new Limits(0, -3, 0));
        assertEquals(EicasWidgetType.BAR, EicasWidgetType.byId("bar"));
        assertNull(EicasWidgetType.byId("nope"));
        assertNull(EicasWidgetType.byId(null));
        assertEquals(List.of("bar", "arc", "readout", "bar_group", "cas", "label"),
                new ArrayList<>(List.of(EicasWidgetType.values())).stream().map(EicasWidgetType::id).toList());
        assertEquals(8, EicasWidgetType.BAR_GROUP.maxSources());
        assertEquals(0, EicasWidgetType.CAS.maxSources());
    }
}
