package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.systems.SystemSource;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasLayout;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasRanges;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData.Page;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData.Widget;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasWidgetType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Ready-made pages for the EICAS editor (docs/eicas-plan.md §7), pure and sized to the screen: what does not fit is
 * left out, never squeezed below a widget's minimum.
 * <ul>
 *   <li>{@link Preset#ENGINES}: an arc per Speedometer, then per Stressometer, and the CAS list in what is left;</li>
 *   <li>{@link Preset#FUEL}: the fluid probes in a bar group, then a readout per probe;</li>
 *   <li>{@link Preset#ELECTRICAL}: the same with the energy probes;</li>
 *   <li>{@link Preset#AUTO}: one page per group that has sources (ENG, FUEL, ELEC, ITEMS).</li>
 * </ul>
 */
final class EicasPresets {
    enum Preset { ENGINES, FUEL, ELECTRICAL, AUTO;
        String id() { return name().toLowerCase(Locale.ROOT); }
    }

    /** A source the screen can read: its key, display label and kind ({@link SystemSource} kinds). */
    record Source(String key, String label, String kind) {}

    private EicasPresets() {}

    static List<Page> build(Preset preset, List<Source> sources, int slotsW, int slotsH) {
        return switch (preset) {
            case ENGINES -> List.of(engines(sources, slotsW, slotsH));
            case FUEL -> List.of(probes("FUEL", "FUEL", of(sources, SystemSource.FLUID), slotsW, slotsH));
            case ELECTRICAL -> List.of(probes("ELEC", "POWER", of(sources, SystemSource.ENERGY), slotsW, slotsH));
            case AUTO -> {
                var pages = new ArrayList<Page>();
                if (!of(sources, SystemSource.SPEED).isEmpty() || !of(sources, SystemSource.STRESS).isEmpty()) {
                    pages.add(engines(sources, slotsW, slotsH));
                }
                if (!of(sources, SystemSource.FLUID).isEmpty()) {
                    pages.add(probes("FUEL", "FUEL", of(sources, SystemSource.FLUID), slotsW, slotsH));
                }
                if (!of(sources, SystemSource.ENERGY).isEmpty()) {
                    pages.add(probes("ELEC", "POWER", of(sources, SystemSource.ENERGY), slotsW, slotsH));
                }
                if (!of(sources, SystemSource.ITEMS).isEmpty()) {
                    pages.add(probes("ITEMS", "ITEMS", of(sources, SystemSource.ITEMS), slotsW, slotsH));
                }
                if (pages.isEmpty()) pages.add(engines(sources, slotsW, slotsH));
                yield pages;
            }
        };
    }

    static List<Source> of(List<Source> sources, String kind) {
        return sources.stream().filter(s -> kind.equals(s.kind())).toList();
    }

    private static Page engines(List<Source> sources, int slotsW, int slotsH) {
        var page = new Packer(slotsW, slotsH);
        // Keep room for the CAS (2 x 2) when the screen has more than one arc's worth of slots.
        boolean cas = slotsW * slotsH >= 8;
        int index = 1;
        for (var kind : List.of(SystemSource.SPEED, SystemSource.STRESS)) {
            for (var source : of(sources, kind)) {
                if (cas && page.free() - 4 < 4) break;
                var arc = Widget.of(EicasWidgetType.ARC, 0, 0, 2, 2).withSources(List.of(source.key()))
                        .withRanges(EicasRanges.defaultFor(source.key()))
                        .withLabel(kind.equals(SystemSource.SPEED) ? "ENG " + index++ : label(source, "STR"));
                page.place(arc);
            }
        }
        if (cas) page.placeLargest(Widget.of(EicasWidgetType.CAS, 0, 0, 2, 2));
        return new Page("ENG", page.widgets);
    }

    private static Page probes(String name, String title, List<Source> probes, int slotsW, int slotsH) {
        var page = new Packer(slotsW, slotsH);
        var group = probes.subList(0, Math.min(8, probes.size()));
        if (group.size() >= 2 && slotsW >= 2) {
            int w = Math.min(slotsW, Math.max(2, group.size())), h = Math.min(slotsH, 2);
            var subs = group.stream().map(s -> label(s, "").substring(0, Math.min(4, label(s, "").length()))).toList();
            page.place(Widget.of(EicasWidgetType.BAR_GROUP, 0, 0, w, h).withLabel(title)
                    .withSources(group.stream().map(Source::key).toList()).withSubLabels(subs));
        }
        for (var probe : probes) {
            if (!page.place(Widget.of(EicasWidgetType.READOUT, 0, 0, Math.min(2, slotsW), 1)
                    .withSources(List.of(probe.key())).withLabel(label(probe, title)))) break;
        }
        return new Page(name, page.widgets);
    }

    private static String label(Source source, String fallback) {
        String label = source.label() == null || source.label().isBlank() ? fallback : source.label();
        return label.toUpperCase(Locale.ROOT);
    }

    /** Row-by-row packing of widgets at the first place they fit. */
    private static final class Packer {
        final int slotsW, slotsH;
        final List<Widget> widgets = new ArrayList<>();

        Packer(int slotsW, int slotsH) {
            this.slotsW = slotsW;
            this.slotsH = slotsH;
        }

        int free() {
            int used = widgets.stream().mapToInt(w -> w.w() * w.h()).sum();
            return slotsW * slotsH - used;
        }

        boolean place(Widget widget) {
            for (int y = 0; y + widget.h() <= slotsH; y++) {
                for (int x = 0; x + widget.w() <= slotsW; x++) {
                    var candidate = widget.withPosition(x, y);
                    if (EicasLayout.canPlace(new Page("", widgets), candidate, -1, slotsW, slotsH)) {
                        widgets.add(candidate);
                        return true;
                    }
                }
            }
            return false;
        }

        /** Places the widget as large as it goes (largest area first, at the first place that fits). */
        void placeLargest(Widget widget) {
            for (int area = slotsW * slotsH; area > 0; area--) {
                for (int w = slotsW; w >= 1; w--) {
                    if (area % w != 0) continue;
                    int h = area / w;
                    if (h > slotsH || w < widget.kind().minW() || h < widget.kind().minH()) continue;
                    if (place(widget.withSize(w, h))) return;
                }
            }
        }
    }
}
