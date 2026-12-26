package com.radaeli.aeronauticsflybyinstruments.systems;

/**
 * One systems source read for a screen: what {@link GaugeModuleLogic.Display} shows, plus the raw numbers the EICAS
 * prints.
 *
 * @param status   {@code ok}, {@code no_data} (the source cannot be read) or {@code no_source}
 * @param kind     {@link SystemSource#FLUID}, {@link SystemSource#ENERGY}, {@link SystemSource#ITEMS},
 *                 {@link SystemSource#STRESS}, {@link SystemSource#SPEED}, {@link SystemSource#IO} or
 *                 {@link SystemSource#NONE}
 * @param label    probe label, blank otherwise
 * @param ratio    fill, 0 or more (stress may exceed 1); {@link GaugeModuleLogic.Display} clamps it to 1
 * @param value    raw reading (su, rpm, mB, FE, items); NaN without one
 * @param capacity capacity in the same unit; NaN where it does not apply
 * @param unit     unit of value and capacity, blank without a reading
 * @param severity 0, 2 or 3
 */
public record EicasReading(String status, String kind, String label, float ratio, double value, double capacity,
                           String unit, int severity) {
    public static final EicasReading NO_SOURCE = new EicasReading("no_source", SystemSource.NONE, "", 0,
            Double.NaN, Double.NaN, "", 0);

    public EicasReading {
        status = status == null ? "no_source" : status;
        kind = kind == null ? SystemSource.NONE : kind;
        label = label == null ? "" : label;
        ratio = Float.isFinite(ratio) ? Math.max(ratio, 0f) : 0f;
        unit = unit == null ? "" : unit;
        severity = Math.clamp(severity, 0, 3);
    }

    public boolean ok() { return "ok".equals(status); }

    public EicasReading withSeverity(int value) {
        return new EicasReading(status, kind, label, ratio, this.value, capacity, unit, value);
    }

    /** The bar-face view of this reading, as the Gauge Module shows it. */
    public GaugeModuleLogic.Display toDisplay() {
        return new GaugeModuleLogic.Display(status, kind, label, ratio, severity);
    }

    /** Whether a client still showing {@code other} would look wrong (value counts when it changes the printed text). */
    public boolean differsVisibly(EicasReading other) {
        return other == null || toDisplay().differsVisibly(other.toDisplay())
                || !unit.equals(other.unit) || Double.compare(value, other.value) != 0
                || Double.compare(capacity, other.capacity) != 0;
    }
}
