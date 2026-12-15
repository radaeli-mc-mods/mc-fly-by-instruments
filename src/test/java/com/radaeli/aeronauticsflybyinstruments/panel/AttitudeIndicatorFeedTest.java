package com.radaeli.aeronauticsflybyinstruments.panel;

import com.radaeli.aeronauticsflybyinstruments.attitude.AttitudeReading;
import com.radaeli.aeronauticsflybyinstruments.panel.AttitudeIndicatorFeed.AltimeterSource;
import com.radaeli.aeronauticsflybyinstruments.panel.AttitudeIndicatorFeed.AttitudeSource;
import com.radaeli.aeronauticsflybyinstruments.panel.AttitudeIndicatorFeed.SpeedSource;
import com.radaeli.aeronauticsflybyinstruments.panel.AttitudeIndicatorFeed.Link;
import com.radaeli.aeronauticsflybyinstruments.panel.AttitudeIndicatorFeed.Status;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.OptionalDouble;

import static org.junit.jupiter.api.Assertions.*;

class AttitudeIndicatorFeedTest {
    private static AttitudeReading reading(AttitudeReading.Status status, double pitch, double roll) {
        return new AttitudeReading(status, pitch, roll, 90, 0, 0, 0, 100);
    }

    private static AttitudeSource unit(long distance, boolean sameVessel, boolean fresh, double pitch, double roll) {
        return new AttitudeSource(distance, sameVessel, fresh, reading(AttitudeReading.Status.VALID, pitch, roll));
    }

    private static AltimeterSource radar(boolean sameVessel, boolean fresh, boolean healthy, Double height) {
        return new AltimeterSource(sameVessel, fresh, healthy,
                height == null ? OptionalDouble.empty() : OptionalDouble.of(height));
    }

    @Test
    void anIncompleteNetworkShowsTheAttFlag() {
        var sample = AttitudeIndicatorFeed.resolve(false, List.of(unit(1, true, true, 5, 6)), List.of(), true);
        assertEquals(Status.NO_DATA, sample.status());
        assertEquals(Link.NO_NETWORK, sample.attitude());
        assertEquals(Link.NO_NETWORK, sample.altimeter());
        assertFalse(sample.altitudeTape());
    }

    @Test
    void theNearestUsableUnitWins() {
        var sample = AttitudeIndicatorFeed.resolve(true, List.of(unit(9, true, true, 1, 1), unit(4, true, true, 7, -8),
                unit(1, false, true, 50, 50), unit(2, true, false, 60, 60)), List.of(), true);
        assertEquals(Status.OK, sample.status());
        assertEquals(Link.OK, sample.attitude());
        assertEquals(7, sample.pitch());
        assertEquals(-8, sample.roll());
    }

    @Test
    void whyAUnitIsNotUsedDependsOnWhatTheNetworkHolds() {
        assertEquals(Link.NONE, AttitudeIndicatorFeed.resolve(true, List.of(), List.of(), true).attitude());
        assertEquals(Link.OTHER_VESSEL, AttitudeIndicatorFeed.resolve(true,
                List.of(unit(1, false, true, 0, 0)), List.of(), true).attitude());
        assertEquals(Link.STALE, AttitudeIndicatorFeed.resolve(true,
                List.of(unit(1, true, false, 0, 0), unit(2, false, true, 0, 0)), List.of(), true).attitude());
        var stale = AttitudeIndicatorFeed.resolve(true, List.of(unit(1, true, false, 3, 3)), List.of(), true);
        assertEquals(Status.NO_DATA, stale.status());
        assertEquals(0, stale.pitch(), "A lost unit leaves no old attitude behind");
    }

    @Test
    void aUnitWithoutValuesIsNotUsable() {
        var silent = new AttitudeSource(1, true, true, AttitudeReading.unavailable(100));
        assertEquals(Link.STALE, AttitudeIndicatorFeed.resolve(true, List.of(silent), List.of(), true).attitude());
    }

    @Test
    void groundAndDegradedReadingsMapToTheDisplayStatus() {
        var ground = new AttitudeSource(1, true, true, reading(AttitudeReading.Status.GROUND, 0, 0));
        assertEquals(Status.OK, AttitudeIndicatorFeed.resolve(true, List.of(ground), List.of(), true).status());
        var degraded = new AttitudeSource(1, true, true, reading(AttitudeReading.Status.DEGRADED, 88, 12));
        var sample = AttitudeIndicatorFeed.resolve(true, List.of(degraded), List.of(), true);
        assertEquals(Status.DEGRADED, sample.status());
        assertEquals(12, sample.roll());
    }

    @Test
    void theLowestUsableAltimeterGivesTheHeight() {
        var sample = AttitudeIndicatorFeed.resolve(true, List.of(unit(1, true, true, 0, 0)),
                List.of(radar(true, true, true, 40.0), radar(true, true, true, 12.5), radar(true, false, true, 3.0),
                        radar(false, true, true, 1.0), radar(true, true, false, 2.0)), true);
        assertEquals(Link.OK, sample.altimeter());
        assertTrue(sample.altitudeTape());
        assertEquals(12.5, sample.agl());
    }

    @Test
    void anAltimeterWithNoGroundInRangeKeepsTheTapeWithDashes() {
        var sample = AttitudeIndicatorFeed.resolve(true, List.of(unit(1, true, true, 0, 0)),
                List.of(radar(true, true, true, null)), true);
        assertEquals(Link.OK, sample.altimeter());
        assertTrue(sample.altitudeTape());
        assertTrue(Double.isNaN(sample.agl()));
    }

    @Test
    void theTapeNeedsBothTheSettingAndAnAltimeterOnTheNetwork() {
        var units = List.of(unit(1, true, true, 0, 0));
        assertFalse(AttitudeIndicatorFeed.resolve(true, units, List.of(), true).altitudeTape(), "no altimeter");
        assertEquals(Link.NONE, AttitudeIndicatorFeed.resolve(true, units, List.of(), true).altimeter());
        var off = AttitudeIndicatorFeed.resolve(true, units, List.of(radar(true, true, true, 20.0)), false);
        assertFalse(off.altitudeTape(), "switched off");
        assertTrue(Double.isNaN(off.agl()));
        assertEquals(Link.OK, off.altimeter(), "the screen still reports the link");
        var broken = AttitudeIndicatorFeed.resolve(true, units, List.of(radar(true, true, false, null)), true);
        assertTrue(broken.altitudeTape(), "a failing altimeter still has its tape, with dashes");
        assertEquals(Link.STALE, broken.altimeter());
        assertEquals(Link.OTHER_VESSEL, AttitudeIndicatorFeed.resolve(true, units,
                List.of(radar(false, true, true, 5.0)), true).altimeter());
    }

    @Test
    void anAltimeterFaultNeverBlanksTheHorizon() {
        var sample = AttitudeIndicatorFeed.resolve(true, List.of(unit(1, true, true, 4, 9)),
                List.of(radar(true, false, true, 30.0)), true);
        assertEquals(Status.OK, sample.status());
        assertEquals(4, sample.pitch());
    }

    @Test
    void onlyRealChangesAreWorthAPacket() {
        var base = new AttitudeIndicatorFeed.Sample(Status.OK, Link.OK, Link.OK, 10, 20, 100, true);
        assertFalse(base.differsFrom(new AttitudeIndicatorFeed.Sample(Status.OK, Link.OK, Link.OK, 10.1, 20.1, 100.2, true)));
        assertTrue(base.differsFrom(new AttitudeIndicatorFeed.Sample(Status.OK, Link.OK, Link.OK, 10.3, 20, 100, true)));
        assertTrue(base.differsFrom(new AttitudeIndicatorFeed.Sample(Status.OK, Link.OK, Link.OK, 10, 20, 100.6, true)));
        assertTrue(base.differsFrom(new AttitudeIndicatorFeed.Sample(Status.OK, Link.OK, Link.OK, 10, 20, Double.NaN, true)));
        assertTrue(base.differsFrom(new AttitudeIndicatorFeed.Sample(Status.DEGRADED, Link.OK, Link.OK, 10, 20, 100, true)));
        assertTrue(base.differsFrom(new AttitudeIndicatorFeed.Sample(Status.OK, Link.OK, Link.OK, 10, 20, 100, false)));
        assertTrue(base.differsFrom(null));
        var inverted = new AttitudeIndicatorFeed.Sample(Status.OK, Link.OK, Link.OK, 0, 179.9, Double.NaN, false);
        assertFalse(inverted.differsFrom(new AttitudeIndicatorFeed.Sample(Status.OK, Link.OK, Link.OK, 0, -179.9, Double.NaN, false)),
                "Roll wraps at 180: a small step across it is small");
    }

    @Test
    void wireOrderIsStable() {
        assertEquals(List.of(Status.OK, Status.DEGRADED, Status.NO_DATA), List.of(Status.values()));
        assertEquals(Link.NO_NETWORK, Link.of(99));
    }

    private static SpeedSource speed(long distance, boolean sameVessel, boolean fresh, Double value) {
        return new SpeedSource(distance, sameVessel, fresh,
                value == null ? OptionalDouble.empty() : OptionalDouble.of(value));
    }

    @Test
    void theNearestUsableVelocitySensorOnThisAircraftGivesTheSpeed() {
        var sample = AttitudeIndicatorFeed.resolve(true, List.of(unit(1, true, true, 0, 0)), List.of(),
                List.of(speed(9, true, true, 12.0), speed(4, true, true, -3.5), speed(1, true, true, null)),
                true, true);
        assertEquals(Link.OK, sample.velocity());
        assertEquals(-3.5, sample.speed(), 1e-9, "the nearest sensor with a reading wins, signed");
        assertTrue(sample.speedTape());
    }

    @Test
    void velocitySensorsOnAnotherAircraftOrWithoutFreshReadingsAreNamed() {
        var otherVessel = AttitudeIndicatorFeed.resolve(true, List.of(unit(1, true, true, 0, 0)), List.of(),
                List.of(speed(1, false, true, 20.0)), true, true);
        assertEquals(Link.OTHER_VESSEL, otherVessel.velocity());
        assertTrue(Double.isNaN(otherVessel.speed()));
        assertTrue(otherVessel.speedTape(), "the tape stays on while a sensor is on the network");

        var stale = AttitudeIndicatorFeed.resolve(true, List.of(unit(1, true, true, 0, 0)), List.of(),
                List.of(speed(1, true, false, 20.0)), true, true);
        assertEquals(Link.STALE, stale.velocity());

        var none = AttitudeIndicatorFeed.resolve(true, List.of(unit(1, true, true, 0, 0)), List.of(),
                List.of(), true, true);
        assertEquals(Link.NONE, none.velocity());
        assertFalse(none.speedTape(), "no sensor, no tape");
    }

    @Test
    void theSpeedTapeNeedsItsSettingAndAnyVelocitySensor() {
        var units = List.of(unit(1, true, true, 0, 0));
        var off = AttitudeIndicatorFeed.resolve(true, units, List.of(), List.of(speed(1, true, true, 20.0)), true, false);
        assertFalse(off.speedTape());
        assertEquals(20, off.speed(), 1e-9, "the reading is still resolved; only the tape is off");
    }

    @Test
    void theSpeedAloneDoesNotCountAsAnAttitudeSource() {
        var sample = AttitudeIndicatorFeed.resolve(true, List.of(), List.of(), List.of(speed(1, true, true, 20.0)),
                true, true);
        assertEquals(Status.NO_DATA, sample.status());
        assertEquals(Link.NONE, sample.attitude());
        assertEquals(Link.OK, sample.velocity());
    }

    @Test
    void aSpeedStepIsWorthASampleButANaNIsNot() {
        var base = new AttitudeIndicatorFeed.Sample(Status.OK, Link.OK, Link.OK, 10, 20, 100, true, Link.OK, 20, true);
        assertFalse(base.differsFrom(new AttitudeIndicatorFeed.Sample(Status.OK, Link.OK, Link.OK, 10, 20, 100, true,
                Link.OK, 20.2, true)));
        assertTrue(base.differsFrom(new AttitudeIndicatorFeed.Sample(Status.OK, Link.OK, Link.OK, 10, 20, 100, true,
                Link.OK, 21, true)));
        assertTrue(base.differsFrom(new AttitudeIndicatorFeed.Sample(Status.OK, Link.OK, Link.OK, 10, 20, 100, true,
                Link.OK, Double.NaN, true)));
        assertTrue(base.differsFrom(new AttitudeIndicatorFeed.Sample(Status.OK, Link.OK, Link.OK, 10, 20, 100, true,
                Link.STALE, 20, true)));
        assertTrue(base.differsFrom(new AttitudeIndicatorFeed.Sample(Status.OK, Link.OK, Link.OK, 10, 20, 100, true,
                Link.OK, 20, false)));
    }

    private static AttitudeSource flyingAt(double altitude) {
        return new AttitudeSource(1, true, true,
                new AttitudeReading(AttitudeReading.Status.VALID, 1, 2, 90, 0, 0, 0, altitude, 100));
    }

    private static AttitudeIndicatorFeed.Sample tape(AttitudeIndicatorData.AltitudeSource source, Double radarHeight,
                                                     double altitude, double zero) {
        return AttitudeIndicatorFeed.resolve(true, List.of(flyingAt(altitude)),
                radarHeight == null ? List.of() : List.of(radar(true, true, true, radarHeight)), List.of(), true, false,
                source, zero);
    }

    @Test
    void theRadioSourceKeepsTheTapeAsBefore() {
        var sample = tape(AttitudeIndicatorData.AltitudeSource.RADIO, 42.0, 300, 63);
        assertFalse(sample.baro());
        assertEquals(42, sample.agl());
        assertFalse(tape(AttitudeIndicatorData.AltitudeSource.RADIO, null, 300, 63).altitudeTape(),
                "Without a Radar Altimeter the radio tape is off");
    }

    @Test
    void theBaroSourceReadsTheUnitsAltitudeInTheReferenceWithoutARadar() {
        var sample = tape(AttitudeIndicatorData.AltitudeSource.BARO, null, 300, 63);
        assertTrue(sample.baro());
        assertTrue(sample.altitudeTape());
        assertEquals(237, sample.agl());
        assertEquals(-3, tape(AttitudeIndicatorData.AltitudeSource.BARO, 5.0, 60, 63).agl(), "Below sea level");
    }

    @Test
    void autoReadsTheRadarBelowAHundredBlocksAndTheBarometerAbove() {
        assertFalse(tape(AttitudeIndicatorData.AltitudeSource.AUTO, 40.0, 300, 63).baro());
        assertEquals(40, tape(AttitudeIndicatorData.AltitudeSource.AUTO, 40.0, 300, 63).agl());
        var high = tape(AttitudeIndicatorData.AltitudeSource.AUTO, 150.0, 300, 63);
        assertTrue(high.baro());
        assertEquals(237, high.agl());
        var noGround = tape(AttitudeIndicatorData.AltitudeSource.AUTO, null, 300, 63);
        assertTrue(noGround.baro());
        assertEquals(237, noGround.agl());
    }

    @Test
    void anOldSampleCallKeepsTheRadioBehaviour() {
        var sample = AttitudeIndicatorFeed.resolve(true, List.of(unit(1, true, true, 5, 6)), List.of(radar(true, true, true, 12.0)), true);
        assertFalse(sample.baro());
        assertEquals(12, sample.agl());
    }
}
