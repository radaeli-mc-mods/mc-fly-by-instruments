package com.radaeli.aeronauticsflybyinstruments.fms;

/**
 * Pure navigation arithmetic of the Navigation Display, in the world's horizontal plane. X grows east and Z south
 * (Minecraft), so a bearing is degrees clockwise from north (-Z), 0 inclusive to 360 exclusive, the convention of
 * {@link FmsMountedPose#bearing}. Distances are blocks, speeds blocks per second. {@code NaN} stands for "unknown".
 */
public final class NavMath {
    /** At or below this closing speed (blocks per second) there is no meaningful ETA. */
    public static final double MIN_CLOSING_SPEED = 0.05;

    private NavMath() {}

    /** An angle in degrees folded into 0 (inclusive) to 360 (exclusive). */
    public static double normalizeDegrees(double degrees) {
        double wrapped = degrees % 360;
        if (wrapped < 0) wrapped += 360;
        return wrapped >= 360 ? 0 : wrapped;
    }

    /** Bearing from one world point to another in degrees clockwise from north; 0 for the same point. */
    public static double bearingDegrees(double fromX, double fromZ, double toX, double toZ) {
        if (fromX == toX && fromZ == toZ) return 0;
        return normalizeDegrees(Math.toDegrees(FmsMountedPose.bearing(fromX, fromZ, toX, toZ)));
    }

    /** Horizontal distance between two world points. */
    public static double distance(double fromX, double fromZ, double toX, double toZ) {
        return Math.hypot(toX - fromX, toZ - fromZ);
    }

    /**
     * Signed lateral distance of the aircraft from the course line that runs from the origin through the target:
     * positive when the aircraft is to the right of the course (looking along it), negative to the left. The line
     * extends past both ends. NaN when origin and target coincide (no course).
     */
    public static double crossTrack(double originX, double originZ, double targetX, double targetZ,
                                    double positionX, double positionZ) {
        double courseX = targetX - originX, courseZ = targetZ - originZ;
        double length = Math.hypot(courseX, courseZ);
        if (!(length > 1.0E-6) || !Double.isFinite(positionX) || !Double.isFinite(positionZ)) return Double.NaN;
        double offsetX = positionX - originX, offsetZ = positionZ - originZ;
        // Right of a course direction (dx, dz) is (-dz, dx): north (0, -1) has east (1, 0) on its right.
        return (offsetX * -courseZ + offsetZ * courseX) / length;
    }

    /**
     * Horizontal speed of an aircraft whose Velocity Sensor reads {@code axial} blocks per second along its face,
     * the face pointing along the world normal ({@code normalX}, {@code normalY}, {@code normalZ}). The aircraft is
     * taken to move along that axis, so the horizontal part is the axial speed times the normal's horizontal
     * length. NaN for an unknown reading.
     */
    public static double groundSpeed(double axial, double normalX, double normalZ) {
        if (!Double.isFinite(axial)) return Double.NaN;
        return Math.abs(axial) * Math.hypot(normalX, normalZ);
    }

    /**
     * Speed toward a point, in blocks per second: the horizontal velocity ({@code axial} along the sensor's
     * horizontal normal) projected on the direction to the point. Positive when closing, negative when moving away.
     * NaN when the speed is unknown or the aircraft is on the point.
     */
    public static double closingSpeed(double axial, double normalX, double normalZ, double toPointX, double toPointZ) {
        double distance = Math.hypot(toPointX, toPointZ);
        if (!Double.isFinite(axial) || !(distance > 1.0E-6)) return Double.NaN;
        return axial * (normalX * toPointX + normalZ * toPointZ) / distance;
    }

    /**
     * Seconds to a waypoint at the current closing speed. NaN when the distance or the speed is unknown, when the
     * aircraft is not closing (at or below {@link #MIN_CLOSING_SPEED}, so zero, slow and moving-away alike) or when
     * the waypoint is already reached.
     */
    public static double eta(double distance, double closingSpeed) {
        if (!Double.isFinite(distance) || !Double.isFinite(closingSpeed) || distance < 0
                || closingSpeed <= MIN_CLOSING_SPEED) return Double.NaN;
        return distance / closingSpeed;
    }
}
