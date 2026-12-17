package com.radaeli.aeronauticsflybyinstruments.systems;

import java.util.Locale;
import java.util.Optional;

/**
 * The aircraft-systems alerts of the Avionics Computer. They live apart from the GPWS functions
 * ({@link com.radaeli.aeronauticsflybyinstruments.avionics.AlertChannel}): terrain and engines never share a channel.
 * Each publishes {@code system.<id>} on the cable network as a severity (0 none, 2 caution, 3 warning).
 */
public enum SystemAlertChannel {
    /** Any Create Stressometer on the network is overstressed (warning) or at 90% of its capacity (caution). */
    OVERSTRESS("overstress"),
    /** A System Probe reading a fluid crossed its thresholds. */
    LOW_FLUID("low_fluid"),
    /** A System Probe reading stored energy crossed its thresholds. */
    LOW_ENERGY("low_energy"),
    /** A System Probe reading an inventory (items mode) crossed its thresholds. */
    LOW_ITEMS("low_items");

    public static final String PREFIX = "system.";
    /** Highest severity of every system alert. */
    public static final String ANY = PREFIX + "any";
    /** One System Probe label: {@code system.probe:<label>}. */
    public static final String PROBE_PREFIX = PREFIX + "probe:";

    private final String id;

    SystemAlertChannel(String id) { this.id = id; }

    public String id() { return id; }

    /** Cable network channel name. */
    public String channel() { return PREFIX + id; }

    public static Optional<SystemAlertChannel> byId(String id) {
        if (id == null) return Optional.empty();
        String wanted = id.toLowerCase(Locale.ROOT);
        for (SystemAlertChannel channel : values()) {
            if (channel.id.equals(wanted) || channel.name().toLowerCase(Locale.ROOT).equals(wanted)) {
                return Optional.of(channel);
            }
        }
        return Optional.empty();
    }

    public static String probeChannel(String label) { return PROBE_PREFIX + label; }
}
