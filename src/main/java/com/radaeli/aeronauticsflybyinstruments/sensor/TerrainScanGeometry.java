package com.radaeli.aeronauticsflybyinstruments.sensor;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Deterministic ray distributions around the scanner's local forward (+Z) axis. */
public final class TerrainScanGeometry {
    public static final int SIMPLE_RAY_COUNT = 9;
    public static final int MIN_ADVANCED_RAYS = 9;
    public static final int MAX_ADVANCED_RAYS = 81;
    public static final int SIMPLE_APERTURE_DEGREES = 90;
    public static final int DEFAULT_ADVANCED_APERTURE_DEGREES = 90;
    public static final int MIN_APERTURE_DEGREES = 30;
    public static final int MAX_APERTURE_DEGREES = 180;
    private static final double GOLDEN_ANGLE = Math.PI * (3.0 - Math.sqrt(5.0));
    /** Scans in one cycle of the rotating patterns; their rays together form one denser pattern. */
    public static final int INTERLEAVE = 4;

    private TerrainScanGeometry() {}

    public static List<DirectionVector> simpleDirections() {
        return simpleDirections(0);
    }

    /**
     * The simple scanner's rays for scan number {@code phase}: odd scans turn the ring by half its spacing (22.5
     * degrees), so two consecutive scans together look between the rays of either one. The centre ray stays.
     */
    public static List<DirectionVector> simpleDirections(long phase) {
        double halfAngle = Math.toRadians(SIMPLE_APERTURE_DEGREES / 2.0);
        double radial = Math.sin(halfAngle);
        double forward = Math.cos(halfAngle);
        double turn = Math.floorMod(phase, 2L) == 1 ? Math.PI / 8.0 : 0.0;
        List<DirectionVector> result = new ArrayList<>(SIMPLE_RAY_COUNT);
        result.add(new DirectionVector(0.0, 0.0, 1.0));
        for (int index = 0; index < 8; index++) {
            double azimuth = turn + index * Math.PI / 4.0;
            result.add(new DirectionVector(radial * Math.cos(azimuth), radial * Math.sin(azimuth), forward));
        }
        return List.copyOf(result);
    }

    public static int advancedRayCount(int apertureDegrees) {
        validateAperture(apertureDegrees);
        double halfAngle = Math.toRadians(apertureDegrees / 2.0);
        int rays = (int) Math.round(MIN_ADVANCED_RAYS
                + (MAX_ADVANCED_RAYS - MIN_ADVANCED_RAYS) * (1.0 - Math.cos(halfAngle)));
        return Math.clamp(rays, MIN_ADVANCED_RAYS, MAX_ADVANCED_RAYS);
    }

    /** The advanced scanner's fixed pattern: one golden-angle spiral, even over the cone's solid angle. */
    public static List<DirectionVector> advancedDirections(int apertureDegrees) {
        int rayCount = advancedRayCount(apertureDegrees);
        double halfAngle = Math.toRadians(apertureDegrees / 2.0);
        double minCosine = Math.cos(halfAngle);
        List<DirectionVector> result = new ArrayList<>(rayCount);
        result.add(new DirectionVector(0.0, 0.0, 1.0));
        for (int index = 1; index < rayCount; index++) {
            double fraction = (index - 0.5) / (rayCount - 1.0);
            double cosine = 1.0 - fraction * (1.0 - minCosine);
            double radial = Math.sqrt(Math.max(0.0, 1.0 - cosine * cosine));
            double azimuth = (index - 1) * GOLDEN_ANGLE;
            result.add(new DirectionVector(radial * Math.cos(azimuth), radial * Math.sin(azimuth), cosine));
        }
        return List.copyOf(result);
    }

    /**
     * The advanced scanner's rays for scan number {@code phase}, when it remembers its last scans: the
     * {@link #INTERLEAVE} scans of a cycle each take every fourth point of one spiral four times as dense, so together
     * they halve the gaps between rays at the cost of one scan each. A single one of them is a little less even than
     * the fixed pattern of {@link #advancedDirections(int)}, which a scanner without memory keeps. The centre ray
     * stays.
     */
    public static List<DirectionVector> advancedDirections(int apertureDegrees, long phase) {
        int rayCount = advancedRayCount(apertureDegrees);
        double minCosine = Math.cos(Math.toRadians(apertureDegrees / 2.0));
        int offset = (int) Math.floorMod(phase, (long) INTERLEAVE);
        int ring = rayCount - 1;
        double dense = (double) ring * INTERLEAVE;
        List<DirectionVector> result = new ArrayList<>(rayCount);
        result.add(new DirectionVector(0.0, 0.0, 1.0));
        for (int index = 0; index < ring; index++) {
            int point = index * INTERLEAVE + offset;
            double cosine = 1.0 - (point + 0.5) / dense * (1.0 - minCosine);
            double radial = Math.sqrt(Math.max(0.0, 1.0 - cosine * cosine));
            double azimuth = point * GOLDEN_ANGLE;
            result.add(new DirectionVector(radial * Math.cos(azimuth), radial * Math.sin(azimuth), cosine));
        }
        return List.copyOf(result);
    }

    public static void validateAperture(int apertureDegrees) {
        if (apertureDegrees < MIN_APERTURE_DEGREES || apertureDegrees > MAX_APERTURE_DEGREES) {
            throw new IllegalArgumentException("Aperture must be between 30 and 180 degrees");
        }
    }

    /** The scan number for {@code gameTime}: scans run every {@code intervalTicks}, so the phase steps once a scan. */
    public static long phase(long gameTime, int intervalTicks) {
        return Math.floorDiv(gameTime, Math.max(1, intervalTicks));
    }

    /** Half the cone's opening, as the cosine of the widest angle a ray makes with the scanner's forward axis. */
    public static double minimumCosine(boolean advanced, int apertureDegrees) {
        return Math.cos(Math.toRadians((advanced ? apertureDegrees : SIMPLE_APERTURE_DEGREES) / 2.0));
    }

    /** The inverse of {@link #toLevelLocal}: a level-local unit direction in the scanner's right/up/forward frame. */
    public static DirectionVector toScannerLocal(Direction facing, Vec3 levelDirection) {
        Vec3 forward = new Vec3(facing.getStepX(), facing.getStepY(), facing.getStepZ());
        Vec3 up = new Vec3(0, 1, 0);
        Vec3 right = forward.cross(up).normalize();
        return new DirectionVector(levelDirection.dot(right), levelDirection.dot(up), levelDirection.dot(forward));
    }

    /** Maps scanner right/up/forward components into the block's level-local axes. */
    public static Vec3 toLevelLocal(Direction facing, DirectionVector direction) {
        Vec3 forward = new Vec3(facing.getStepX(), facing.getStepY(), facing.getStepZ());
        Vec3 up = new Vec3(0, 1, 0);
        Vec3 right = forward.cross(up).normalize();
        return right.scale(direction.x()).add(up.scale(direction.y())).add(forward.scale(direction.z())).normalize();
    }

    public record DirectionVector(double x, double y, double z) {}
}
