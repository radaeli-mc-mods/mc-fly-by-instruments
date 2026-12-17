package com.radaeli.aeronauticsflybyinstruments.panel;

import com.radaeli.aeronauticsflybyinstruments.attitude.AttitudeReading;
import com.radaeli.aeronauticsflybyinstruments.panel.AttitudeIndicatorFeed.AttitudeSource;
import com.radaeli.aeronauticsflybyinstruments.panel.AttitudeIndicatorFeed.Link;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TurnCoordinatorFeedTest {
    private static AttitudeSource unit(long distance, boolean sameVessel, boolean fresh,
                                       AttitudeReading.Status status, double turnRate, double slip) {
        return new AttitudeSource(distance, sameVessel, fresh,
                new AttitudeReading(status, 0, 0, 90, turnRate, 0, slip, 70, 100));
    }

    private static AttitudeSource flying(double turnRate, double slip) {
        return unit(1, true, true, AttitudeReading.Status.VALID, turnRate, slip);
    }

    private static final TurnCoordinatorData SETTINGS = new TurnCoordinatorData();

    @Test
    void aFlyingUnitGivesBothReadings() {
        var sample = TurnCoordinatorFeed.resolve(true, List.of(flying(2.5, -4)), SETTINGS);
        assertEquals(TurnCoordinatorFeed.Status.OK, sample.status());
        assertEquals(Link.OK, sample.attitude());
        assertEquals(2.5, sample.turnRate());
        assertEquals(-4, sample.slip());
        assertEquals(3, sample.standardRate());
    }

    @Test
    void theNearestUsableUnitWins() {
        var units = List.of(unit(25, true, true, AttitudeReading.Status.VALID, 9, 9),
                unit(4, true, true, AttitudeReading.Status.VALID, 1, 1),
                unit(1, true, false, AttitudeReading.Status.VALID, 7, 7));
        assertEquals(1, TurnCoordinatorFeed.resolve(true, units, SETTINGS).turnRate());
    }

    @Test
    void aDegradedUnitKeepsTheBallButNotTheAircraft() {
        var sample = TurnCoordinatorFeed.resolve(true,
                List.of(unit(1, true, true, AttitudeReading.Status.DEGRADED, 0, 6)), SETTINGS);
        assertEquals(TurnCoordinatorFeed.Status.DEGRADED, sample.status());
        assertTrue(Double.isNaN(sample.turnRate()));
        assertEquals(6, sample.slip());
        assertEquals(Link.OK, sample.attitude());
    }

    @Test
    void aUnitOnTheGroundReadsLevel() {
        var sample = TurnCoordinatorFeed.resolve(true,
                List.of(unit(1, true, true, AttitudeReading.Status.GROUND, 0, 0)), SETTINGS);
        assertEquals(TurnCoordinatorFeed.Status.OK, sample.status());
        assertEquals(0, sample.turnRate());
        assertEquals(0, sample.slip());
    }

    @Test
    void aUnitOnAnotherAircraftIsIgnored() {
        var sample = TurnCoordinatorFeed.resolve(true,
                List.of(unit(1, false, true, AttitudeReading.Status.VALID, 3, 3)), SETTINGS);
        assertEquals(TurnCoordinatorFeed.Status.NO_DATA, sample.status());
        assertEquals(Link.OTHER_VESSEL, sample.attitude());
        assertTrue(Double.isNaN(sample.turnRate()));
        assertTrue(Double.isNaN(sample.slip()));
    }

    @Test
    void aStaleOrUnavailableUnitIsNotUsed() {
        var stale = TurnCoordinatorFeed.resolve(true,
                List.of(unit(1, true, false, AttitudeReading.Status.VALID, 3, 3)), SETTINGS);
        assertEquals(TurnCoordinatorFeed.Status.NO_DATA, stale.status());
        assertEquals(Link.STALE, stale.attitude());
        var unavailable = TurnCoordinatorFeed.resolve(true,
                List.of(unit(1, true, true, AttitudeReading.Status.UNAVAILABLE, 0, 0)), SETTINGS);
        assertEquals(TurnCoordinatorFeed.Status.NO_DATA, unavailable.status());
    }

    @Test
    void withoutAUnitOrANetworkThereIsNoData() {
        var none = TurnCoordinatorFeed.resolve(true, List.of(), SETTINGS);
        assertEquals(TurnCoordinatorFeed.Status.NO_DATA, none.status());
        assertEquals(Link.NONE, none.attitude());
        var disconnected = TurnCoordinatorFeed.resolve(false, List.of(flying(1, 1)), SETTINGS);
        assertEquals(TurnCoordinatorFeed.Status.NO_DATA, disconnected.status());
        assertEquals(Link.NO_NETWORK, disconnected.attitude());
    }

    @Test
    void theStandardRateOfTheSettingsIsEchoed() {
        var data = new TurnCoordinatorData();
        data.setStandardRate(4);
        assertEquals(4, TurnCoordinatorFeed.resolve(true, List.of(flying(1, 1)), data).standardRate());
        assertEquals(4, TurnCoordinatorFeed.resolve(false, List.of(), data).standardRate());
    }

    @Test
    void aSampleIsWorthSendingOnlyWhenSomethingMattersChanged() {
        var base = TurnCoordinatorFeed.resolve(true, List.of(flying(2, 1)), SETTINGS);
        assertFalse(base.differsFrom(base));
        assertFalse(base.differsFrom(TurnCoordinatorFeed.resolve(true, List.of(flying(2.05, 1.2)), SETTINGS)));
        assertTrue(base.differsFrom(TurnCoordinatorFeed.resolve(true, List.of(flying(2.1, 1)), SETTINGS)));
        assertTrue(base.differsFrom(TurnCoordinatorFeed.resolve(true, List.of(flying(2, 1.25)), SETTINGS)));
        assertTrue(base.differsFrom(TurnCoordinatorFeed.resolve(true, List.of(), SETTINGS)));
        var other = new TurnCoordinatorData();
        other.setStandardRate(4);
        assertTrue(base.differsFrom(TurnCoordinatorFeed.resolve(true, List.of(flying(2, 1)), other)));
        assertTrue(base.differsFrom(null));
        var degraded = TurnCoordinatorFeed.resolve(true,
                List.of(unit(1, true, true, AttitudeReading.Status.DEGRADED, 0, 1)), SETTINGS);
        assertTrue(base.differsFrom(degraded));
        assertFalse(degraded.differsFrom(degraded));
    }
}
