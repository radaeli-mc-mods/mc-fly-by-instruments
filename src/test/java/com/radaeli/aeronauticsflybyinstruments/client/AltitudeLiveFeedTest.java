package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.client.AltitudeDisplayState.Alert;
import com.radaeli.aeronauticsflybyinstruments.client.AltitudeDisplayState.Reference;
import com.radaeli.aeronauticsflybyinstruments.client.AltitudeDisplayState.Status;
import com.radaeli.aeronauticsflybyinstruments.client.AltitudeDisplayState.Unit;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AltitudeLiveFeedTest {
    private static void accept(AltitudeLiveFeed feed, Status status, Reference reference, double altitude, double speed) {
        feed.accept(status, reference, Unit.BLOCKS_PER_SECOND, Alert.OFF, 100, altitude, speed);
    }

    @Test
    void withoutAFeedTheFlagShows() {
        assertEquals(Status.NO_DATA, new AltitudeLiveFeed().advance(0.05).status());
    }

    @Test
    void theFirstSampleIsTakenAsItIs() {
        var feed = new AltitudeLiveFeed();
        accept(feed, Status.OK, Reference.SEA, 120, 5);
        var state = feed.advance(0.016);
        assertEquals(120, state.altitude(), 1e-9);
        assertEquals(5, state.verticalSpeed(), 1e-9);
        assertEquals(100, state.selectedAltitude());
    }

    @Test
    void laterSamplesAreEasedTowardTheTarget() {
        var feed = new AltitudeLiveFeed();
        accept(feed, Status.OK, Reference.SEA, 100, 0);
        feed.advance(0.05);
        accept(feed, Status.OK, Reference.SEA, 110, 4);
        var state = feed.advance(0.05);
        assertTrue(state.altitude() > 100 && state.altitude() < 110, "eased: " + state.altitude());
        assertTrue(state.verticalSpeed() > 0 && state.verticalSpeed() < 4);
        for (int i = 0; i < 40; i++) state = feed.advance(0.05 / 10);
        assertEquals(110, feed.advance(2.0).altitude(), 1e-2);
    }

    @Test
    void aReferenceChangeJumpsInsteadOfSweeping() {
        var feed = new AltitudeLiveFeed();
        accept(feed, Status.OK, Reference.SEA, 100, 0);
        feed.advance(0.05);
        accept(feed, Status.OK, Reference.FIELD, 37, 0);
        var state = feed.advance(0.001);
        assertEquals(37, state.altitude(), 1e-6);
        assertEquals(Reference.FIELD, state.reference());
    }

    @Test
    void aFeedNobodyUpdatesGoesStale() {
        var feed = new AltitudeLiveFeed();
        accept(feed, Status.OK, Reference.SEA, 100, 0);
        assertEquals(Status.OK, feed.advance(1).status());
        assertEquals(Status.NO_DATA, feed.advance(AltitudeLiveFeed.STALE_SECONDS).status());
        accept(feed, Status.OK, Reference.SEA, 140, 0);
        assertEquals(140, feed.advance(0.001).altitude(), 1e-6, "A feed back after a loss snaps");
    }

    @Test
    void aMissingReadingTakesEffectAtOnce() {
        var feed = new AltitudeLiveFeed();
        accept(feed, Status.OK, Reference.SEA, 100, 3);
        feed.advance(0.05);
        accept(feed, Status.OK, Reference.SEA, 100, Double.NaN);
        assertTrue(Double.isNaN(feed.advance(0.05).verticalSpeed()));
    }
}
