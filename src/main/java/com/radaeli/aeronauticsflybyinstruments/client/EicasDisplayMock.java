package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.systems.EicasReading;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemSource;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasRanges;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData.Page;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData.Widget;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasWidgetType;

import java.util.ArrayList;
import java.util.List;

/**
 * Sample data for the EICAS display: the editor's palette thumbnails, the review sheet
 * (blockbench/eicas-screen-tile/display-preview.png) and the layout tests. Never shown as live data.
 */
final class EicasDisplayMock {
    private EicasDisplayMock() {}

    static EicasReading fluid(String label, float ratio, int severity) {
        return new EicasReading("ok", SystemSource.FLUID, label, ratio, ratio * 16000, 16000, "mB", severity);
    }

    static EicasReading energy(String label, float ratio, int severity) {
        return new EicasReading("ok", SystemSource.ENERGY, label, ratio, ratio * 200000, 200000, "FE", severity);
    }

    static EicasReading speed(float rpm) {
        return new EicasReading("ok", SystemSource.SPEED, "", rpm / 256f, rpm, 256, "rpm", 0);
    }

    static EicasReading stress(float ratio) {
        return new EicasReading("ok", SystemSource.STRESS, "", ratio, ratio * 2048, 2048, "su",
                ratio >= 1 ? 3 : ratio >= 0.8f ? 2 : 0);
    }

    static EicasReading io(String label, float ratio) {
        return new EicasReading("ok", SystemSource.IO, label, ratio, ratio * 15, 15, "", 0);
    }

    static final EicasReading NO_DATA = new EicasReading("no_data", SystemSource.FLUID, "FUEL", 0, Double.NaN,
            Double.NaN, "", 0);

    /** A widget with sources keyed by index (the mock never resolves them). */
    static Widget widget(EicasWidgetType type, int x, int y, int w, int h, int sources) {
        var keys = new ArrayList<String>();
        for (int i = 0; i < sources; i++) keys.add("probe:M" + i);
        return Widget.of(type, x, y, w, h).withSources(keys);
    }

    /** The sample reading of each palette thumbnail. */
    static List<EicasReading> sample(EicasWidgetType type) {
        return switch (type) {
            case ARC -> List.of(speed(184));
            case BAR, READOUT -> List.of(fluid("FUEL", 0.68f, 0));
            case BAR_GROUP -> List.of(fluid("L", 0.8f, 0), fluid("C", 0.55f, 0), fluid("R", 0.18f, 2),
                    fluid("AUX", 0.04f, 3));
            default -> List.of();
        };
    }

    /** One widget of the type filling a grid of its default size, with sample data: the palette thumbnail. */
    static EicasView thumbnail(EicasWidgetType type) {
        var w = widget(type, 0, 0, type.defaultW(), type.defaultH(), sample(type).size());
        if (type == EicasWidgetType.BAR_GROUP) w = w.withLabel("FUEL").withSubLabels(List.of("L", "C", "R", "AUX"));
        if (type == EicasWidgetType.LABEL) w = w.withText("ENGINES");
        if (type == EicasWidgetType.ARC) w = w.withLabel("ENG 1").withRanges(EicasRanges.SPEED);
        var data = EicasScreenData.EMPTY.withPages(List.of(new Page("", List.of(w))));
        return new EicasView(data, 0, List.of(sample(type)), true, casSample(), List.of());
    }

    static List<EicasDisplayLayout.CasLine> casSample() {
        return List.of(new EicasDisplayLayout.CasLine("OVERSTRESS", 3, false),
                new EicasDisplayLayout.CasLine("FUEL LOW", 2, true),
                new EicasDisplayLayout.CasLine("AUX LOW", 2, true));
    }

    /** Engines page of a 3 x 2 screen (6 x 4 slots): two arcs, a fuel group and the CAS. */
    static EicasView engines3x2() {
        var widgets = List.of(
                widget(EicasWidgetType.ARC, 0, 0, 2, 2, 1).withLabel("ENG 1").withRanges(EicasRanges.SPEED),
                widget(EicasWidgetType.ARC, 2, 0, 2, 2, 1).withLabel("ENG 2").withRanges(EicasRanges.SPEED),
                widget(EicasWidgetType.CAS, 4, 0, 2, 4, 0),
                widget(EicasWidgetType.BAR_GROUP, 0, 2, 3, 2, 3).withLabel("FUEL")
                        .withSubLabels(List.of("L", "C", "R")),
                widget(EicasWidgetType.READOUT, 3, 2, 1, 1, 1).withLabel("TOT").withUnit(EicasFormat.BUCKETS)
                        .withDecimals(1),
                widget(EicasWidgetType.READOUT, 3, 3, 1, 1, 1).withLabel("BATT").withUnit(EicasFormat.PERCENT));
        var data = EicasScreenData.EMPTY.withPages(List.of(new Page("ENG", widgets), new Page("FUEL", List.of()),
                new Page("ELEC", List.of()))).withAutoPage(true);
        var readings = List.of(List.of(speed(212)), List.of(speed(246)), List.<EicasReading>of(),
                List.of(fluid("L", 0.82f, 0), fluid("C", 0.61f, 0), fluid("R", 0.16f, 2)),
                List.of(fluid("TOT", 0.53f, 0)), List.of(energy("BATT", 0.91f, 0)));
        return new EicasView(data, 0, readings, true, casSample(), List.of());
    }

    /** A 6 x 4 screen (12 x 8 slots): four engines with stress, fuel bars, CAS with GPWS, a label row. */
    static EicasView engines6x4() {
        var widgets = new ArrayList<Widget>();
        var readings = new ArrayList<List<EicasReading>>();
        float[] rpm = {184, 190, 252, 186};
        for (int i = 0; i < 4; i++) {
            widgets.add(widget(EicasWidgetType.ARC, i * 3, 0, 3, 3, 1).withLabel("ENG " + (i + 1))
                    .withRanges(EicasRanges.SPEED));
            readings.add(List.of(speed(rpm[i])));
        }
        for (int i = 0; i < 4; i++) {
            widgets.add(widget(EicasWidgetType.BAR, i * 3, 3, 3, 1, 1).withLabel("STR " + (i + 1)).withVertical(false));
            readings.add(List.of(stress(new float[]{0.42f, 0.47f, 1.08f, 0.39f}[i])));
        }
        widgets.add(widget(EicasWidgetType.BAR_GROUP, 0, 4, 5, 4, 5).withLabel("FUEL")
                .withSubLabels(List.of("L1", "L2", "C", "R2", "R1")).withRanges(EicasRanges.custom(25, 10, false)));
        readings.add(List.of(fluid("L1", 0.85f, 0), fluid("L2", 0.6f, 0), fluid("C", 0.09f, 3), fluid("R2", 0.66f, 0),
                fluid("R1", 0.52f, 0)));
        widgets.add(widget(EicasWidgetType.READOUT, 5, 4, 2, 1, 1).withLabel("TOTAL").withUnit(EicasFormat.BUCKETS));
        readings.add(List.of(fluid("TOT", 0.55f, 0)));
        widgets.add(widget(EicasWidgetType.READOUT, 5, 5, 2, 1, 1).withLabel("BATT").withUnit(EicasFormat.KILO_FE));
        readings.add(List.of(energy("BATT", 0.74f, 0)));
        widgets.add(widget(EicasWidgetType.READOUT, 5, 6, 2, 1, 1).withLabel("HYD"));
        readings.add(List.of(NO_DATA));
        widgets.add(widget(EicasWidgetType.LABEL, 5, 7, 2, 1, 0).withText(""));
        readings.add(List.of());
        widgets.add(widget(EicasWidgetType.CAS, 7, 4, 5, 4, 0).withIncludeGpws(true));
        readings.add(List.of());
        var data = EicasScreenData.EMPTY.withPages(List.of(new Page("ENG", widgets), new Page("FUEL", List.of()),
                new Page("ELEC", List.of()), new Page("HYD", List.of())));
        var cas = new ArrayList<>(casSample());
        cas.add(new EicasDisplayLayout.CasLine("C LOW", 3, false));
        return new EicasView(data, 0, readings, true, cas,
                List.of(new EicasDisplayLayout.CasLine("TERRAIN", 3, false)));
    }

    /** A 6 x 4 screen of text sizes: auto widgets at and above their default size next to set percents. */
    static EicasView scaling6x4() {
        var widgets = new ArrayList<Widget>();
        var readings = new ArrayList<List<EicasReading>>();
        widgets.add(widget(EicasWidgetType.READOUT, 0, 0, 2, 1, 1).withLabel("BATT").withUnit(EicasFormat.PERCENT));
        readings.add(List.of(energy("BATT", 0.91f, 0)));
        widgets.add(widget(EicasWidgetType.READOUT, 0, 1, 2, 1, 1).withLabel("150%").withUnit(EicasFormat.PERCENT)
                .withScale(150));
        readings.add(List.of(energy("BATT", 0.91f, 0)));
        widgets.add(widget(EicasWidgetType.READOUT, 2, 0, 3, 2, 1).withLabel("FUEL").withUnit(EicasFormat.PERCENT));
        readings.add(List.of(fluid("FUEL", 0.07f, 3)));
        widgets.add(widget(EicasWidgetType.READOUT, 5, 0, 3, 2, 1).withLabel("100%").withUnit(EicasFormat.PERCENT)
                .withScale(100));
        readings.add(List.of(fluid("FUEL", 0.07f, 3)));
        widgets.add(widget(EicasWidgetType.LABEL, 8, 0, 4, 1, 0).withText("ENGINES"));
        readings.add(List.of());
        widgets.add(widget(EicasWidgetType.LABEL, 8, 1, 4, 1, 0).withText("FUEL").withScale(200));
        readings.add(List.of());
        widgets.add(widget(EicasWidgetType.ARC, 0, 2, 4, 4, 1).withLabel("ENG 1").withRanges(EicasRanges.SPEED));
        readings.add(List.of(speed(212)));
        widgets.add(widget(EicasWidgetType.BAR, 4, 2, 2, 4, 1).withLabel("HYD"));
        readings.add(List.of(fluid("HYD", 0.64f, 0)));
        widgets.add(widget(EicasWidgetType.BAR, 6, 2, 2, 4, 1).withLabel("75%").withScale(75));
        readings.add(List.of(fluid("HYD", 0.64f, 0)));
        widgets.add(widget(EicasWidgetType.BAR_GROUP, 8, 2, 4, 4, 4).withLabel("TANKS")
                .withSubLabels(List.of("L", "C", "R", "AUX")));
        readings.add(List.of(fluid("L", 0.8f, 0), fluid("C", 0.5f, 0), fluid("R", 0.2f, 2), fluid("AUX", 1f, 0)));
        widgets.add(widget(EicasWidgetType.CAS, 0, 6, 6, 2, 0).withScale(150));
        readings.add(List.of());
        widgets.add(widget(EicasWidgetType.READOUT, 6, 6, 3, 2, 1).withLabel("STR").withUnit(EicasFormat.PERCENT));
        readings.add(List.of(stress(0.86f)));
        widgets.add(widget(EicasWidgetType.READOUT, 9, 6, 3, 2, 1).withLabel("OIL"));
        readings.add(List.of(NO_DATA));
        var data = EicasScreenData.EMPTY.withPages(List.of(new Page("SIZE", widgets)));
        return new EicasView(data, 0, readings, true, casSample(), List.of());
    }

    /** A lone 1x1 tile (2 x 2 slots): four readouts, one in caution, one without data. */
    static EicasView tile1x1() {
        var widgets = List.of(
                widget(EicasWidgetType.READOUT, 0, 0, 1, 1, 1).withLabel("FUEL"),
                widget(EicasWidgetType.READOUT, 1, 0, 1, 1, 1).withLabel("RPM"),
                widget(EicasWidgetType.BAR, 0, 1, 1, 1, 1).withLabel("AUX"),
                widget(EicasWidgetType.READOUT, 1, 1, 1, 1, 1).withLabel("HYD"));
        var data = EicasScreenData.EMPTY.withPages(List.of(new Page("", widgets), new Page("", List.of())));
        return new EicasView(data, 0, List.of(List.of(fluid("FUEL", 0.4f, 0)), List.of(speed(212)),
                List.of(fluid("AUX", 0.21f, 2)), List.of(NO_DATA)), true, List.of(), List.of());
    }

    /** A 2 x 2 screen whose only widget is the CAS, without an Avionics Computer on the network. */
    static EicasView noComputer2x2() {
        var data = EicasScreenData.EMPTY.withPages(List.of(new Page("", List.of(
                widget(EicasWidgetType.CAS, 0, 0, 4, 2, 0),
                widget(EicasWidgetType.BAR_GROUP, 0, 2, 4, 2, 2).withLabel("HYD").withVertical(false)
                        .withSubLabels(List.of("SYS1", "SYS2"))))));
        return new EicasView(data, 0, List.of(List.of(), List.of(fluid("SYS1", 0.7f, 0), fluid("SYS2", 0.3f, 0))),
                false, List.of(), List.of());
    }
}
