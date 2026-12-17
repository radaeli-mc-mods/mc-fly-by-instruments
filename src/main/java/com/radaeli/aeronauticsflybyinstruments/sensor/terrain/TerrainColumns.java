package com.radaeli.aeronauticsflybyinstruments.sensor.terrain;

/**
 * Top of the terrain, column by column: the Y of the first free block above the highest block that stops motion
 * (fluids included, so a lake is terrain). The source is the world's heightmap, which the server keeps and also sends
 * to the clients, so the same lookup works on both sides. It only sees the top of each column: overhangs, ceilings
 * and other contraptions are left to the scanners' rays.
 */
@FunctionalInterface
public interface TerrainColumns {
    /** Returned for a column whose chunk is not loaded: unknown, never clear. */
    int UNKNOWN = Integer.MIN_VALUE;

    /** The surface Y of the column at block {@code x}, {@code z}, or {@link #UNKNOWN}. */
    int surfaceAt(int x, int z);
}
