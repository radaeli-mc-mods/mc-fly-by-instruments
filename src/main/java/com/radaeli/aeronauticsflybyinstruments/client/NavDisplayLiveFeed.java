package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.attitude.AttitudeMath;
import com.radaeli.aeronauticsflybyinstruments.client.NavDisplayState.Status;

import java.util.ArrayList;
import java.util.List;

/**
 * The client's view of one Navigation Display: keeps the last sample the server sent and moves the displayed values
 * toward it every frame, so ten samples a second look continuous. Pure and clock-free (the caller passes the frame
 * time), which keeps it testable. Angles move along the shortest way round; the waypoints of two consecutive samples
 * are the same ones when their names and order match, and only then are they eased.
 *
 * <p>The first sample, and the first one after a loss of data, is taken as it is: the card should not sweep in from
 * north. A feed nobody has updated for {@link #STALE_SECONDS} goes to the HDG flag, as when the table is out of range
 * of the server or the server has stopped. The ETA is a number to read, not a position, so it is not smoothed.
 */
final class NavDisplayLiveFeed {
    /** Time constant of the smoothing: the display closes about two thirds of the gap to a new sample in this time. */
    static final double SMOOTHING_SECONDS = 0.08;
    /** The server repeats an unchanged feed every second; three seconds without one is a lost feed. */
    static final double STALE_SECONDS = 3;

    private Status status = Status.NO_DATA;
    private NavDisplayState.Mode mode = NavDisplayState.Mode.ROSE;
    private boolean northUp;
    private int rangeBlocks = 500;
    private double blocksPerDot = 25;
    private List<NavDisplayState.Waypoint> target = List.of();
    private double targetHeading, targetCourse = Double.NaN, targetCrossTrack = Double.NaN;
    private double targetSpeed = Double.NaN, eta = Double.NaN;

    private double heading, course = Double.NaN, crossTrack = Double.NaN, speed = Double.NaN;
    private List<NavDisplayState.Waypoint> shown = List.of();
    private double sinceSample = Double.POSITIVE_INFINITY;
    private boolean live;

    void accept(Status next, NavDisplayState.Mode mode, boolean northUp, int rangeBlocks, double blocksPerDot,
                double heading, List<NavDisplayState.Waypoint> waypoints, double course, double crossTrack,
                double groundSpeed, double eta) {
        boolean snap = !live || status == Status.NO_DATA || sinceSample > STALE_SECONDS;
        this.status = next;
        this.mode = mode;
        this.northUp = northUp;
        this.rangeBlocks = rangeBlocks;
        this.blocksPerDot = blocksPerDot;
        this.targetHeading = heading;
        this.targetCourse = course;
        this.targetCrossTrack = crossTrack;
        this.targetSpeed = groundSpeed;
        this.eta = eta;
        boolean sameWaypoints = sameWaypoints(shown, waypoints);
        this.target = List.copyOf(waypoints);
        this.sinceSample = 0;
        this.live = true;
        if (snap || !sameWaypoints) {
            this.shown = this.target;
        }
        if (snap) {
            this.heading = heading;
            this.course = course;
            this.crossTrack = crossTrack;
            this.speed = groundSpeed;
        }
    }

    /** The state to draw after {@code seconds} more have passed. */
    NavDisplayState advance(double seconds) {
        sinceSample += seconds;
        if (!live || status == Status.NO_DATA || sinceSample > STALE_SECONDS) return NavDisplayState.NO_DATA;
        double blend = 1 - Math.exp(-seconds / SMOOTHING_SECONDS);
        heading = AttitudeMath.wrapHeading(heading + AttitudeMath.shortestDelta(heading, targetHeading) * blend);
        course = angle(course, targetCourse, blend);
        crossTrack = value(crossTrack, targetCrossTrack, blend);
        speed = value(speed, targetSpeed, blend);
        if (sameWaypoints(shown, target)) {
            List<NavDisplayState.Waypoint> eased = new ArrayList<>(shown.size());
            for (int i = 0; i < shown.size(); i++) {
                var from = shown.get(i);
                var to = target.get(i);
                eased.add(new NavDisplayState.Waypoint(to.name(), angle(from.bearing(), to.bearing(), blend),
                        value(from.distance(), to.distance(), blend), to.active()));
            }
            shown = eased;
        } else {
            shown = target;
        }
        return new NavDisplayState(status, mode, northUp, rangeBlocks, heading, shown, course, crossTrack,
                blocksPerDot, speed, eta);
    }

    private static boolean sameWaypoints(List<NavDisplayState.Waypoint> a, List<NavDisplayState.Waypoint> b) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) {
            if (!a.get(i).name().equals(b.get(i).name()) || a.get(i).active() != b.get(i).active()) return false;
        }
        return true;
    }

    /** Eases a value; NaN on either side (a reading appearing or vanishing) takes the target at once. */
    private static double value(double current, double target, double blend) {
        return Double.isNaN(target) || Double.isNaN(current) ? target : current + (target - current) * blend;
    }

    private static double angle(double current, double target, double blend) {
        if (Double.isNaN(target) || Double.isNaN(current)) return target;
        return AttitudeMath.wrapHeading(current + AttitudeMath.shortestDelta(current, target) * blend);
    }
}
