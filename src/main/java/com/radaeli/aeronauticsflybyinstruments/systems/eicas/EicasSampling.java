package com.radaeli.aeronauticsflybyinstruments.systems.eicas;

import com.radaeli.aeronauticsflybyinstruments.systems.EicasReading;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemAlertChannel;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemAlerts;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemReadings;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemSource;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData.Widget;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * What the server tells the clients about one screen (docs/eicas-plan.md §6.1): the readings of the visible widgets of
 * the active page and the CAS lists. Pure: the table gathers the sources and the alerts, this resolves, compares and
 * decides when to send.
 */
public final class EicasSampling {
    private EicasSampling() {}

    /** An unchanged sample is still repeated this often, so a player who just came into range gets it. */
    public static final int HEARTBEAT_TICKS = 40;

    /** One CAS message; {@code acknowledged} lists it steady instead of blinking (systems alerts only). */
    public record CasMessage(String text, int severity, boolean acknowledged) {
        public CasMessage {
            text = text == null ? "" : text;
            severity = Math.clamp(severity, 0, 3);
        }
    }

    /**
     * The CAS inputs of one sample.
     *
     * @param computer whether an Avionics Computer is on the network (false: the CAS shows NO COMPUTER)
     * @param systems  the systems messages, sorted
     * @param gpws     the active GPWS messages, sorted
     */
    public record Cas(boolean computer, List<CasMessage> systems, List<CasMessage> gpws) {
        public static final Cas NO_COMPUTER = new Cas(false, List.of(), List.of());

        public Cas {
            systems = systems == null ? List.of() : List.copyOf(systems);
            gpws = gpws == null ? List.of() : List.copyOf(gpws);
        }
    }

    /**
     * One screen as sent.
     *
     * @param readings per widget index of the active page, the readings of its sources in source order; empty for a
     *                 widget that is not drawn or reads nothing
     * @param decimals per widget index, the decimals the widget prints (what makes a value change visible)
     */
    public record Sample(int revision, int activePage, List<List<EicasReading>> readings, List<Integer> decimals,
                         Cas cas) {
        public Sample {
            readings = readings == null ? List.of() : List.copyOf(readings);
            decimals = decimals == null ? List.of() : List.copyOf(decimals);
            cas = cas == null ? Cas.NO_COMPUTER : cas;
        }

        public boolean computer() { return cas.computer(); }
        public List<CasMessage> systems() { return cas.systems(); }
        public List<CasMessage> gpws() { return cas.gpws(); }
    }

    /**
     * Resolves the active page of a screen. Only widgets inside the {@code slotsW x slotsH} grid are read (the grid
     * after the screen's rotation), so a widget hidden by the size costs nothing; each reading goes through the
     * widget's ranges.
     */
    public static Sample build(EicasScreenData data, int slotsW, int slotsH, List<SystemSource> sources, Cas cas) {
        var widgets = data.page().widgets();
        List<List<EicasReading>> readings = new ArrayList<>(widgets.size());
        List<Integer> decimals = new ArrayList<>(widgets.size());
        for (int index = 0; index < widgets.size(); index++) {
            Widget widget = widgets.get(index);
            decimals.add(widget.decimals());
            if (!EicasLayout.visible(widget, slotsW, slotsH) || !widget.kind().usesSources()) {
                readings.add(List.of());
                continue;
            }
            List<EicasReading> read = new ArrayList<>(widget.sources().size());
            for (String key : widget.sources()) read.add(widget.ranges().apply(SystemReadings.resolve(key, sources)));
            readings.add(read);
        }
        return new Sample(data.revision(), data.activePage(), readings, decimals, cas);
    }

    /** Whether a client still showing {@code shown} would look wrong against {@code next}. */
    public static boolean differsVisibly(Sample shown, Sample next) {
        if (shown == null) return true;
        if (shown.revision() != next.revision() || shown.activePage() != next.activePage()
                || !shown.cas().equals(next.cas()) || shown.readings().size() != next.readings().size()) return true;
        for (int index = 0; index < next.readings().size(); index++) {
            var before = shown.readings().get(index);
            var after = next.readings().get(index);
            if (before.size() != after.size()) return true;
            int places = index < next.decimals().size() ? next.decimals().get(index) : 2;
            for (int source = 0; source < after.size(); source++) {
                if (readingDiffers(before.get(source), after.get(source), places)) return true;
            }
        }
        return false;
    }

    /** {@link EicasReading#differsVisibly} with the figures compared the way the widget prints them. */
    static boolean readingDiffers(EicasReading shown, EicasReading next, int decimals) {
        if (!shown.toDisplay().differsVisibly(next.toDisplay()) && shown.unit().equals(next.unit())
                && shown.severity() == next.severity()) {
            return !same(shown.value(), next.value(), decimals) || !same(shown.capacity(), next.capacity(), decimals);
        }
        return true;
    }

    private static boolean same(double first, double second, int decimals) {
        if (Double.isNaN(first) || Double.isNaN(second)) return Double.isNaN(first) && Double.isNaN(second);
        double scale = Math.pow(10, Math.max(0, Math.min(EicasScreenData.MAX_DECIMALS, decimals)));
        return Math.round(first * scale) == Math.round(second * scale);
    }

    /** Whether to send {@code next} now: it looks different from what the clients have, or the heartbeat is due. */
    public static boolean due(Sample shown, long shownAt, Sample next, long now) {
        return shown == null || now - shownAt >= HEARTBEAT_TICKS || differsVisibly(shown, next);
    }

    // ---- CAS ---------------------------------------------------------------------------------------------------

    /** The CAS message of a systems alert: {@code OVERSTRESS}, or {@code <LABEL> LOW} for a probe. */
    public static String message(SystemAlerts.Alert alert) {
        if (alert.channel() == SystemAlertChannel.OVERSTRESS) return "OVERSTRESS";
        return alert.label().toUpperCase(Locale.ROOT) + " LOW";
    }

    /**
     * The systems messages of the computer's evaluation: the alerts are already ordered by severity, then overstress
     * first, then label; the sort here is stable, so that order is kept within a severity.
     */
    public static List<CasMessage> systemMessages(SystemAlerts.Evaluation evaluation) {
        return systemMessages(evaluation, id -> false);
    }

    /** As {@link #systemMessages(SystemAlerts.Evaluation)}, with the alerts the pilot acknowledged marked. */
    public static List<CasMessage> systemMessages(SystemAlerts.Evaluation evaluation,
                                                  java.util.function.Predicate<String> acknowledged) {
        List<CasMessage> messages = new ArrayList<>();
        for (var alert : evaluation.alerts()) {
            messages.add(new CasMessage(message(alert), alert.severity(), acknowledged.test(alert.id())));
        }
        messages.sort((a, b) -> Integer.compare(b.severity(), a.severity()));
        return messages;
    }

    /** GPWS channel ids in the order they list at equal severity, with their CAS text. */
    private static final List<String[]> GPWS_TEXT = List.of(
            new String[]{"pull_up", "PULL UP"}, new String[]{"terrain", "TERRAIN"},
            new String[]{"too_low", "TOO LOW"}, new String[]{"sink_rate", "SINK RATE"},
            new String[]{"dont_sink", "DONT SINK"}, new String[]{"bank_angle", "BANK ANGLE"},
            new String[]{"sensor_fail", "SENSOR FAIL"});

    /**
     * The active GPWS messages. {@code severities} maps the channel names on the cable ({@code gpws.pull_up}, ...) to
     * their severity; the aggregates and the unknown channels are not messages.
     */
    public static List<CasMessage> gpwsMessages(Map<String, Integer> severities) {
        List<CasMessage> messages = new ArrayList<>();
        for (String[] entry : GPWS_TEXT) {
            int severity = severities.getOrDefault("gpws." + entry[0], 0);
            if (severity > 0) messages.add(new CasMessage(entry[1], severity, false));
        }
        messages.sort((a, b) -> Integer.compare(b.severity(), a.severity()));
        return messages;
    }

    /** Whether any widget of the active page that is drawn is a CAS list (what makes the computer worth asking). */
    public static boolean showsCas(EicasScreenData data, int slotsW, int slotsH) {
        return data.page().widgets().stream().anyMatch(widget -> EicasLayout.visible(widget, slotsW, slotsH)
                && widget.kind() == EicasWidgetType.CAS);
    }

    /** Whether any drawn CAS list of the active page asks for the GPWS messages. */
    public static boolean showsGpws(EicasScreenData data, int slotsW, int slotsH) {
        return data.page().widgets().stream().anyMatch(widget -> EicasLayout.visible(widget, slotsW, slotsH)
                && widget.kind() == EicasWidgetType.CAS && widget.includeGpws());
    }
}
