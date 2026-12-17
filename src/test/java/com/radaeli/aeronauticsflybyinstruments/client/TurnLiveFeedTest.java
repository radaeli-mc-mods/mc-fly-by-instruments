package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.client.TurnCoordinatorDisplayState.Status;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TurnLiveFeedTest {
    @Test
    void withoutAFeedTheFlagShows() {
        assertEquals(Status.NO_DATA, new TurnLiveFeed().advance(0.05).status());
    }

    @Test
    void theFirstSampleIsTakenAsItIs() {
        var feed = new TurnLiveFeed();
        feed.accept(Status.OK, 3, 7.5, 3);
        var state = feed.advance(0.016);
        assertEquals(Status.OK, state.status());
        assertEquals(20, state.wingAngle(), 1e-9);
        assertEquals(-0.5, state.ball(), 1e-9);
        assertEquals(3, state.turnRate(), 1e-9);
    }

    @Test
    void theAircraftEasesTowardItsTargetWithoutOvershooting() {
        var feed = new TurnLiveFeed();
        feed.accept(Status.OK, 0, 0, 3);
        feed.advance(0.05);
        feed.accept(Status.OK, 3, 0, 3);
        var state = feed.advance(0.05);
        assertTrue(state.wingAngle() > 0 && state.wingAngle() < 20, "eased: " + state.wingAngle());
        double previous = state.wingAngle();
        for (int i = 0; i < 100; i++) {
            state = feed.advance(0.02);
            assertTrue(state.wingAngle() >= previous - 1e-12 && state.wingAngle() <= 20 + 1e-9);
            previous = state.wingAngle();
        }
        assertEquals(20, state.wingAngle(), 0.05);
    }

    @Test
    void theBallOvershootsALittleAndSettles() {
        var feed = new TurnLiveFeed();
        feed.accept(Status.OK, 0, 0, 3);
        feed.advance(0.016);
        feed.accept(Status.OK, 0, -7.5, 3); // target ball +0.5
        double peak = 0;
        double last = 0;
        // Well inside the three seconds after which a feed counts as lost.
        for (int i = 0; i < 250; i++) {
            last = feed.advance(0.01).ball();
            peak = Math.max(peak, last);
        }
        assertTrue(peak > 0.5, "a little past the target: " + peak);
        assertTrue(peak < 0.5 * 1.1, "limited overshoot: " + peak);
        assertEquals(0.5, last, 0.005);
    }

    @Test
    void theBallDoesNotLeaveTheTube() {
        var feed = new TurnLiveFeed();
        feed.accept(Status.OK, 0, 0, 3);
        feed.advance(0.016);
        feed.accept(Status.OK, 0, -90, 3); // target ball +1, beyond the stop
        for (int i = 0; i < 250; i++) {
            double ball = feed.advance(0.01).ball();
            assertTrue(ball <= 1 && ball >= -1, "ball " + ball);
        }
    }

    @Test
    void aLongFrameStaysStable() {
        var feed = new TurnLiveFeed();
        feed.accept(Status.OK, 0, 0, 3);
        feed.advance(0.016);
        feed.accept(Status.OK, 0, 15, 3);
        double ball = feed.advance(2).ball();
        assertTrue(Double.isFinite(ball) && ball >= -1 && ball <= 1);
    }

    @Test
    void aDegradedFeedHidesTheAircraftAndKeepsTheBall() {
        var feed = new TurnLiveFeed();
        feed.accept(Status.DEGRADED, Double.NaN, -7.5, 3);
        var state = feed.advance(0.016);
        assertEquals(Status.DEGRADED, state.status());
        assertTrue(Double.isNaN(state.wingAngle()));
        assertEquals(0.5, state.ball(), 1e-9);
        assertFalse(state.showsAircraft());
        assertTrue(state.showsBall());
    }

    @Test
    void theAircraftReappearsAtOnceAfterADegradedSpell() {
        var feed = new TurnLiveFeed();
        feed.accept(Status.DEGRADED, Double.NaN, 0, 3);
        feed.advance(0.05);
        feed.accept(Status.OK, 3, 0, 3);
        assertEquals(20, feed.advance(0.05).wingAngle(), 1e-9);
    }

    @Test
    void aLostFeedShowsTheFlagAndTheNextSampleSnaps() {
        var feed = new TurnLiveFeed();
        feed.accept(Status.OK, 3, 0, 3);
        feed.advance(0.05);
        var state = feed.advance(TurnLiveFeed.STALE_SECONDS + 0.5);
        assertEquals(Status.NO_DATA, state.status());
        assertFalse(state.showsBall());
        feed.accept(Status.OK, -3, 0, 3);
        assertEquals(-20, feed.advance(0.016).wingAngle(), 1e-9);
    }

    @Test
    void aSampleWithoutDataShowsTheFlag() {
        var feed = new TurnLiveFeed();
        feed.accept(Status.OK, 3, 0, 3);
        feed.advance(0.05);
        feed.accept(Status.NO_DATA, Double.NaN, Double.NaN, 3);
        assertEquals(Status.NO_DATA, feed.advance(0.05).status());
    }
}
