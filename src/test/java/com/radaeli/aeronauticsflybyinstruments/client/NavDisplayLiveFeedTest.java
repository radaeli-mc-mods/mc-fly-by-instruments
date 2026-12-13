package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.client.NavDisplayState.Mode;
import com.radaeli.aeronauticsflybyinstruments.client.NavDisplayState.Status;
import com.radaeli.aeronauticsflybyinstruments.client.NavDisplayState.Waypoint;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class NavDisplayLiveFeedTest {
    private static void accept(NavDisplayLiveFeed feed, double heading, List<Waypoint> waypoints, double crossTrack) {
        feed.accept(Status.OK, Mode.ARC, false, 500, 25, heading, waypoints, 10, crossTrack, 12, 30);
    }

    @Test
    void withoutASampleTheDisplayShowsTheHdgFlag() {
        assertEquals(Status.NO_DATA, new NavDisplayLiveFeed().advance(0.016).status());
    }

    @Test
    void theFirstSampleIsTakenAsItIs() {
        var feed = new NavDisplayLiveFeed();
        accept(feed, 123, List.of(new Waypoint("Home", 40, 300, true)), -8);
        var state = feed.advance(0);
        assertEquals(Status.OK, state.status());
        assertEquals(Mode.ARC, state.mode());
        assertEquals(500, state.rangeBlocks());
        assertEquals(25, state.blocksPerDot());
        assertEquals(123, state.heading(), 1e-9);
        assertEquals(10, state.course(), 1e-9);
        assertEquals(-8, state.crossTrack(), 1e-9);
        assertEquals(12, state.groundSpeed(), 1e-9);
        assertEquals(30, state.etaSeconds(), 1e-9);
        assertEquals(40, state.active().bearing(), 1e-9);
    }

    @Test
    void theHeadingTakesTheShortestWayRoundNorth() {
        var feed = new NavDisplayLiveFeed();
        accept(feed, 350, List.of(), Double.NaN);
        feed.advance(0);
        accept(feed, 10, List.of(), Double.NaN);
        double heading = feed.advance(0.08).heading();
        // About two thirds of the way across north, not back down through south.
        assertTrue(heading < 10 || heading > 350, "Heading was " + heading);
        assertNotEquals(350, heading, 1e-6);
        for (int i = 0; i < 40; i++) heading = feed.advance(0.05).heading();
        assertEquals(10, heading, 0.01);
    }

    @Test
    void waypointsAreEasedWhileTheirNamesStayAndSnapWhenTheyChange() {
        var feed = new NavDisplayLiveFeed();
        accept(feed, 0, List.of(new Waypoint("Home", 0, 100, true)), 0);
        feed.advance(0);
        accept(feed, 0, List.of(new Waypoint("Home", 20, 200, true)), 0);
        var eased = feed.advance(0.08).active();
        assertTrue(eased.bearing() > 0 && eased.bearing() < 20);
        assertTrue(eased.distance() > 100 && eased.distance() < 200);
        accept(feed, 0, List.of(new Waypoint("Dock", 90, 50, true)), 0);
        var snapped = feed.advance(0.001).active();
        assertEquals("Dock", snapped.name());
        assertEquals(90, snapped.bearing(), 0.01);
    }

    @Test
    void aReadingThatAppearsOrVanishesIsTakenAtOnce() {
        var feed = new NavDisplayLiveFeed();
        accept(feed, 0, List.of(), Double.NaN);
        assertTrue(Double.isNaN(feed.advance(0).crossTrack()));
        accept(feed, 0, List.of(), 14);
        assertEquals(14, feed.advance(0.016).crossTrack(), 1e-9);
        accept(feed, 0, List.of(), Double.NaN);
        assertTrue(Double.isNaN(feed.advance(0.016).crossTrack()));
    }

    @Test
    void aFeedNobodyUpdatedGoesStaleAndTheNextSampleSnaps() {
        var feed = new NavDisplayLiveFeed();
        accept(feed, 90, List.of(), 0);
        assertEquals(Status.OK, feed.advance(2.9).status());
        assertEquals(Status.NO_DATA, feed.advance(0.2).status());
        accept(feed, 200, List.of(), 0);
        assertEquals(200, feed.advance(0).heading(), 1e-9, "No sweep in from the old heading");
    }

    @Test
    void aNoDataSampleShowsTheFlag() {
        var feed = new NavDisplayLiveFeed();
        feed.accept(Status.NO_DATA, Mode.ROSE, false, 500, 25, 0, List.of(), Double.NaN, Double.NaN, Double.NaN,
                Double.NaN);
        assertEquals(Status.NO_DATA, feed.advance(0.016).status());
    }
}
