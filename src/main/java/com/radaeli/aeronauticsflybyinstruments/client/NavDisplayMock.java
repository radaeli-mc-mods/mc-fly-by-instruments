package com.radaeli.aeronauticsflybyinstruments.client;

import java.util.ArrayList;
import java.util.List;

/**
 * Sample flight for the preview images and the layout tests: the four waypoints of the design study (PISTA, TORRE,
 * MINA, VILA) seen from an aircraft flying toward the first one, a little right of the captured course. The game
 * does not use it: the table draws the server's feed.
 */
final class NavDisplayMock {
    /** Waypoints in world X/Z, and the aircraft, the course origin and its heading. */
    private static final String[] NAMES = {"Pista", "Torre", "Mina", "Vila"};
    private static final double[][] POINTS = {{0, -620}, {520, -940}, {980, -330}, {430, 240}};
    static final double X = 40, Z = 60, ORIGIN_X = -20, ORIGIN_Z = 140, HEADING = 352, GROUND_SPEED = 14;

    private NavDisplayMock() {}

    static NavDisplayState sample(NavDisplayState.Mode mode, boolean northUp, int range) {
        List<NavDisplayState.Waypoint> waypoints = new ArrayList<>();
        for (int i = 0; i < NAMES.length; i++) {
            double dx = POINTS[i][0] - X, dz = POINTS[i][1] - Z;
            waypoints.add(new NavDisplayState.Waypoint(NAMES[i], bearing(dx, dz), Math.hypot(dx, dz), i == 0));
        }
        double cx = POINTS[0][0] - ORIGIN_X, cz = POINTS[0][1] - ORIGIN_Z, length = Math.hypot(cx, cz);
        double course = bearing(cx, cz);
        // Positive when the aircraft is right of the line from the origin to the waypoint: the offset along the
        // course's right-hand normal (-dz, dx), which is east for a course to the north.
        double ax = X - ORIGIN_X, az = Z - ORIGIN_Z;
        double crossTrack = (ax * -cz + az * cx) / length;
        var active = waypoints.get(0);
        double closing = GROUND_SPEED * Math.cos(Math.toRadians(active.bearing() - HEADING));
        return new NavDisplayState(NavDisplayState.Status.OK, mode, northUp, range, HEADING, waypoints, course,
                crossTrack, 25, GROUND_SPEED, active.distance() / closing);
    }

    static NavDisplayState rose() {
        return sample(NavDisplayState.Mode.ROSE, false, 1000);
    }

    /** Degrees clockwise from north (-Z). */
    static double bearing(double dx, double dz) {
        return (Math.toDegrees(Math.atan2(dx, -dz)) + 360) % 360;
    }
}
