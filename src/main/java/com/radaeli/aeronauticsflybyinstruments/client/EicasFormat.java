package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.systems.EicasReading;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemSource;

import java.util.List;
import java.util.Locale;

/**
 * How an EICAS widget prints a reading: the display unit of the widget ({@code Widget.unit}) over the source's own
 * unit, with the widget's decimals. Client-only formatting (docs/eicas-plan.md §4.3); the server sends raw values.
 *
 * <p>Display units: {@code auto} (the source's: su, rpm, mB, FE, items), {@code %} (the fill ratio), {@code B}
 * (buckets: mB / 1000, fluids only) and {@code kFE} (FE / 1000, energy only). A unit that does not apply to the
 * source falls back to {@code auto}. Large figures shrink to K / M so a readout never overflows its box.
 */
final class EicasFormat {
    static final String AUTO = "auto", PERCENT = "%", BUCKETS = "B", KILO_FE = "kFE";
    /** Display units in the editor's order. */
    static final List<String> UNITS = List.of(AUTO, PERCENT, BUCKETS, KILO_FE);

    private EicasFormat() {}

    /** A display unit that applies to a source kind ({@code auto} and {@code %} always do). */
    static boolean applies(String unit, String kind) {
        return switch (unit) {
            case BUCKETS -> SystemSource.FLUID.equals(kind);
            case KILO_FE -> SystemSource.ENERGY.equals(kind);
            default -> true;
        };
    }

    /** The printed figures and unit of a reading; {@code ----} without one. */
    record Printed(String figures, String unit) {}

    static Printed print(EicasReading reading, String unit, int decimals) {
        if (reading == null || !reading.ok()) return new Printed("----", "");
        String shown = applies(unit, reading.kind()) ? unit : AUTO;
        // An I/O channel without a scale has no percentage.
        if (PERCENT.equals(shown) && SystemSource.IO.equals(reading.kind()) && !Double.isFinite(reading.capacity())) {
            shown = AUTO;
        }
        double value;
        String label;
        switch (shown) {
            case PERCENT -> { value = reading.ratio() * 100.0; label = "%"; }
            case BUCKETS -> { value = reading.value() / 1000.0; label = "B"; }
            case KILO_FE -> { value = reading.value() / 1000.0; label = "KFE"; }
            default -> { value = reading.value(); label = reading.unit(); }
        }
        if (!Double.isFinite(value)) value = reading.ratio() * 100.0;
        return new Printed(figures(value, decimals), label.toUpperCase(Locale.ROOT));
    }

    /** Figures with 0-2 decimals, at most six characters: 12345 stays, 123456 turns into 123K, 1.2M and so on. */
    static String figures(double value, int decimals) {
        int places = Math.max(0, Math.min(2, decimals));
        double magnitude = Math.abs(value);
        String sign = value < 0 ? "-" : "";
        if (magnitude >= 1e8) return sign + Math.round(magnitude / 1e6) + "M";
        if (magnitude >= 1e6) return sign + trim(magnitude / 1e6, 1) + "M";
        if (magnitude >= 1e5) return sign + Math.round(magnitude / 1e3) + "K";
        String text = String.format(Locale.ROOT, "%." + places + "f", magnitude);
        if (text.length() > 6) text = String.format(Locale.ROOT, "%.0f", magnitude);
        return sign + text;
    }

    private static String trim(double value, int places) {
        String text = String.format(Locale.ROOT, "%." + places + "f", value);
        return text.endsWith(".0") ? text.substring(0, text.length() - 2) : text;
    }

    /** Default caption of a widget without a label: the probe label, or a short name of the source kind. */
    static String caption(String label, EicasReading reading) {
        if (label != null && !label.isBlank()) return label.toUpperCase(Locale.ROOT);
        if (reading == null) return "";
        if (!reading.label().isBlank()) return reading.label().toUpperCase(Locale.ROOT);
        return switch (reading.kind()) {
            case SystemSource.STRESS -> "STRESS";
            case SystemSource.SPEED -> "RPM";
            case SystemSource.FLUID -> "FLUID";
            case SystemSource.ENERGY -> "POWER";
            case SystemSource.ITEMS -> "ITEMS";
            default -> "";
        };
    }
}
