package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.systems.EicasReading;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasLayout;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData;

import java.util.ArrayList;
import java.util.List;

/**
 * What the client knows of one EICAS screen at an instant (built by {@code EicasClient} from the layout and the last
 * readings payload), and its conversion into what {@link EicasDisplayLayout} draws.
 *
 * @param layout     the layout of the screen (all pages)
 * @param activePage the page shown (the readings belong to it)
 * @param readings   per widget index of the active page, the readings of its sources in source order; may be shorter
 *                   than the page (missing widgets read as no source)
 * @param computer   whether an Avionics Computer is on the network (no computer: CAS shows NO COMPUTER)
 * @param cas        the systems CAS messages, sorted (severity, then SystemAlerts order)
 * @param gpws       the active GPWS messages, for CAS widgets that include them
 */
record EicasView(EicasScreenData layout, int activePage, List<List<EicasReading>> readings, boolean computer,
                 List<EicasDisplayLayout.CasLine> cas, List<EicasDisplayLayout.CasLine> gpws) {
    EicasView {
        readings = readings == null ? List.of() : readings;
        cas = cas == null ? List.of() : cas;
        gpws = gpws == null ? List.of() : gpws;
    }

    /** A screen with a layout and nothing read yet. */
    static EicasView waiting(EicasScreenData layout) {
        return new EicasView(layout, layout.activePage(), List.of(), true, List.of(), List.of());
    }

    /** The drawable content for a slot grid (after the screen's rotation): visible widgets of the active page only. */
    EicasDisplayLayout.Content content(int slotsW, int slotsH) {
        int page = Math.max(0, Math.min(layout.pages().size() - 1, activePage));
        var widgets = layout.pages().get(page).widgets();
        var placed = new ArrayList<EicasDisplayLayout.Placed>();
        for (int i = 0; i < widgets.size(); i++) {
            var widget = widgets.get(i);
            if (!EicasLayout.visible(widget, slotsW, slotsH)) continue;
            placed.add(new EicasDisplayLayout.Placed(widget, readingsOf(i, widget)));
        }
        var names = layout.pages().stream().map(EicasScreenData.Page::name).toList();
        return new EicasDisplayLayout.Content(slotsW, slotsH, new EicasDisplayLayout.Header(names, page, layout.autoPage()),
                placed, new EicasDisplayLayout.Cas(computer, cas, gpws));
    }

    private List<EicasReading> readingsOf(int index, EicasScreenData.Widget widget) {
        List<EicasReading> known = index < readings.size() ? readings.get(index) : List.of();
        var out = new ArrayList<EicasReading>(widget.sources().size());
        for (int s = 0; s < widget.sources().size(); s++) {
            out.add(s < known.size() && known.get(s) != null ? known.get(s) : EicasReading.NO_SOURCE);
        }
        return out;
    }
}
