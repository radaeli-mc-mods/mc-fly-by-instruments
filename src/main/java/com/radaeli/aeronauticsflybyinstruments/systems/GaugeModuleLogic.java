package com.radaeli.aeronauticsflybyinstruments.systems;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * What a Gauge Module shows: one systems source picked by the player, read as a fill bar. Pure: the table gathers the
 * sources (coordinates relative to itself) and this resolves the pick.
 *
 * <p>A pick is a key: {@code ""} follows the first source on the network; {@code probe:<label>} every System Probe
 * with that label (their amounts add up, the worst severity counts); {@code stress:x,y,z} or {@code speed:x,y,z} one
 * Stressometer or Speedometer, by its position relative to the table that holds the gauge.
 */
public final class GaugeModuleLogic {
    private GaugeModuleLogic() {}

    public static final String AUTO = "";
    public static final String PROBE = "probe:";
    public static final String STRESS = "stress:";
    public static final String SPEED = "speed:";
    public static final int MAX_KEY_LENGTH = 64;
    /** Bar changes smaller than this are not sent to the clients. */
    public static final float SYNC_STEP = 0.01f;

    /** One source a gauge may follow, as the screen lists it. {@code label} is blank for kinetic gauges. */
    public record Option(String key, String label, String kind, String status) {}

    /**
     * The gauge face now.
     *
     * @param status   {@code ok}, {@code no_data} (the source cannot be read) or {@code no_source}
     * @param kind     {@link SystemSource#FLUID}, {@link SystemSource#ENERGY}, {@link SystemSource#STRESS},
     *                 {@link SystemSource#SPEED} or {@link SystemSource#NONE}
     * @param label    probe label, blank otherwise
     * @param ratio    bar fill, 0..1
     * @param severity 0, 2 or 3
     */
    public record Display(String status, String kind, String label, float ratio, int severity) {
        public static final Display NO_SOURCE = new Display("no_source", SystemSource.NONE, "", 0, 0);

        public Display {
            status = status == null ? "no_source" : status;
            kind = kind == null ? SystemSource.NONE : kind;
            label = label == null ? "" : label;
            ratio = Float.isFinite(ratio) ? Math.clamp(ratio, 0f, 1f) : 0f;
            severity = Math.clamp(severity, 0, 3);
        }

        public boolean ok() { return status.equals("ok"); }

        /** Whether a client still showing {@code other} would look wrong. */
        public boolean differsVisibly(Display other) {
            return other == null || !status.equals(other.status) || !kind.equals(other.kind)
                    || !label.equals(other.label) || severity != other.severity
                    || Math.abs(ratio - other.ratio) >= SYNC_STEP;
        }
    }

    public static boolean validKey(String key) {
        if (key == null || key.length() > MAX_KEY_LENGTH) return false;
        if (key.isEmpty()) return true;
        if (key.startsWith(PROBE)) {
            String label = key.substring(PROBE.length());
            return !label.isEmpty() && SystemProbeConfig.sanitizeLabel(label).equals(label);
        }
        if (key.startsWith(STRESS)) return position(key.substring(STRESS.length())) != null;
        if (key.startsWith(SPEED)) return position(key.substring(SPEED.length())) != null;
        return false;
    }

    public static String key(SystemSource source) {
        if (source.probe()) return PROBE + source.label();
        String prefix = KineticGaugeEndpoint.STRESSOMETER.equals(source.type()) ? STRESS : SPEED;
        return prefix + source.x() + "," + source.y() + "," + source.z();
    }

    /** Every source on the network, once per probe label, in {@link SystemSources#ORDER}. */
    public static List<Option> options(List<SystemSource> sources) {
        Map<String, Option> result = new LinkedHashMap<>();
        Map<String, String> labels = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (SystemSource source : sources.stream().sorted(SystemSources.ORDER).toList()) {
            if (source.probe()) {
                if (source.label().isBlank()) continue;
                String label = labels.computeIfAbsent(source.label(), ignored -> source.label());
                String key = PROBE + label;
                Option previous = result.get(key);
                String kind = previous != null && !previous.kind().equals(SystemSource.NONE) ? previous.kind()
                        : source.kind();
                String status = previous != null && previous.status().equals(SystemSource.OK) ? SystemSource.OK
                        : source.status();
                result.put(key, new Option(key, label, kind, status));
            } else {
                result.putIfAbsent(key(source), new Option(key(source), "", source.kind(), source.status()));
            }
        }
        return List.copyOf(result.values());
    }

    /** What a gauge following {@code key} shows now. */
    public static Display display(String key, List<SystemSource> sources) {
        if (key == null || key.isEmpty()) {
            List<Option> options = options(sources);
            if (options.isEmpty()) return Display.NO_SOURCE;
            return display(options.getFirst().key(), sources);
        }
        if (key.startsWith(PROBE)) return probe(key.substring(PROBE.length()), sources);
        boolean stress = key.startsWith(STRESS);
        int[] position = position(key.substring((stress ? STRESS : SPEED).length()));
        if (position == null) return Display.NO_SOURCE;
        String type = stress ? KineticGaugeEndpoint.STRESSOMETER : KineticGaugeEndpoint.SPEEDOMETER;
        for (SystemSource source : sources) {
            if (!source.type().equals(type) || source.x() != position[0] || source.y() != position[1]
                    || source.z() != position[2]) continue;
            if (!source.ok()) return new Display("no_data", stress ? SystemSource.STRESS : SystemSource.SPEED, "", 0, 0);
            return new Display("ok", source.kind(), "", (float) source.ratio(), source.severity());
        }
        return Display.NO_SOURCE;
    }

    private static Display probe(String label, List<SystemSource> sources) {
        double amount = 0, capacity = 0;
        int severity = 0;
        boolean found = false, read = false;
        String kind = SystemSource.NONE;
        String spelled = label;
        for (SystemSource source : sources) {
            if (!source.probe() || !source.label().equalsIgnoreCase(label)) continue;
            if (!found) spelled = source.label();
            found = true;
            if (!source.ok()) continue;
            read = true;
            if (kind.equals(SystemSource.NONE)) kind = source.kind();
            // Fluid and energy probes sharing a label are summed apart from each other: the first kind counts.
            if (!source.kind().equals(kind)) continue;
            amount += source.value();
            capacity += source.capacity();
            severity = Math.max(severity, source.severity());
        }
        if (!found) return Display.NO_SOURCE;
        if (!read) return new Display("no_data", SystemSource.NONE, spelled, 0, 0);
        float ratio = capacity > 0 ? (float) (amount / capacity) : 0f;
        return new Display("ok", kind, spelled, ratio, severity);
    }

    static int[] position(String text) {
        String[] parts = text.split(",", -1);
        if (parts.length != 3) return null;
        int[] result = new int[3];
        try {
            for (int index = 0; index < 3; index++) result[index] = Integer.parseInt(parts[index].trim());
        } catch (NumberFormatException exception) {
            return null;
        }
        return result;
    }

    /** Short gauge-face text: the percentage, or a dash without a reading. */
    public static String percent(Display display) {
        return display.ok() ? String.format(Locale.ROOT, "%.0f%%", display.ratio() * 100) : "---";
    }

    /** Keys that name the same pick, ignoring a probe label's case. */
    public static boolean sameKey(String first, String second) {
        if (first == null || second == null) return false;
        if (first.startsWith(PROBE) && second.startsWith(PROBE)) return first.equalsIgnoreCase(second);
        return first.equals(second);
    }

    /** Options with the current pick kept in the list even when its source left the network. */
    public static List<Option> withCurrent(List<Option> options, String current) {
        if (current == null || current.isEmpty() || options.stream().anyMatch(o -> sameKey(o.key(), current))) {
            return options;
        }
        List<Option> result = new ArrayList<>(options);
        String label = current.startsWith(PROBE) ? current.substring(PROBE.length()) : "";
        String kind = current.startsWith(STRESS) ? SystemSource.STRESS
                : current.startsWith(SPEED) ? SystemSource.SPEED : SystemSource.NONE;
        result.add(new Option(current, label, kind, "missing"));
        return List.copyOf(result);
    }
}
