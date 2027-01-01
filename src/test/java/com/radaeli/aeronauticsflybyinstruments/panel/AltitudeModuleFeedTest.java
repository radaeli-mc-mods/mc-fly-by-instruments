package com.radaeli.aeronauticsflybyinstruments.panel;

import com.radaeli.aeronauticsflybyinstruments.attitude.AttitudeReading;
import com.radaeli.aeronauticsflybyinstruments.panel.AltitudeModuleData.Kind;
import com.radaeli.aeronauticsflybyinstruments.panel.AltitudeModuleData.Reference;
import com.radaeli.aeronauticsflybyinstruments.panel.AttitudeIndicatorFeed.AttitudeSource;
import com.radaeli.aeronauticsflybyinstruments.panel.AttitudeIndicatorFeed.Link;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AltitudeModuleFeedTest {
    private static final int SEA = 63;

    private static AttitudeSource unit(long distance, boolean sameVessel, boolean fresh,
                                       AttitudeReading.Status status, double altitude, double verticalSpeed) {
        return new AttitudeSource(distance, sameVessel, fresh,
                new AttitudeReading(status, 0, 0, 90, 0, verticalSpeed, 0, altitude, 100));
    }

    private static AttitudeSource flying(double altitude, double verticalSpeed) {
        return unit(1, true, true, AttitudeReading.Status.VALID, altitude, verticalSpeed);
    }

    private static AltitudeModuleData settings(Reference reference, int field) {
        var data = new AltitudeModuleData(Kind.ALTIMETER);
        data.setReference(reference);
        data.setFieldElevation(field);
        return data;
    }

    @Test
    void theAltitudeFollowsTheChosenReference() {
        var units = List.of(flying(163.5, 4));
        var sea = AltitudeModuleFeed.resolve(true, units, settings(Reference.SEA, 80), SEA);
        assertEquals(AltitudeModuleFeed.Status.OK, sea.status());
        assertEquals(100.5, sea.altitude());
        assertEquals(163.5, sea.rawAltitude());
        assertEquals(4, sea.verticalSpeed());
        assertEquals(83.5, AltitudeModuleFeed.resolve(true, units, settings(Reference.FIELD, 80), SEA).altitude());
        assertEquals(163.5, AltitudeModuleFeed.resolve(true, units, settings(Reference.RAW, 80), SEA).altitude());
    }

    @Test
    void aRotatedAircraftReadsTheWorldHeightItsUnitReportsNotTheLocalOne() {
        // The unit reports the world Y of its block through the sublevel pose: a banked airframe changes nothing here.
        var banked = AltitudeModuleFeed.resolve(true, List.of(flying(212.25, 0)), settings(Reference.SEA, 0), SEA);
        assertEquals(149.25, banked.altitude());
    }

    @Test
    void degradedAndGroundReadingsStillKnowTheirAltitude() {
        for (var status : List.of(AttitudeReading.Status.DEGRADED, AttitudeReading.Status.GROUND)) {
            var sample = AltitudeModuleFeed.resolve(true,
                    List.of(unit(1, true, true, status, 70, 0)), settings(Reference.SEA, 0), SEA);
            assertEquals(AltitudeModuleFeed.Status.OK, sample.status(), status.name());
            assertEquals(7, sample.altitude());
        }
    }

    @Test
    void aReadingWithoutAnAltitudeIsNotUsed() {
        var sample = AltitudeModuleFeed.resolve(true, List.of(flying(Double.NaN, 0)), settings(Reference.SEA, 0), SEA);
        assertEquals(AltitudeModuleFeed.Status.NO_DATA, sample.status());
        assertTrue(Double.isNaN(sample.altitude()));
    }

    private static AttitudeIndicatorFeed.AltimeterSource radar(boolean sameVessel, boolean fresh, double height) {
        return new AttitudeIndicatorFeed.AltimeterSource(sameVessel, fresh, true,
                Double.isNaN(height) ? java.util.OptionalDouble.empty() : java.util.OptionalDouble.of(height));
    }

    @Test
    void aboveGroundReadsTheRadarAltimeterAlone() {
        var agl = settings(Reference.AGL, 80);
        var sample = AltitudeModuleFeed.resolve(true, List.of(), List.of(radar(true, true, 40), radar(true, true, 12.5),
                radar(false, true, 3), radar(true, false, 1)), agl, SEA);
        assertEquals(AltitudeModuleFeed.Status.OK, sample.status());
        assertEquals(Link.OK, sample.attitude());
        assertEquals(12.5, sample.altitude(), "the lowest usable height");
        assertTrue(Double.isNaN(sample.verticalSpeed()) && Double.isNaN(sample.rawAltitude()));
        var withUnit = AltitudeModuleFeed.resolve(true, List.of(flying(163.5, 4)), List.of(radar(true, true, 12.5)), agl, SEA);
        assertEquals(12.5, withUnit.altitude());
        assertEquals(4, withUnit.verticalSpeed());
        assertEquals(163.5, withUnit.rawAltitude());
    }

    @Test
    void aboveGroundTellsOutOfRangeFromNoSensor() {
        var agl = settings(Reference.AGL, 0);
        var high = AltitudeModuleFeed.resolve(true, List.of(), List.of(radar(true, true, Double.NaN)), agl, SEA);
        assertEquals(AltitudeModuleFeed.Status.OK, high.status());
        assertTrue(Double.isNaN(high.altitude()));
        // A Reference Unit does not stand in for the missing altimeter.
        var none = AltitudeModuleFeed.resolve(true, List.of(flying(100, 0)), List.of(), agl, SEA);
        assertEquals(AltitudeModuleFeed.Status.NO_DATA, none.status());
        assertEquals(Link.NONE, none.attitude());
        assertEquals(Link.STALE, AltitudeModuleFeed.resolve(true, List.of(), List.of(radar(true, false, 5)), agl, SEA).attitude());
    }

    @Test
    void theNearestUsableUnitWins() {
        var sample = AltitudeModuleFeed.resolve(true, List.of(
                unit(9, true, true, AttitudeReading.Status.VALID, 300, 1),
                unit(4, true, true, AttitudeReading.Status.VALID, 200, 2),
                unit(1, false, true, AttitudeReading.Status.VALID, 900, 3),
                unit(2, true, false, AttitudeReading.Status.VALID, 800, 4)), settings(Reference.RAW, 0), SEA);
        assertEquals(200, sample.altitude());
        assertEquals(2, sample.verticalSpeed());
    }

    @Test
    void whyThereIsNoReadingDependsOnWhatTheNetworkHolds() {
        var data = settings(Reference.SEA, 0);
        assertEquals(Link.NO_NETWORK, AltitudeModuleFeed.resolve(false, List.of(flying(80, 0)), data, SEA).attitude());
        assertEquals(Link.NONE, AltitudeModuleFeed.resolve(true, List.of(), data, SEA).attitude());
        assertEquals(Link.OTHER_VESSEL, AltitudeModuleFeed.resolve(true,
                List.of(unit(1, false, true, AttitudeReading.Status.VALID, 80, 0)), data, SEA).attitude());
        assertEquals(Link.STALE, AltitudeModuleFeed.resolve(true,
                List.of(unit(1, true, false, AttitudeReading.Status.VALID, 80, 0)), data, SEA).attitude());
    }

    @Test
    void theSettingsAreEchoedEvenWithoutData() {
        var data = settings(Reference.FIELD, 55);
        data.setSelectedAltitude(300);
        data.setUnit(AltitudeModuleData.Unit.BLOCKS_PER_MINUTE);
        var sample = AltitudeModuleFeed.resolve(false, List.of(), data, SEA);
        assertEquals(Reference.FIELD, sample.reference());
        assertEquals(55, sample.fieldElevation());
        assertEquals(300, sample.selectedAltitude());
        assertEquals(AltitudeModuleData.Unit.BLOCKS_PER_MINUTE, sample.unit());
    }

    @Test
    void onlyARealChangeIsWorthAPacket() {
        var data = settings(Reference.SEA, 0);
        var base = AltitudeModuleFeed.resolve(true, List.of(flying(100, 1)), data, SEA);
        assertFalse(base.differsFrom(AltitudeModuleFeed.resolve(true, List.of(flying(100.1, 1.05)), data, SEA)));
        assertTrue(base.differsFrom(AltitudeModuleFeed.resolve(true, List.of(flying(100.5, 1)), data, SEA)));
        assertTrue(base.differsFrom(AltitudeModuleFeed.resolve(true, List.of(flying(100, 1.2)), data, SEA)));
        assertTrue(base.differsFrom(base.withAlert(AltitudeAlert.Phase.APPROACHING)));
        assertTrue(base.differsFrom(null));
    }
}
