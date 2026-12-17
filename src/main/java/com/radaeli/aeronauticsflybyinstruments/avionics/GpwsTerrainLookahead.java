package com.radaeli.aeronauticsflybyinstruments.avionics;

import com.radaeli.aeronauticsflybyinstruments.sensor.terrain.TerrainColumns;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;
import java.util.OptionalDouble;

/**
 * Looks along the projected flight path in the terrain heightmap, the way a real TAWS looks in its terrain database:
 * every column of a corridor that widens with distance, so a ridge or a tower cannot slip between two rays. The first
 * column whose surface reaches the path (with the same one-block margin as {@link GpwsTerrainPath}) becomes a terrain
 * contact straight ahead, closing at the aircraft's speed; the GPWS then weighs it like any scanner contact.
 *
 * <p>It only adds contacts and never claims coverage: the walk stops at the first unloaded column, and the absence of
 * a contact says nothing about what lies beyond. Pure: the caller passes the columns.
 */
public final class GpwsTerrainLookahead {
    /** Below this horizontal speed (blocks/s) there is no path to follow; the radar altimeter covers what is below. */
    static final double MINIMUM_SPEED = 0.5;
    /** Half the corridor's width at the aircraft, in blocks. */
    static final double BASE_HALF_WIDTH = 2;
    /** How much the half width grows per block of distance ahead. */
    static final double HALF_WIDTH_GROWTH = 0.1;

    private GpwsTerrainLookahead() {}

    /**
     * The nearest terrain the path from {@code origin} with {@code velocity} (blocks/s) meets within
     * {@code horizonSeconds}, no farther than {@code maxDistance} blocks ahead; empty when the path is clear as far as
     * the loaded terrain goes.
     */
    public static Optional<GpwsSample.TerrainContact> scan(TerrainColumns columns, Vec3 origin, Vec3 velocity,
                                                           double horizonSeconds, double maxDistance) {
        if (!finite(origin) || !finite(velocity) || !(horizonSeconds > 0) || !(maxDistance > 0)) {
            return Optional.empty();
        }
        double horizontalSpeed = Math.hypot(velocity.x, velocity.z);
        if (horizontalSpeed < MINIMUM_SPEED) return Optional.empty();
        double forwardX = velocity.x / horizontalSpeed, forwardZ = velocity.z / horizontalSpeed;
        double climbPerBlock = velocity.y / horizontalSpeed;
        double reach = Math.min(maxDistance, horizontalSpeed * horizonSeconds);

        // One block a step along the path and across it, so no column of the corridor is skipped.
        for (int step = 1; step <= (int) Math.ceil(reach); step++) {
            double along = Math.min(step, reach);
            double pathY = origin.y + climbPerBlock * along;
            int halfWidth = (int) Math.floor(BASE_HALF_WIDTH + HALF_WIDTH_GROWTH * along);
            double centerX = origin.x + forwardX * along, centerZ = origin.z + forwardZ * along;
            boolean unknown = false;
            for (int side = -halfWidth; side <= halfWidth; side++) {
                // Across the path: (-forwardZ, forwardX) is the horizontal perpendicular.
                int x = (int) Math.floor(centerX - forwardZ * side);
                int z = (int) Math.floor(centerZ + forwardX * side);
                int surface = columns.surfaceAt(x, z);
                if (surface == TerrainColumns.UNKNOWN) {
                    unknown = true;
                    continue;
                }
                if (surface >= pathY - GpwsTerrainPath.VERTICAL_MARGIN) {
                    double distance = Math.hypot(along, pathY - origin.y);
                    return Optional.of(new GpwsSample.TerrainContact(distance, 0, true,
                            OptionalDouble.of(velocity.length())));
                }
            }
            // Past an unloaded column the corridor is no longer known; stop rather than guess.
            if (unknown) return Optional.empty();
        }
        return Optional.empty();
    }

    private static boolean finite(Vec3 vector) {
        return Double.isFinite(vector.x) && Double.isFinite(vector.y) && Double.isFinite(vector.z);
    }
}
