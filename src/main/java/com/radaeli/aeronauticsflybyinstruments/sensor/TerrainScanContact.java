package com.radaeli.aeronauticsflybyinstruments.sensor;

/**
 * One block-collision return, expressed in the scanner's right/up/forward frame. {@code rayIndex} is the ray of the
 * scan that saw it (the rays turn from scan to scan, so the direction is in the components, not the index);
 * {@code ageTicks} is 0 for a return of the latest scan and how long ago it was seen for one the scanner remembers.
 */
public record TerrainScanContact(int rayIndex, double distance, double directionX, double directionY,
                                 double directionZ, int ageTicks) {
    public TerrainScanContact(int rayIndex, double distance, double directionX, double directionY,
                              double directionZ) {
        this(rayIndex, distance, directionX, directionY, directionZ, 0);
    }
}
