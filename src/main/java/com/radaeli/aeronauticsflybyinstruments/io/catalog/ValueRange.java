package com.radaeli.aeronauticsflybyinstruments.io.catalog;

/** The lowest and the highest value a channel reaches. Fills in the input side of a remap. */
public record ValueRange(double min, double max) {
    public static final ValueRange REDSTONE = new ValueRange(0, 15);

    public ValueRange {
        if (!Double.isFinite(min) || !Double.isFinite(max) || min >= max) {
            throw new IllegalArgumentException("Invalid range " + min + " to " + max);
        }
    }
}
