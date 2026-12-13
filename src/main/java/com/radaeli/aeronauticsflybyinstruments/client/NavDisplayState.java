package com.radaeli.aeronauticsflybyinstruments.client;

import java.util.List;

/**
 * What the Navigation Display shows at one instant: the contract between the server feed (Attitude Reference Unit,
 * FMS and Velocity Sensor on the table's network, through the client feed) and {@link NavDisplayLayout}. Previews
 * and tests build it from {@link NavDisplayMock}; the layout does not know the difference.
 *
 * <p>Angles are degrees clockwise from north (-Z), 0..360, the convention of
 * {@code FmsMountedPose.bearing} converted to degrees. Distances are horizontal, in blocks. {@code NaN} stands for
 * a missing reading and is drawn as dashes.
 *
 * @param status         {@link Status#NO_DATA} draws the red HDG flag and no rose
 * @param mode           ROSE (HSI) or ARC (map)
 * @param northUp        ARC only: north at the top instead of the heading
 * @param rangeBlocks    ARC scale: distance from the aircraft to the outer ring (250 / 500 / 1000 / 2000)
 * @param heading        aircraft heading
 * @param waypoints      FMS waypoints with bearing and distance from the aircraft, the active one flagged; empty
 *                       without an FMS
 * @param course         course captured from where the waypoint was selected to the waypoint (direct-to); NaN
 *                       without a captured course: no course pointer or CDI
 * @param crossTrack     lateral distance from the captured course line, positive when the aircraft is right of it
 *                       (the CDI bar then sits left of the aircraft: fly left); NaN without a course
 * @param blocksPerDot   CDI sensitivity: blocks of cross-track per dot (10 / 25 / 50), five dots each side
 * @param groundSpeed    horizontal speed in blocks per second; NaN without a Velocity Sensor
 * @param etaSeconds     time to the active waypoint at the current ground speed; NaN when unknown or not closing
 */
record NavDisplayState(Status status, Mode mode, boolean northUp, int rangeBlocks, double heading,
                       List<Waypoint> waypoints, double course, double crossTrack, double blocksPerDot,
                       double groundSpeed, double etaSeconds) {
    enum Status {
        /** Valid heading. */
        OK,
        /** No reference unit, incomplete network or a stale feed: red HDG flag, heading "---". */
        NO_DATA
    }

    enum Mode { ROSE, ARC }

    /**
     * One FMS waypoint as the aircraft sees it.
     *
     * @param name     as typed in the FMS (the layout upper-cases and shortens it)
     * @param bearing  from the aircraft, degrees clockwise from north
     * @param distance horizontal, in blocks
     * @param active   the selected waypoint (drawn in brass, named, with the bearing diamond)
     */
    record Waypoint(String name, double bearing, double distance, boolean active) {}

    NavDisplayState {
        waypoints = List.copyOf(waypoints);
    }

    /** The selected waypoint, or null. */
    Waypoint active() {
        for (var waypoint : waypoints) if (waypoint.active()) return waypoint;
        return null;
    }

    static final NavDisplayState NO_DATA = new NavDisplayState(Status.NO_DATA, Mode.ROSE, false, 500, 0, List.of(),
            Double.NaN, Double.NaN, 25, Double.NaN, Double.NaN);
}
