package com.radaeli.aeronauticsflybyinstruments.io.axis;

import com.radaeli.aeronauticsflybyinstruments.io.device.DeviceSample;

import java.util.HashMap;
import java.util.Map;

/**
 * Notices the pilot taking a control: a wheel or a typewriter in use, or a lever that is not where it was put. Pure.
 */
final class PilotWatch {
    /** How far from where it was put a control may be and still be where it was put: it moves in steps. */
    private static final double SLACK = 1.01;
    /** What a control moved by a command of this name reads back. */
    private static final Map<String, String> READS = Map.of("position", "position");

    private final Map<AxisOutput, Double> put = new HashMap<>();

    void sent(AxisOutput output, Object value) {
        if (value instanceof Double number && READS.containsKey(output.command())) put.put(output, number);
    }

    boolean took(AxisOutput output, DeviceSample sample) {
        if (Boolean.TRUE.equals(sample.value("in_use").value())) return true;
        Double wanted = put.get(output);
        return wanted != null && sample.value(READS.get(output.command())).value() instanceof Double now
                && Math.abs(now - wanted) > SLACK;
    }

    void forget() {
        put.clear();
    }
}
