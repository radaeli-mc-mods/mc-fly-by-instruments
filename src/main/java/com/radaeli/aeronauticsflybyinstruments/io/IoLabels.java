package com.radaeli.aeronauticsflybyinstruments.io;

import java.util.Locale;

/** Player text on I/O Ports: port names and channel labels. Labels are unique per network, case ignored. */
public final class IoLabels {
    public static final int MAX_LENGTH = 32;

    private IoLabels() {
    }

    /** Trimmed, without control or formatting characters and at most {@link #MAX_LENGTH} long; empty means none. */
    public static String clean(String text) {
        if (text == null) return "";
        StringBuilder result = new StringBuilder();
        text.codePoints()
                .filter(c -> !Character.isISOControl(c) && c != '§' && Character.getType(c) != Character.FORMAT)
                .forEach(result::appendCodePoint);
        String trimmed = result.toString().strip();
        if (trimmed.codePointCount(0, trimmed.length()) > MAX_LENGTH) {
            trimmed = trimmed.substring(0, trimmed.offsetByCodePoints(0, MAX_LENGTH)).strip();
        }
        return trimmed;
    }

    /** The form two labels are compared in. */
    public static String key(String label) {
        return clean(label).toLowerCase(Locale.ROOT);
    }
}
