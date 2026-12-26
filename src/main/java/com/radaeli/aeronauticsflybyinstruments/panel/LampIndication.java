package com.radaeli.aeronauticsflybyinstruments.panel;

import com.radaeli.aeronauticsflybyinstruments.avionics.AlertChannel;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemAlertChannel;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemProbeConfig;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * What a lamp or buzzer indicates, in the player's words (plan §5.3), mapped onto the stored
 * module fields (source, alert channel, minimum severity) so saves and the Lua API keep working.
 *
 * <ul>
 *   <li>{@code warning}: Alerta GPWS, red: any function at WARNING.</li>
 *   <li>{@code caution}: Atenção GPWS, amber: any function at CAUTION or above.</li>
 *   <li>{@code inop}: GPWS INOP, amber: the computer reports INOP or cannot be reached.</li>
 *   <li>{@code function:<id>}: one GPWS function; lit red at WARNING, amber at CAUTION.</li>
 *   <li>{@code redstone_link}: receives a Create Redstone Link signal pair.</li>
 *   <li>{@code lua}: controlled directly from CC:Tweaked ({@code setLampState}).</li>
 *   <li>{@code test}: local test signal driven from Lua ({@code setTestSignal}).</li>
 *   <li>{@code system_warning} / {@code system_caution}: any systems alert (Overstress, a System Probe) at WARNING,
 *       or at CAUTION or above.</li>
 *   <li>{@code all_warning} / {@code all_caution}: the same over GPWS and systems together.</li>
 *   <li>{@code system:<id>}: one systems group (overstress, low_fluid, low_energy, low_items); red at WARNING.</li>
 *   <li>{@code probe:<label>}: the System Probes with that label; red at WARNING.</li>
 *   <li>{@code alt_alert}: the altitude alert of the panel's Altimeter Modules (amber): blinks while approaching the
 *       selected altitude, steady after leaving it. A caution-level advisory, not GPWS; lamps only.</li>
 *   <li>{@code low_altitude}: low altitude mode is on (amber, steady). An indication, not an alert; lamps only.</li>
 * </ul>
 * Buzzers choose GPWS, systems or all, each for every alert or only red ones.
 */
public final class LampIndication {
    public static final String WARNING = "warning";
    public static final String CAUTION = "caution";
    public static final String INOP = "inop";
    public static final String FUNCTION = "function:";
    public static final String REDSTONE_LINK = "redstone_link";
    public static final String LUA = "lua";
    public static final String TEST = "test";
    public static final String SYSTEM_WARNING = "system_warning";
    public static final String SYSTEM_CAUTION = "system_caution";
    public static final String ALL_WARNING = "all_warning";
    public static final String ALL_CAUTION = "all_caution";
    public static final String SYSTEM = "system:";
    public static final String PROBE = "probe:";
    public static final String ALT_ALERT = "alt_alert";
    public static final String LOW_ALTITUDE = "low_altitude";
    /**
     * Cable signal of the Avionics Computer, on while low altitude mode is. Outside the {@code gpws.} channels, so
     * buzzers, voices and "any" lamps never follow it.
     */
    public static final String LOW_ALTITUDE_CHANNEL = "mode.low_altitude";
    /** Alert channel the table derives from its Altimeter Modules: severity 1 approaching (blinks), 2 deviation. */
    public static final String ALT_ALERT_CHANNEL = "alt_alert";
    /** Alert channel the table derives from GPWS and systems together. */
    public static final String ALL_CHANNEL = "alert.any";
    public static final String SOURCE_REDSTONE_LINK = "redstone_link";
    public static final String SOURCE_LUA = "lua";
    /** Flip when the Redstone Link mode ships: the scroll cycle and the screen start offering it. */
    public static final boolean REDSTONE_LINK_AVAILABLE = true;

    public enum Color { RED, AMBER }

    private LampIndication() {}

    public static String of(PanelGrid.Module module) {
        return switch (module.outputSource()) {
            case "test" -> TEST;
            case SOURCE_REDSTONE_LINK -> REDSTONE_LINK;
            case SOURCE_LUA -> LUA;
            default -> {
                String channel = module.alertChannel();
                boolean red = module.minimumSeverity() >= 3;
                if (channel.equals("gpws.any")) yield red ? WARNING : CAUTION;
                if (channel.equals(SystemAlertChannel.ANY)) yield red ? SYSTEM_WARNING : SYSTEM_CAUTION;
                if (channel.equals(ALL_CHANNEL)) yield red ? ALL_WARNING : ALL_CAUTION;
                if (channel.equals(ALT_ALERT_CHANNEL)) yield ALT_ALERT;
                if (channel.equals(LOW_ALTITUDE_CHANNEL)) yield LOW_ALTITUDE;
                if (channel.startsWith(SystemAlertChannel.PROBE_PREFIX)) {
                    yield PROBE + channel.substring(SystemAlertChannel.PROBE_PREFIX.length());
                }
                if (channel.startsWith(SystemAlertChannel.PREFIX)) {
                    yield SYSTEM + channel.substring(SystemAlertChannel.PREFIX.length());
                }
                if (channel.equals("gpws." + AlertChannel.SENSOR_FAIL.id())) yield INOP;
                yield FUNCTION + channel.substring("gpws.".length());
            }
        };
    }

    /** Functions a lamp can follow one by one (GPWS INOP has its own indication). */
    public static List<String> functions() {
        List<String> result = new ArrayList<>();
        for (AlertChannel channel : AlertChannel.values()) {
            if (channel != AlertChannel.SENSOR_FAIL) result.add(FUNCTION + channel.id());
        }
        return List.copyOf(result);
    }

    /** Systems groups a lamp can follow one by one. */
    public static List<String> systemFunctions() {
        List<String> result = new ArrayList<>();
        for (SystemAlertChannel channel : SystemAlertChannel.values()) result.add(SYSTEM + channel.id());
        return List.copyOf(result);
    }

    /** Buzzer choices: GPWS, systems and all, each for every alert or for red ones only. */
    public static final List<String> BUZZER_CHOICES = List.of(CAUTION, WARNING, SYSTEM_CAUTION, SYSTEM_WARNING,
            ALL_CAUTION, ALL_WARNING);

    /** Every indication a player may pick for this module type, in screen order. */
    public static List<String> choices(String moduleType) {
        return choices(moduleType, List.of());
    }

    /**
     * Every indication a player may pick, with one {@code probe:<label>} per System Probe label on the network
     * (labels come from the player, so the list is not fixed).
     */
    public static List<String> choices(String moduleType, List<String> probeLabels) {
        if (moduleType.equals("buzzer")) return BUZZER_CHOICES;
        List<String> result = new ArrayList<>(List.of(WARNING, CAUTION, INOP));
        result.addAll(functions());
        result.add(SYSTEM_WARNING);
        result.add(SYSTEM_CAUTION);
        result.addAll(systemFunctions());
        for (String label : probeLabels) {
            if (validProbe(PROBE + label) && !result.contains(PROBE + label)) result.add(PROBE + label);
        }
        result.add(ALT_ALERT);
        result.add(LOW_ALTITUDE);
        result.add(ALL_WARNING);
        result.add(ALL_CAUTION);
        result.add(REDSTONE_LINK);
        result.add(LUA);
        return List.copyOf(result);
    }

    /** Whether a player may pick this one for the module type, whatever labels are on the network now. */
    public static boolean offered(String moduleType, String indication) {
        if (indication == null) return false;
        if (!moduleType.equals("buzzer") && validProbe(indication)) return true;
        return choices(moduleType).contains(indication);
    }

    /** A {@code probe:<label>} whose label a System Probe could carry. */
    public static boolean validProbe(String indication) {
        if (indication == null || !indication.startsWith(PROBE)) return false;
        String label = indication.substring(PROBE.length());
        return !label.isEmpty() && SystemProbeConfig.sanitizeLabel(label).equals(label);
    }

    /** The label of a {@code probe:<label>} indication, or null. */
    public static String probeLabel(String indication) {
        return validProbe(indication) ? indication.substring(PROBE.length()) : null;
    }

    public static boolean available(String indication) {
        return !indication.equals(REDSTONE_LINK) || REDSTONE_LINK_AVAILABLE;
    }

    /** The wrench scroll cycle: the main indications only; anything else restarts at Alerta GPWS. */
    public static String next(String moduleType, String current, int direction) {
        List<String> cycle = new ArrayList<>(moduleType.equals("buzzer") ? BUZZER_CHOICES
                : List.of(WARNING, CAUTION, SYSTEM_WARNING, SYSTEM_CAUTION));
        if (!moduleType.equals("buzzer")) {
            if (REDSTONE_LINK_AVAILABLE) cycle.add(REDSTONE_LINK);
            cycle.add(LUA);
        }
        int index = cycle.indexOf(current);
        if (index < 0) return cycle.getFirst();
        return cycle.get(Math.floorMod(index + (direction < 0 ? -1 : 1), cycle.size()));
    }

    /** Stored fields for an indication: {source, alert channel, minimum severity}. */
    public record Fields(String source, String alertChannel, int minimumSeverity) {}

    public static Optional<Fields> fields(String indication) {
        if (indication == null) return Optional.empty();
        if (indication.equals(WARNING)) return Optional.of(new Fields("gpws", "gpws.any", 3));
        if (indication.equals(CAUTION)) return Optional.of(new Fields("gpws", "gpws.any", 2));
        if (indication.equals(INOP)) return Optional.of(new Fields("gpws", "gpws.sensor_fail", 1));
        if (indication.equals(ALT_ALERT)) return Optional.of(new Fields("gpws", ALT_ALERT_CHANNEL, 1));
        if (indication.equals(LOW_ALTITUDE)) return Optional.of(new Fields("gpws", LOW_ALTITUDE_CHANNEL, 2));
        if (indication.equals(REDSTONE_LINK)) {
            return Optional.of(new Fields(SOURCE_REDSTONE_LINK, "gpws.any", 2));
        }
        if (indication.equals(LUA)) {
            return Optional.of(new Fields(SOURCE_LUA, "gpws.any", 2));
        }
        if (indication.startsWith(FUNCTION) && functions().contains(indication)) {
            return Optional.of(new Fields("gpws", "gpws." + indication.substring(FUNCTION.length()), 2));
        }
        if (indication.equals(SYSTEM_WARNING)) return Optional.of(new Fields("gpws", SystemAlertChannel.ANY, 3));
        if (indication.equals(SYSTEM_CAUTION)) return Optional.of(new Fields("gpws", SystemAlertChannel.ANY, 2));
        if (indication.equals(ALL_WARNING)) return Optional.of(new Fields("gpws", ALL_CHANNEL, 3));
        if (indication.equals(ALL_CAUTION)) return Optional.of(new Fields("gpws", ALL_CHANNEL, 2));
        if (indication.startsWith(SYSTEM) && systemFunctions().contains(indication)) {
            return Optional.of(new Fields("gpws", SystemAlertChannel.PREFIX + indication.substring(SYSTEM.length()), 2));
        }
        if (validProbe(indication)) {
            return Optional.of(new Fields("gpws", SystemAlertChannel.probeChannel(probeLabel(indication)), 2));
        }
        return Optional.empty();
    }

    /**
     * Lens colour. Fixed for the main indications; a single-function lamp is amber at rest and
     * while cautioning, red while warning. {@code severity} is the module's current severity (0-3).
     */
    public static Color color(String indication, int severity) {
        if (indication.equals(WARNING) || indication.equals(TEST) || indication.equals(SYSTEM_WARNING)
                || indication.equals(ALL_WARNING)) return Color.RED;
        if ((indication.startsWith(FUNCTION) || indication.startsWith(SYSTEM) || indication.startsWith(PROBE))
                && severity >= 3) return Color.RED;
        return Color.AMBER;
    }
}
