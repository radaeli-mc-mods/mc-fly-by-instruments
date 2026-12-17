package com.radaeli.aeronauticsflybyinstruments.panel;

import com.radaeli.aeronauticsflybyinstruments.attitude.AttitudeMath;
import com.radaeli.aeronauticsflybyinstruments.fms.FmsModuleData;
import com.radaeli.aeronauticsflybyinstruments.fms.FmsWaypoint;
import com.radaeli.aeronauticsflybyinstruments.fms.NavMath;
import com.radaeli.aeronauticsflybyinstruments.panel.AttitudeIndicatorFeed.AttitudeSource;
import com.radaeli.aeronauticsflybyinstruments.panel.AttitudeIndicatorFeed.Link;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.OptionalDouble;
import java.util.UUID;

/**
 * What a Navigation Display shows, chosen from the devices on the table's cable network and the FMS it follows.
 * Pure: the sampler gathers the candidates from the world and this class decides which one wins and computes the
 * navigation. The heading comes from the nearest Attitude Reference Unit on the table's aircraft with a fresh
 * reading; without one the display is {@link Status#NO_DATA} (the red HDG flag). The course, deviation, distance and
 * ETA need an FMS with a selected waypoint in this dimension; the ground speed and ETA need a Velocity Sensor.
 * All angles are degrees clockwise from north.
 */
public final class NavDisplayFeed {
    /** Heading change that makes a new sample worth sending to the clients, in degrees. */
    static final double HEADING_STEP = 0.5;
    /** Distance and cross-track change that make a new sample worth sending, in blocks. */
    static final double DISTANCE_STEP = 1.0;
    static final double CROSS_TRACK_STEP = 0.5;
    /** Speed change that makes a new sample worth sending, in blocks per second. */
    static final double SPEED_STEP = 0.25;
    /** ETA change that makes a new sample worth sending, in seconds. */
    static final double ETA_STEP = 1.0;
    /** Most waypoints one sample carries: the selected one first, then the nearest. */
    public static final int MAX_WAYPOINTS = 24;
    /** Waypoints beyond this many ranges away are left out (the map shows up to one range). */
    static final double RANGE_MARGIN = 1.1;

    private NavDisplayFeed() {}

    /** Whether the display has a heading. Declaration order is the wire order: never reorder. */
    public enum Status {
        OK, NO_DATA;

        public String id() { return name().toLowerCase(Locale.ROOT); }
    }

    /** State of the FMS the display follows. Declaration order is the wire order: never reorder. */
    public enum FmsState {
        /** An FMS answers. */
        OK,
        /** No FMS on the panel or the cable network. */
        NONE,
        /** The FMS the display is linked to is not loaded or no longer exists. */
        MISSING;

        public String id() { return name().toLowerCase(Locale.ROOT); }

        public static FmsState of(int ordinal) {
            return ordinal >= 0 && ordinal < values().length ? values()[ordinal] : NONE;
        }
    }

    /**
     * What can feed the terrain map: a Terrain Scanner on the aircraft enables it (the map itself is read from the
     * terrain heightmap on the client); the simple one gives a coarser map. Declaration order is the wire order.
     */
    public enum TerrainSource {
        NONE, BASIC, ADVANCED;

        public static TerrainSource of(int ordinal) {
            return ordinal >= 0 && ordinal < values().length ? values()[ordinal] : NONE;
        }

        /** The better of two sources. */
        public TerrainSource or(TerrainSource other) {
            return other.ordinal() > ordinal() ? other : this;
        }
    }

    /** The terrain alert the GPWS holds: CAUTION for TERRAIN, WARNING for a TERRAIN warning or PULL UP. Wire order. */
    public enum TerrainAlert {
        NONE, CAUTION, WARNING;

        public static TerrainAlert of(int ordinal) {
            return ordinal >= 0 && ordinal < values().length ? values()[ordinal] : NONE;
        }

        /** The worse of two alerts. */
        public TerrainAlert or(TerrainAlert other) {
            return other.ordinal() > ordinal() ? other : this;
        }
    }

    /** A Velocity Sensor seen on the network: the speed along its face and where the face points (world, horizontal part). */
    public record VelocitySource(long distanceSquared, boolean sameVessel, boolean fresh, OptionalDouble axial,
                                 double normalX, double normalZ) {
        boolean usable() { return sameVessel && fresh && axial.isPresent(); }
    }

    /**
     * The FMS the display follows and the aircraft's world position as that FMS sees it (its mounted pose), in the
     * dimension {@code dimension}.
     */
    public record FmsSource(UUID id, FmsModuleData data, double x, double z, String dimension) {}

    /** One FMS waypoint as the aircraft sees it. */
    public record Waypoint(String name, double bearing, double distance, boolean active) {}

    /**
     * One resolved sample. NaN stands for a missing reading ({@code course} and {@code crossTrack} without a captured
     * course, {@code groundSpeed} without a Velocity Sensor, {@code eta} when unknown or not closing). The settings
     * are echoed so the clients draw what the server holds.
     */
    public record Sample(Status status, Link attitude, Link velocity, FmsState fms, double heading,
                         List<Waypoint> waypoints, double course, double crossTrack, double groundSpeed, double eta,
                         NavDisplayData.Mode mode, boolean northUp, int range, int cdiScale, boolean terrain,
                         TerrainSource terrainSource, TerrainAlert terrainAlert) {
        public static final Sample DISCONNECTED = new Sample(Status.NO_DATA, Link.NO_NETWORK, Link.NO_NETWORK,
                FmsState.NONE, 0, List.of(), Double.NaN, Double.NaN, Double.NaN, Double.NaN, NavDisplayData.Mode.ROSE,
                false, NavDisplayData.DEFAULT_RANGE, NavDisplayData.DEFAULT_CDI_SCALE);

        public Sample {
            waypoints = List.copyOf(waypoints);
            terrainSource = terrainSource == null ? TerrainSource.NONE : terrainSource;
            terrainAlert = terrainAlert == null ? TerrainAlert.NONE : terrainAlert;
        }

        /** A sample without the terrain map. */
        public Sample(Status status, Link attitude, Link velocity, FmsState fms, double heading,
                      List<Waypoint> waypoints, double course, double crossTrack, double groundSpeed, double eta,
                      NavDisplayData.Mode mode, boolean northUp, int range, int cdiScale) {
            this(status, attitude, velocity, fms, heading, waypoints, course, crossTrack, groundSpeed, eta, mode,
                    northUp, range, cdiScale, false, TerrainSource.NONE, TerrainAlert.NONE);
        }

        /** This sample with the terrain source and alert the network gives. */
        public Sample withTerrain(TerrainSource source, TerrainAlert alert) {
            return new Sample(status, attitude, velocity, fms, heading, waypoints, course, crossTrack, groundSpeed,
                    eta, mode, northUp, range, cdiScale, terrain, source, alert);
        }

        /** The selected waypoint, or null. */
        public Waypoint active() {
            for (var waypoint : waypoints) if (waypoint.active()) return waypoint;
            return null;
        }

        /** This sample with the settings of {@code data}, for the states that do not read the network. */
        public Sample withSettings(NavDisplayData data) {
            return new Sample(status, attitude, velocity, fms, heading, waypoints, course, crossTrack, groundSpeed,
                    eta, data.mode(), data.northUp(), data.range(), data.cdiScale(), data.terrain(), terrainSource,
                    terrainAlert);
        }

        /** Whether {@code other} differs enough from this sample to be worth a packet. */
        public boolean differsFrom(Sample other) {
            if (other == null || status != other.status || attitude != other.attitude || velocity != other.velocity
                    || fms != other.fms || mode != other.mode || northUp != other.northUp || range != other.range
                    || cdiScale != other.cdiScale || terrain != other.terrain || terrainSource != other.terrainSource
                    || terrainAlert != other.terrainAlert || waypoints.size() != other.waypoints.size()) return true;
            if (Math.abs(AttitudeMath.shortestDelta(heading, other.heading)) >= HEADING_STEP) return true;
            if (differs(course, other.course, HEADING_STEP, true) || differs(crossTrack, other.crossTrack,
                    CROSS_TRACK_STEP, false) || differs(groundSpeed, other.groundSpeed, SPEED_STEP, false)
                    || differs(eta, other.eta, ETA_STEP, false)) return true;
            for (int i = 0; i < waypoints.size(); i++) {
                Waypoint mine = waypoints.get(i), theirs = other.waypoints.get(i);
                if (!mine.name().equals(theirs.name()) || mine.active() != theirs.active()
                        || Math.abs(AttitudeMath.shortestDelta(mine.bearing(), theirs.bearing())) >= HEADING_STEP
                        || Math.abs(mine.distance() - theirs.distance()) >= DISTANCE_STEP) return true;
            }
            return false;
        }

        private static boolean differs(double a, double b, double step, boolean angle) {
            if (Double.isNaN(a) != Double.isNaN(b)) return true;
            if (Double.isNaN(a)) return false;
            return Math.abs(angle ? AttitudeMath.shortestDelta(a, b) : a - b) >= step;
        }
    }

    /**
     * @param connected  whether the table is on a complete cable network
     * @param fms        the FMS the display follows, or null without one
     * @param fmsMissing whether the display is linked to an FMS that could not be found ({@code fms} is then null)
     */
    public static Sample resolve(boolean connected, List<AttitudeSource> units, List<VelocitySource> velocities,
                                 FmsSource fms, boolean fmsMissing, NavDisplayData settings) {
        if (!connected) return Sample.DISCONNECTED.withSettings(settings);

        AttitudeSource unit = null;
        boolean unitOnThisVessel = false;
        for (AttitudeSource candidate : units) {
            unitOnThisVessel |= candidate.sameVessel();
            if (usable(candidate) && (unit == null || candidate.distanceSquared() < unit.distanceSquared())) {
                unit = candidate;
            }
        }
        Link attitude = unit != null ? Link.OK : link(units.isEmpty(), unitOnThisVessel);

        VelocitySource sensor = null;
        boolean sensorOnThisVessel = false;
        for (VelocitySource candidate : velocities) {
            sensorOnThisVessel |= candidate.sameVessel();
            if (candidate.usable() && (sensor == null || candidate.distanceSquared() < sensor.distanceSquared())) {
                sensor = candidate;
            }
        }
        Link velocity = sensor != null ? Link.OK : link(velocities.isEmpty(), sensorOnThisVessel);
        FmsState fmsState = fms != null ? FmsState.OK : fmsMissing ? FmsState.MISSING : FmsState.NONE;

        double heading = unit == null ? 0 : NavMath.normalizeDegrees(unit.reading().heading());
        double groundSpeed = sensor == null ? Double.NaN
                : NavMath.groundSpeed(sensor.axial().getAsDouble(), sensor.normalX(), sensor.normalZ());

        List<Waypoint> waypoints = List.of();
        double course = Double.NaN, crossTrack = Double.NaN, eta = Double.NaN;
        if (fms != null) {
            waypoints = waypoints(fms, settings.range());
            Waypoint active = waypoints.isEmpty() ? null : waypoints.get(0).active() ? waypoints.get(0) : null;
            FmsWaypoint target = fms.data().selectedWaypoint().filter(found -> found.dimension()
                    .equals(fms.dimension())).orElse(null);
            if (active != null && target != null) {
                var origin = fms.data().courseOrigin().orElse(null);
                if (origin != null) {
                    double cross = NavMath.crossTrack(origin.x(), origin.z(), target.x(), target.z(), fms.x(), fms.z());
                    if (!Double.isNaN(cross)) {
                        crossTrack = cross;
                        course = NavMath.bearingDegrees(origin.x(), origin.z(), target.x(), target.z());
                    }
                }
                if (sensor != null) {
                    double closing = NavMath.closingSpeed(sensor.axial().getAsDouble(), sensor.normalX(),
                            sensor.normalZ(), target.x() - fms.x(), target.z() - fms.z());
                    eta = NavMath.eta(active.distance(), closing);
                }
            }
        }
        return new Sample(unit != null ? Status.OK : Status.NO_DATA, attitude, velocity, fmsState, heading, waypoints,
                course, crossTrack, groundSpeed, eta, settings.mode(), settings.northUp(), settings.range(),
                settings.cdiScale(), settings.terrain(), TerrainSource.NONE, TerrainAlert.NONE);
    }

    /**
     * The terrain alert as the map shows it: a PULL UP or a TERRAIN warning is a warning, a TERRAIN caution a
     * caution; an inhibited, inactive or unavailable alert is none.
     */
    public static TerrainAlert terrainAlert(com.radaeli.aeronauticsflybyinstruments.avionics.AlertReading terrain,
                                            com.radaeli.aeronauticsflybyinstruments.avionics.AlertReading pullUp) {
        var active = com.radaeli.aeronauticsflybyinstruments.avionics.AlertState.ACTIVE;
        var warning = com.radaeli.aeronauticsflybyinstruments.avionics.AlertSeverity.WARNING;
        if (pullUp != null && pullUp.state() == active) return TerrainAlert.WARNING;
        if (terrain == null || terrain.state() != active) return TerrainAlert.NONE;
        return terrain.severity() == warning ? TerrainAlert.WARNING : TerrainAlert.CAUTION;
    }

    /** Only a valid or degraded reading has a heading: on the ground a unit reports level flight, not where it points. */
    private static boolean usable(AttitudeSource source) {
        return source.usable() && (source.reading().status() == com.radaeli.aeronauticsflybyinstruments.attitude
                .AttitudeReading.Status.VALID || source.reading().status() == com.radaeli.aeronauticsflybyinstruments
                .attitude.AttitudeReading.Status.DEGRADED);
    }

    /**
     * The FMS waypoints of this dimension with bearing and distance from the aircraft: the selected one first, then
     * the nearest within a little more than {@code range}, at most {@link #MAX_WAYPOINTS}.
     */
    static List<Waypoint> waypoints(FmsSource fms, int range) {
        UUID selected = fms.data().selectedWaypointId().orElse(null);
        List<Waypoint> active = new ArrayList<>();
        List<Waypoint> others = new ArrayList<>();
        for (FmsWaypoint waypoint : fms.data().waypoints()) {
            if (!waypoint.dimension().equals(fms.dimension())) continue;
            double distance = NavMath.distance(fms.x(), fms.z(), waypoint.x(), waypoint.z());
            double bearing = NavMath.bearingDegrees(fms.x(), fms.z(), waypoint.x(), waypoint.z());
            boolean isActive = waypoint.id().equals(selected);
            if (isActive) active.add(new Waypoint(waypoint.name(), bearing, distance, true));
            else if (distance <= range * RANGE_MARGIN) others.add(new Waypoint(waypoint.name(), bearing, distance, false));
        }
        others.sort(Comparator.comparingDouble(Waypoint::distance));
        List<Waypoint> result = new ArrayList<>(active);
        result.addAll(others.subList(0, Math.min(others.size(), MAX_WAYPOINTS - active.size())));
        return result;
    }

    private static Link link(boolean none, boolean onThisVessel) {
        return none ? Link.NONE : onThisVessel ? Link.STALE : Link.OTHER_VESSEL;
    }

}
