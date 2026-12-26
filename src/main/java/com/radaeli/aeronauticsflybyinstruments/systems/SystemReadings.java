package com.radaeli.aeronauticsflybyinstruments.systems;

import java.util.List;

/**
 * Resolves a source key ({@link GaugeModuleLogic} keys) against the sources of a network into an
 * {@link EicasReading}. The Gauge Module and the EICAS both read through here, so they always agree. Pure.
 *
 * <p>The automatic key {@code ""} is a Gauge Module concept ({@link GaugeModuleLogic#display}); here it resolves to
 * {@link EicasReading#NO_SOURCE}.
 */
public final class SystemReadings {
    private SystemReadings() {}

    public static EicasReading resolve(String key, List<SystemSource> sources) {
        if (key == null || key.isEmpty()) return EicasReading.NO_SOURCE;
        if (key.startsWith(GaugeModuleLogic.PROBE)) return probe(key.substring(GaugeModuleLogic.PROBE.length()), sources);
        if (key.startsWith(GaugeModuleLogic.IO)) return port(key.substring(GaugeModuleLogic.IO.length()), sources);
        boolean stress = key.startsWith(GaugeModuleLogic.STRESS);
        boolean speed = key.startsWith(GaugeModuleLogic.SPEED);
        if (!stress && !speed) return EicasReading.NO_SOURCE;
        int[] position = GaugeModuleLogic.position(key.substring((stress ? GaugeModuleLogic.STRESS
                : GaugeModuleLogic.SPEED).length()));
        if (position == null) return EicasReading.NO_SOURCE;
        String type = stress ? KineticGaugeEndpoint.STRESSOMETER : KineticGaugeEndpoint.SPEEDOMETER;
        for (SystemSource source : sources) {
            if (!source.type().equals(type) || source.x() != position[0] || source.y() != position[1]
                    || source.z() != position[2]) continue;
            if (!source.ok()) {
                return new EicasReading("no_data", stress ? SystemSource.STRESS : SystemSource.SPEED, "", 0,
                        Double.NaN, Double.NaN, "", 0);
            }
            return new EicasReading("ok", source.kind(), "", (float) source.ratio(), source.value(),
                    source.capacity(), source.unit(), source.severity());
        }
        return EicasReading.NO_SOURCE;
    }

    /** The I/O channel with the label (any case). Two ports with one label (merged networks) read as no data. */
    private static EicasReading port(String label, List<SystemSource> sources) {
        List<SystemSource> found = sources.stream().filter(s -> s.io() && s.label().equalsIgnoreCase(label)).toList();
        if (found.isEmpty()) return EicasReading.NO_SOURCE;
        SystemSource source = found.getFirst();
        if (found.size() > 1 || !source.ok()) {
            return new EicasReading("no_data", SystemSource.IO, source.label(), 0, Double.NaN, Double.NaN, "", 0);
        }
        return new EicasReading("ok", SystemSource.IO, source.label(), (float) source.ratio(), source.value(),
                source.capacity(), source.unit(), 0);
    }

    /**
     * Every probe with the label (any case) adds up; the worst severity counts. Fluid, energy and item probes sharing
     * a label are summed apart from each other: the first kind counts.
     */
    private static EicasReading probe(String label, List<SystemSource> sources) {
        double amount = 0, capacity = 0;
        int severity = 0;
        boolean found = false, read = false;
        String kind = SystemSource.NONE;
        String unit = "";
        String spelled = label;
        for (SystemSource source : sources) {
            if (!source.probe() || !source.label().equalsIgnoreCase(label)) continue;
            if (!found) spelled = source.label();
            found = true;
            if (!source.ok()) continue;
            read = true;
            if (kind.equals(SystemSource.NONE)) {
                kind = source.kind();
                unit = source.unit();
            }
            if (!source.kind().equals(kind)) continue;
            amount += source.value();
            capacity += source.capacity();
            severity = Math.max(severity, source.severity());
        }
        if (!found) return EicasReading.NO_SOURCE;
        if (!read) return new EicasReading("no_data", SystemSource.NONE, spelled, 0, Double.NaN, Double.NaN, "", 0);
        float ratio = capacity > 0 ? (float) (amount / capacity) : 0f;
        return new EicasReading("ok", kind, spelled, ratio, amount, capacity, unit, severity);
    }
}
