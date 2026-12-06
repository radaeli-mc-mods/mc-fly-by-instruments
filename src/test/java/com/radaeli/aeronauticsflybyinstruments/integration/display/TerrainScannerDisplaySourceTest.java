package com.radaeli.aeronauticsflybyinstruments.integration.display;

import com.radaeli.aeronauticsflybyinstruments.avionics.ReadingStatus;
import com.radaeli.aeronauticsflybyinstruments.avionics.SensorAvailability;
import com.radaeli.aeronauticsflybyinstruments.sensor.TerrainScanContact;
import com.radaeli.aeronauticsflybyinstruments.sensor.TerrainScanSnapshot;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TerrainScannerDisplaySourceTest {
    private static final RenderedText EN = RenderedText.of("en_us");
    private static final long NOW = 1000, MAX_AGE = 10;
    private static final int WIDE = 40, SIGN = 15;
    private static final SensorAvailability OPERATING = new SensorAvailability(true, NOW);

    /** A contact at the given azimuth, in degrees to the right of the scanner's forward axis. */
    private static TerrainScanContact contact(double distance, double azimuth) {
        double radians = Math.toRadians(azimuth);
        return new TerrainScanContact(0, distance, Math.sin(radians), 0, Math.cos(radians));
    }

    private static TerrainScanSnapshot scan(int sampled, TerrainScanContact... contacts) {
        return new TerrainScanSnapshot(ReadingStatus.VALID, List.of(contacts), sampled, 9, NOW);
    }

    private static String basic(TerrainScanSnapshot reading, boolean compact) {
        return EN.text(TerrainScannerDisplaySource.format(reading, OPERATING, false, 90, NOW, MAX_AGE, compact, WIDE));
    }

    private static String advanced(TerrainScanSnapshot reading, int angle, boolean compact, int columns) {
        return EN.text(TerrainScannerDisplaySource.format(reading, OPERATING, true, angle, NOW, MAX_AGE, compact,
                columns));
    }

    @Test
    void basicScannerShowsTheNearestObstacle() {
        var reading = scan(9, contact(50, 0), contact(34.2, 30));
        assertEquals("OBS: 34 m", basic(reading, false));
        assertEquals("34", basic(reading, true));
    }

    @Test
    void onlyACompleteSweepReportsAClearPath() {
        assertEquals("OBS: CLEAR", basic(scan(9), false));
        assertEquals("CLR", basic(scan(9), true));
        assertEquals("OBS: ---", basic(scan(5), false));
        assertEquals("OBS: 12 m", basic(scan(5, contact(12, 0)), false), "A detected obstacle is still real");
    }

    @Test
    void unavailableFailedAndStaleScansNeverLookClear() {
        assertEquals("OBS: ---", basic(TerrainScanSnapshot.unavailable(9, NOW), false));
        assertEquals("OBS: INOP", basic(TerrainScanSnapshot.failed(9, NOW), false));
        var old = new TerrainScanSnapshot(ReadingStatus.VALID, List.of(), 9, 9, NOW - MAX_AGE - 1);
        assertEquals("OBS: INOP", basic(old, false));
        assertEquals("INOP", EN.text(TerrainScannerDisplaySource.format(scan(9), SensorAvailability.UNKNOWN, false, 90,
                NOW, MAX_AGE, true, WIDE)));
    }

    @Test
    void advancedScannerShowsOneValuePerSector() {
        var reading = scan(9, contact(22, 0), contact(45, 60));
        assertEquals("L: -- F: 22m R: 45m", advanced(reading, 90, false, WIDE));
        assertEquals("-- 22 45", advanced(reading, 90, true, WIDE));
    }

    @Test
    void narrowTargetsGetTheTightForm() {
        var reading = scan(9, contact(22, 0), contact(45, 60));
        assertEquals("L-- F22 R45", advanced(reading, 90, false, SIGN));
    }

    @Test
    void sectorsThatCouldNotBeCheckedAreMarkedUnknown() {
        assertEquals("L: ?? F: 22m R: ??", advanced(scan(5, contact(22, 0)), 90, false, WIDE));
        assertEquals("L: ?? F: -- R: ??", advanced(scan(9), 40, false, WIDE),
                "A narrow aperture has no side sectors");
    }

    @Test
    void advancedStatesMatchTheBasicOnes() {
        assertEquals("OBS: ---", advanced(TerrainScanSnapshot.unavailable(81, NOW), 90, false, WIDE));
        assertEquals("OBS: INOP", advanced(TerrainScanSnapshot.failed(81, NOW), 90, false, WIDE));
    }
}
