package com.radaeli.aeronauticsflybyinstruments.io.catalog;

import java.util.Locale;

/**
 * One piece of information an I/O Port reads off its host: the channel id, its unit (may be empty) and the value, a
 * number, a yes/no or a text, or null while the block cannot say.
 */
public record IoValue(String channel, String unit, Object value, boolean failed) {
    public IoValue {
        if (value != null && !(value instanceof Double || value instanceof Boolean || value instanceof String)) {
            throw new IllegalArgumentException("Unsupported value " + value.getClass());
        }
    }

    /** A value, or null for a reading the block cannot give now (not for one that failed). */
    public IoValue(String channel, String unit, Object value) {
        this(channel, unit, value, false);
    }

    public boolean available() {
        return value != null;
    }

    /** The value as a number (yes is 1), or null for a text or an unavailable value. */
    public Double asNumber() {
        if (value instanceof Double number) return number;
        if (value instanceof Boolean flag) return flag ? 1.0 : 0.0;
        return null;
    }

    /** Plain text for tooltips, displays and signs: at most two decimals, the unit after a space. */
    public String format() {
        if (value == null) return "--";
        String text = value instanceof Double number ? number(number) : value.toString();
        return unit.isEmpty() || value instanceof Boolean ? text : text + " " + unit;
    }

    private static String number(double number) {
        if (!Double.isFinite(number)) return "--";
        if (number == Math.rint(number) && Math.abs(number) < 1e12) return Long.toString((long) number);
        String text = String.format(Locale.ROOT, "%.2f", number);
        text = text.replaceAll("0+$", "").replaceAll("\\.$", "");
        return text.equals("-0") ? "0" : text;
    }
}
