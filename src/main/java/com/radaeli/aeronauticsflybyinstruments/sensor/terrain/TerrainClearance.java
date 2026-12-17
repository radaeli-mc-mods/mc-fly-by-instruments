package com.radaeli.aeronauticsflybyinstruments.sensor.terrain;

/**
 * How a patch of terrain sits against the aircraft's altitude, as the terrain map colours it: red at or above the
 * aircraft, amber within {@link #AMBER_BELOW} blocks below it, green within {@link #GREEN_BELOW}, nothing further
 * down, and unknown where no chunk is loaded.
 */
public enum TerrainClearance {
    UNKNOWN, NONE, GREEN, AMBER, RED;

    public static final int GREEN_BELOW = 50;
    public static final int AMBER_BELOW = 20;

    /** Classifies the terrain surface {@code surfaceY} against {@code referenceY}, the aircraft's altitude. */
    public static TerrainClearance of(double referenceY, int surfaceY) {
        if (surfaceY == TerrainColumns.UNKNOWN || !Double.isFinite(referenceY)) return UNKNOWN;
        double clearance = referenceY - surfaceY;
        if (clearance <= 0) return RED;
        if (clearance < AMBER_BELOW) return AMBER;
        if (clearance < GREEN_BELOW) return GREEN;
        return NONE;
    }
}
