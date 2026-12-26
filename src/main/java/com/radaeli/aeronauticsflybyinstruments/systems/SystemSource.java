package com.radaeli.aeronauticsflybyinstruments.systems;

import java.util.Objects;

/**
 * One aircraft-systems source as the Avionics Computer (or a Gauge Module) sees it: a Create Speedometer or
 * Stressometer, or a System Probe. Coordinates are relative to whoever gathered it, like {@code AvionicsSensor}.
 *
 * @param type     endpoint type ({@link KineticGaugeEndpoint#SPEEDOMETER}, {@link KineticGaugeEndpoint#STRESSOMETER},
 *                 {@link SystemProbeBlockEntity#TYPE})
 * @param label    the probe's effective label; the gauge's type name is left to the screens ("")
 * @param status   {@link #OK}, {@link #NO_TARGET}, {@link #UNLOADED} or {@link #OTHER_SUBLEVEL}
 * @param kind     {@link #STRESS}, {@link #SPEED}, {@link #FLUID}, {@link #ENERGY} or {@link #NONE}
 * @param ratio    normalized reading (0..1, stress may exceed 1), NaN without a reading
 * @param value    raw reading: stress used (su), rpm, mB or FE; NaN without one
 * @param capacity stress capacity (su), mB or FE; NaN where it does not apply
 * @param severity 0 none, 2 caution, 3 warning, by the source's own limits
 */
public record SystemSource(String type, String label, int x, int y, int z, String status, String kind, double ratio,
                           double value, double capacity, String unit, int severity) {
    public static final String OK = "ok";
    public static final String NO_TARGET = "no_target";
    public static final String UNLOADED = "unloaded";
    public static final String OTHER_SUBLEVEL = "other_sublevel";
    public static final String STRESS = "stress";
    public static final String SPEED = "speed";
    public static final String FLUID = "fluid";
    public static final String ENERGY = "energy";
    public static final String ITEMS = "items";
    public static final String NONE = "none";
    /** A labelled channel of an I/O Port. */
    public static final String IO = "io";

    public SystemSource {
        Objects.requireNonNull(type, "type");
        label = label == null ? "" : label;
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(kind, "kind");
        unit = unit == null ? "" : unit;
        severity = Math.clamp(severity, 0, 3);
    }

    public boolean ok() { return OK.equals(status); }

    public boolean probe() { return SystemProbeBlockEntity.TYPE.equals(type); }

    public boolean io() { return com.radaeli.aeronauticsflybyinstruments.io.IoPortBlockEntity.TYPE.equals(type); }

    /** {@code ratio} and {@code full} are NaN for a channel without a scale. */
    public static SystemSource io(String label, int x, int y, int z, double value, double ratio, double full,
                                  String unit) {
        return new SystemSource(com.radaeli.aeronauticsflybyinstruments.io.IoPortBlockEntity.TYPE, label, x, y, z, OK,
                IO, ratio, value, full, unit, 0);
    }

    /** A source of the same identity whose reading may differ. */
    public boolean sameIdentityAndHealth(SystemSource other) {
        return other != null && type.equals(other.type) && label.equals(other.label) && x == other.x && y == other.y
                && z == other.z && status.equals(other.status) && kind.equals(other.kind);
    }

    /** The same source with its coordinates moved by the offset: relative to another origin. */
    public SystemSource offset(int dx, int dy, int dz) {
        return new SystemSource(type, label, x + dx, y + dy, z + dz, status, kind, ratio, value, capacity, unit,
                severity);
    }

    /** The alert channel this source feeds, or null (a Speedometer feeds none). */
    public SystemAlertChannel channel() {
        return switch (kind) {
            case STRESS -> SystemAlertChannel.OVERSTRESS;
            case FLUID -> SystemAlertChannel.LOW_FLUID;
            case ENERGY -> SystemAlertChannel.LOW_ENERGY;
            case ITEMS -> SystemAlertChannel.LOW_ITEMS;
            default -> null;
        };
    }

    public static SystemSource unavailable(String type, String label, int x, int y, int z, String status) {
        return new SystemSource(type, label, x, y, z, status, NONE, Double.NaN, Double.NaN, Double.NaN, "", 0);
    }

    public static SystemSource stress(String label, int x, int y, int z, KineticGaugeEndpoint.Stress stress) {
        return new SystemSource(KineticGaugeEndpoint.STRESSOMETER, label, x, y, z, OK, STRESS, stress.ratio(),
                stress.used(), stress.capacity(), "su", stress.severity());
    }

    public static SystemSource speed(String label, int x, int y, int z, double rpm) {
        return new SystemSource(KineticGaugeEndpoint.SPEEDOMETER, label, x, y, z, Double.isFinite(rpm) ? OK : NO_TARGET,
                SPEED, KineticGaugeEndpoint.speedRatio(rpm), rpm, KineticGaugeEndpoint.MAX_RPM, "rpm", 0);
    }

    public static SystemSource probe(int x, int y, int z, SystemProbeReading reading, SystemProbeConfig config) {
        String label = config.effectiveLabel(reading.kind());
        if (!reading.ok()) {
            return unavailable(SystemProbeBlockEntity.TYPE, label, x, y, z,
                    reading.status() == SystemProbeReading.Status.UNAVAILABLE ? UNLOADED : NO_TARGET);
        }
        double ratio = reading.ratio();
        return new SystemSource(SystemProbeBlockEntity.TYPE, label, x, y, z, OK,
                switch (reading.kind()) {
                    case ENERGY -> ENERGY;
                    case ITEMS -> ITEMS;
                    default -> FLUID;
                }, ratio, reading.displayAmount(), reading.displayCapacity(), reading.kind().unit(), config.severity(ratio));
    }
}
