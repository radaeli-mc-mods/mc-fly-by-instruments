package com.radaeli.aeronauticsflybyinstruments.panel;

import com.radaeli.aeronauticsflybyinstruments.attitude.AttitudeReading;
import com.radaeli.aeronauticsflybyinstruments.fms.FmsModuleData;
import com.radaeli.aeronauticsflybyinstruments.fms.FmsWaypoint;
import com.radaeli.aeronauticsflybyinstruments.panel.AttitudeIndicatorFeed.AttitudeSource;
import com.radaeli.aeronauticsflybyinstruments.panel.AttitudeIndicatorFeed.Link;
import com.radaeli.aeronauticsflybyinstruments.panel.NavDisplayFeed.FmsSource;
import com.radaeli.aeronauticsflybyinstruments.panel.NavDisplayFeed.FmsState;
import com.radaeli.aeronauticsflybyinstruments.panel.NavDisplayFeed.Status;
import com.radaeli.aeronauticsflybyinstruments.panel.NavDisplayFeed.VelocitySource;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class NavDisplayFeedTest {
    private static final String OVERWORLD = "minecraft:overworld";
    private static final NavDisplayData SETTINGS = new NavDisplayData();

    private static AttitudeSource unit(long distance, boolean sameVessel, boolean fresh, double heading) {
        return new AttitudeSource(distance, sameVessel, fresh,
                new AttitudeReading(AttitudeReading.Status.VALID, 0, 0, heading, 0, 0, 0, 100));
    }

    /** A sensor on the nose, pointing north (-Z), reading {@code speed} blocks per second. */
    private static VelocitySource noseSensor(double speed) {
        return new VelocitySource(1, true, true, OptionalDouble.of(speed), 0, -1);
    }

    private static FmsWaypoint waypoint(String name, double x, double z) {
        return new FmsWaypoint(UUID.randomUUID(), name, OVERWORLD, x, 64, z);
    }

    private static FmsSource fms(FmsModuleData data, double x, double z) {
        return new FmsSource(data.id(), data, x, z, OVERWORLD);
    }

    private static NavDisplayFeed.Sample resolve(List<AttitudeSource> units, List<VelocitySource> speeds, FmsSource fms) {
        return NavDisplayFeed.resolve(true, units, speeds, fms, false, SETTINGS);
    }

    @Test
    void anIncompleteNetworkShowsTheHdgFlag() {
        var sample = NavDisplayFeed.resolve(false, List.of(unit(1, true, true, 90)), List.of(), null, false, SETTINGS);
        assertEquals(Status.NO_DATA, sample.status());
        assertEquals(Link.NO_NETWORK, sample.attitude());
        assertEquals(Link.NO_NETWORK, sample.velocity());
        assertEquals(500, sample.range(), "Still carries the settings");
    }

    @Test
    void theNearestUsableUnitGivesTheHeading() {
        var sample = resolve(List.of(unit(9, true, true, 120), unit(4, true, true, 45), unit(1, true, false, 10),
                unit(2, false, true, 300)), List.of(), null);
        assertEquals(Status.OK, sample.status());
        assertEquals(Link.OK, sample.attitude());
        assertEquals(45, sample.heading(), 1e-9);
        assertEquals(FmsState.NONE, sample.fms());
        assertTrue(sample.waypoints().isEmpty());
        assertTrue(Double.isNaN(sample.course()) && Double.isNaN(sample.crossTrack()) && Double.isNaN(sample.eta()));
    }

    @Test
    void theHeadingFoldsIntoZeroToThreeSixty() {
        assertEquals(350, resolve(List.of(unit(1, true, true, -10)), List.of(), null).heading(), 1e-9);
    }

    @Test
    void noUsableUnitMeansNoDataAndSaysWhy() {
        assertEquals(Link.NONE, resolve(List.of(), List.of(), null).attitude());
        assertEquals(Link.OTHER_VESSEL, resolve(List.of(unit(1, false, true, 0)), List.of(), null).attitude());
        assertEquals(Link.STALE, resolve(List.of(unit(1, true, false, 0)), List.of(), null).attitude());
        assertEquals(Status.NO_DATA, resolve(List.of(unit(1, true, false, 0)), List.of(), null).status());
    }

    @Test
    void aUnitOnTheGroundHasNoHeading() {
        var ground = new AttitudeSource(1, true, true,
                new AttitudeReading(AttitudeReading.Status.GROUND, 0, 0, 0, 0, 0, 0, 100));
        assertEquals(Status.NO_DATA, resolve(List.of(ground), List.of(), null).status());
        var degraded = new AttitudeSource(1, true, true,
                new AttitudeReading(AttitudeReading.Status.DEGRADED, 85, 0, 200, 0, 0, 0, 100));
        assertEquals(Status.OK, resolve(List.of(degraded), List.of(), null).status());
    }

    @Test
    void theCourseAndTheDeviationComeFromTheCapturedOrigin() {
        var data = new FmsModuleData();
        var home = waypoint("Home", 0, -1000);
        data.add(home);
        data.select(home.id(), 0, 0);
        // 30 blocks east of a course that runs due north: right of it.
        var sample = resolve(List.of(unit(1, true, true, 0)), List.of(), fms(data, 30, -400));
        assertEquals(FmsState.OK, sample.fms());
        assertEquals(0, sample.course(), 1e-9);
        assertEquals(30, sample.crossTrack(), 1e-9);
        var active = sample.active();
        assertEquals("Home", active.name());
        assertEquals(Math.hypot(30, 600), active.distance(), 1e-9);
        assertTrue(active.active());
        // And left of it on the other side.
        assertEquals(-12, resolve(List.of(unit(1, true, true, 0)), List.of(), fms(data, -12, -400)).crossTrack(), 1e-9);
    }

    @Test
    void withoutACapturedCourseTheDeviationIsHiddenButTheWaypointIsStillShown() {
        var data = new FmsModuleData();
        var home = waypoint("Home", 0, -1000);
        data.add(home);
        data.select(home.id());
        var sample = resolve(List.of(unit(1, true, true, 0)), List.of(), fms(data, 5, 0));
        assertTrue(Double.isNaN(sample.course()));
        assertTrue(Double.isNaN(sample.crossTrack()));
        assertEquals("Home", sample.active().name());
        double bearing = sample.active().bearing();
        assertTrue(bearing > 359 || bearing < 1, "Due north, give or take: " + bearing);
    }

    @Test
    void theEtaNeedsASpeedThatClosesOnTheWaypoint() {
        var data = new FmsModuleData();
        var home = waypoint("Home", 0, -1000);
        data.add(home);
        data.select(home.id(), 0, 0);
        var units = List.of(unit(1, true, true, 0));
        // Flying north at 20 b/s with 600 blocks to go: 30 seconds.
        var closing = resolve(units, List.of(noseSensor(20)), fms(data, 0, -400));
        assertEquals(30, closing.eta(), 1e-9);
        assertEquals(20, closing.groundSpeed(), 1e-9);
        assertEquals(Link.OK, closing.velocity());
        // Standing still, or flying away, there is no ETA; the ground speed is still read.
        assertTrue(Double.isNaN(resolve(units, List.of(noseSensor(0)), fms(data, 0, -400)).eta()));
        var away = resolve(units, List.of(noseSensor(-20)), fms(data, 0, -400));
        assertTrue(Double.isNaN(away.eta()));
        assertEquals(20, away.groundSpeed(), 1e-9);
        // Without a sensor neither is known.
        var none = resolve(units, List.of(), fms(data, 0, -400));
        assertTrue(Double.isNaN(none.eta()) && Double.isNaN(none.groundSpeed()));
        assertEquals(Link.NONE, none.velocity());
    }

    @Test
    void theNearestUsableSensorWinsAndAnUnusableOneIsReported() {
        var near = new VelocitySource(1, true, true, OptionalDouble.of(5), 0, -1);
        var far = new VelocitySource(9, true, true, OptionalDouble.of(50), 0, -1);
        assertEquals(5, resolve(List.of(), List.of(far, near), null).groundSpeed(), 1e-9);
        var stale = new VelocitySource(1, true, false, OptionalDouble.of(5), 0, -1);
        var sample = resolve(List.of(), List.of(stale), null);
        assertEquals(Link.STALE, sample.velocity());
        assertTrue(Double.isNaN(sample.groundSpeed()));
        var other = new VelocitySource(1, false, true, OptionalDouble.of(5), 0, -1);
        assertEquals(Link.OTHER_VESSEL, resolve(List.of(), List.of(other), null).velocity());
    }

    @Test
    void waypointsOfAnotherDimensionAreLeftOut() {
        var data = new FmsModuleData();
        data.add(waypoint("Here", 0, -100));
        data.add(new FmsWaypoint(UUID.randomUUID(), "There", "minecraft:the_nether", 0, 64, -50));
        var sample = resolve(List.of(unit(1, true, true, 0)), List.of(), fms(data, 0, 0));
        assertEquals(List.of("Here"), sample.waypoints().stream().map(NavDisplayFeed.Waypoint::name).toList());
    }

    @Test
    void theSelectedWaypointComesFirstThenTheNearestWithinRange() {
        var data = new FmsModuleData();
        var far = waypoint("Far", 0, -2000);
        data.add(waypoint("Near", 0, -100));
        data.add(far);
        data.add(waypoint("Mid", 300, 0));
        data.add(waypoint("Beyond", 0, 5000));
        data.select(far.id(), 0, 0);
        var names = NavDisplayFeed.waypoints(fms(data, 0, 0), 500).stream().map(NavDisplayFeed.Waypoint::name).toList();
        assertEquals(List.of("Far", "Near", "Mid"), names, "The active one even out of range; the rest by distance");
        var rose = resolve(List.of(unit(1, true, true, 0)), List.of(), fms(data, 0, 0));
        assertTrue(rose.waypoints().get(0).active());
        assertEquals(1, rose.waypoints().stream().filter(NavDisplayFeed.Waypoint::active).count());
    }

    @Test
    void aSampleNeverCarriesMoreThanTheMaximumWaypoints() {
        var data = new FmsModuleData();
        for (int i = 0; i < NavDisplayFeed.MAX_WAYPOINTS + 10; i++) data.add(waypoint("W" + i, i, 0));
        var waypoints = NavDisplayFeed.waypoints(fms(data, 0, 0), 2000);
        assertEquals(NavDisplayFeed.MAX_WAYPOINTS, waypoints.size());
        assertEquals("W0", waypoints.get(0).name(), "The nearest first");
    }

    @Test
    void aMissingLinkedFmsIsReported() {
        var settings = new NavDisplayData();
        settings.setFmsLink(UUID.randomUUID());
        var sample = NavDisplayFeed.resolve(true, List.of(unit(1, true, true, 0)), List.of(), null, true, settings);
        assertEquals(FmsState.MISSING, sample.fms());
        assertEquals(FmsState.NONE,
                NavDisplayFeed.resolve(true, List.of(unit(1, true, true, 0)), List.of(), null, false, settings).fms());
    }

    @Test
    void theSettingsAreEchoedForTheClients() {
        var settings = new NavDisplayData();
        settings.setMode(NavDisplayData.Mode.ARC);
        settings.setOrientation(NavDisplayData.Orientation.NORTH_UP);
        settings.setRange(1000);
        settings.setCdiScale(10);
        var sample = NavDisplayFeed.resolve(true, List.of(unit(1, true, true, 0)), List.of(), null, false, settings);
        assertEquals(NavDisplayData.Mode.ARC, sample.mode());
        assertTrue(sample.northUp());
        assertEquals(1000, sample.range());
        assertEquals(10, sample.cdiScale());
    }

    @Test
    void aSampleOnlyDiffersWhenSomethingWorthAPacketChanged() {
        var data = new FmsModuleData();
        var home = waypoint("Home", 0, -1000);
        data.add(home);
        data.select(home.id(), 0, 0);
        var units = List.of(unit(1, true, true, 90));
        var base = resolve(units, List.of(noseSensor(10)), fms(data, 0, -100));
        assertFalse(base.differsFrom(resolve(units, List.of(noseSensor(10)), fms(data, 0, -100))));
        assertTrue(base.differsFrom(null));
        assertFalse(base.differsFrom(resolve(List.of(unit(1, true, true, 90.2)), List.of(noseSensor(10)), fms(data, 0, -100))));
        assertTrue(base.differsFrom(resolve(List.of(unit(1, true, true, 91)), List.of(noseSensor(10)), fms(data, 0, -100))));
        assertTrue(base.differsFrom(resolve(units, List.of(noseSensor(11)), fms(data, 0, -100))));
        assertTrue(base.differsFrom(resolve(units, List.of(noseSensor(10)), fms(data, 5, -100))), "Cross-track moved");
        assertTrue(base.differsFrom(resolve(units, List.of(), fms(data, 0, -100))), "Sensor lost");
        assertTrue(base.differsFrom(resolve(units, List.of(noseSensor(10)), null)), "FMS lost");
        var settings = new NavDisplayData();
        settings.setRange(250);
        assertTrue(base.differsFrom(NavDisplayFeed.resolve(true, units, List.of(noseSensor(10)), fms(data, 0, -100),
                false, settings)), "Settings changed");
        // The heading wraps: 359.9 and 0.1 are close.
        var north = resolve(List.of(unit(1, true, true, 359.9)), List.of(), null);
        assertFalse(north.differsFrom(resolve(List.of(unit(1, true, true, 0.1)), List.of(), null)));
    }

    @Test
    void theSamplesWaypointListIsImmutable() {
        var list = new ArrayList<NavDisplayFeed.Waypoint>();
        list.add(new NavDisplayFeed.Waypoint("A", 0, 1, true));
        var sample = new NavDisplayFeed.Sample(Status.OK, Link.OK, Link.OK, FmsState.OK, 0, list, 0, 0, 0, 0,
                NavDisplayData.Mode.ROSE, false, 500, 25);
        list.clear();
        assertEquals(1, sample.waypoints().size());
        assertThrows(UnsupportedOperationException.class, () -> sample.waypoints().clear());
    }

    @Test
    void terrainAlertsMapToTheMapsCautionAndWarning() {
        assertEquals(NavDisplayFeed.TerrainAlert.NONE, NavDisplayFeed.terrainAlert(null, null));
        assertEquals(NavDisplayFeed.TerrainAlert.CAUTION, NavDisplayFeed.terrainAlert(
                reading(com.radaeli.aeronauticsflybyinstruments.avionics.AlertChannel.TERRAIN, true,
                        com.radaeli.aeronauticsflybyinstruments.avionics.AlertSeverity.CAUTION), null));
        assertEquals(NavDisplayFeed.TerrainAlert.WARNING, NavDisplayFeed.terrainAlert(
                reading(com.radaeli.aeronauticsflybyinstruments.avionics.AlertChannel.TERRAIN, true,
                        com.radaeli.aeronauticsflybyinstruments.avionics.AlertSeverity.WARNING), null));
        assertEquals(NavDisplayFeed.TerrainAlert.WARNING, NavDisplayFeed.terrainAlert(null,
                reading(com.radaeli.aeronauticsflybyinstruments.avionics.AlertChannel.PULL_UP, true,
                        com.radaeli.aeronauticsflybyinstruments.avionics.AlertSeverity.WARNING)));
        assertEquals(NavDisplayFeed.TerrainAlert.NONE, NavDisplayFeed.terrainAlert(
                reading(com.radaeli.aeronauticsflybyinstruments.avionics.AlertChannel.TERRAIN, false,
                        com.radaeli.aeronauticsflybyinstruments.avionics.AlertSeverity.WARNING), null));
        assertEquals(NavDisplayFeed.TerrainAlert.WARNING,
                NavDisplayFeed.TerrainAlert.CAUTION.or(NavDisplayFeed.TerrainAlert.WARNING));
        assertEquals(NavDisplayFeed.TerrainSource.ADVANCED,
                NavDisplayFeed.TerrainSource.ADVANCED.or(NavDisplayFeed.TerrainSource.BASIC));
    }

    @Test
    void aTerrainChangeIsWorthAPacket() {
        var base = NavDisplayFeed.resolve(true, List.of(unit(1, true, true, 0)), List.of(), null, false, SETTINGS);
        assertFalse(base.terrain());
        assertFalse(base.differsFrom(base.withTerrain(NavDisplayFeed.TerrainSource.NONE,
                NavDisplayFeed.TerrainAlert.NONE)));
        assertTrue(base.differsFrom(base.withTerrain(NavDisplayFeed.TerrainSource.BASIC,
                NavDisplayFeed.TerrainAlert.NONE)));
        assertTrue(base.differsFrom(base.withTerrain(NavDisplayFeed.TerrainSource.NONE,
                NavDisplayFeed.TerrainAlert.CAUTION)));
        var on = new NavDisplayData();
        on.setTerrain(true);
        assertTrue(base.differsFrom(base.withSettings(on)));
        // The settings echo keeps the source and alert the network gave.
        var withSource = base.withTerrain(NavDisplayFeed.TerrainSource.ADVANCED, NavDisplayFeed.TerrainAlert.WARNING)
                .withSettings(on);
        assertTrue(withSource.terrain());
        assertEquals(NavDisplayFeed.TerrainSource.ADVANCED, withSource.terrainSource());
        assertEquals(NavDisplayFeed.TerrainAlert.WARNING, withSource.terrainAlert());
    }

    private static com.radaeli.aeronauticsflybyinstruments.avionics.AlertReading reading(
            com.radaeli.aeronauticsflybyinstruments.avionics.AlertChannel channel, boolean active,
            com.radaeli.aeronauticsflybyinstruments.avionics.AlertSeverity severity) {
        return new com.radaeli.aeronauticsflybyinstruments.avionics.AlertReading(channel,
                active ? com.radaeli.aeronauticsflybyinstruments.avionics.AlertState.ACTIVE
                        : com.radaeli.aeronauticsflybyinstruments.avionics.AlertState.INACTIVE, severity, 0);
    }
}
