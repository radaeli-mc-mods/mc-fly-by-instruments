package com.radaeli.aeronauticsflybyinstruments.integration.display;

import com.radaeli.aeronauticsflybyinstruments.attitude.AttitudeReading;
import com.radaeli.aeronauticsflybyinstruments.avionics.SensorAvailability;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.radaeli.aeronauticsflybyinstruments.integration.display.AttitudeDisplaySource.Content.FULL;
import static com.radaeli.aeronauticsflybyinstruments.integration.display.AttitudeDisplaySource.Content.HEADING;
import static com.radaeli.aeronauticsflybyinstruments.integration.display.AttitudeDisplaySource.Content.PITCH_ROLL;
import static org.junit.jupiter.api.Assertions.assertEquals;

class AttitudeDisplaySourceTest {
    private static final RenderedText EN = RenderedText.of("en_us");
    private static final long NOW = 1000, MAX_AGE = 10;
    private static final SensorAvailability OPERATING = new SensorAvailability(true, NOW);

    private static AttitudeReading reading(AttitudeReading.Status status, double pitch, double roll, double heading) {
        return new AttitudeReading(status, pitch, roll, heading, 0, 0, 0, NOW);
    }

    private static List<String> lines(AttitudeReading reading, AttitudeDisplaySource.Content content,
                                      boolean compact, int rows) {
        return EN.lines(AttitudeDisplaySource.format(reading, OPERATING, NOW, MAX_AGE, content, compact, rows));
    }

    private static final AttitudeReading BANKED = reading(AttitudeReading.Status.VALID, 4.2, -12.4, 45);

    @Test
    void eachContentModeWritesItsReadings() {
        assertEquals(List.of("HDG 045°"), lines(BANKED, HEADING, false, 4));
        assertEquals(List.of("P +04° R -12°"), lines(BANKED, PITCH_ROLL, false, 4));
        assertEquals(List.of("HDG 045°", "P +04° R -12°"), lines(BANKED, FULL, false, 4));
        assertEquals(List.of("HDG 045° P +04° R -12°"), lines(BANKED, FULL, false, 1));
    }

    @Test
    void compactModeKeepsOnlyNumbers() {
        assertEquals(List.of("045"), lines(BANKED, HEADING, true, 1));
        assertEquals(List.of("+04 -12"), lines(BANKED, PITCH_ROLL, true, 1));
        assertEquals(List.of("045 +04 -12"), lines(BANKED, FULL, true, 1));
    }

    @Test
    void headingWrapsAndZeroHasNoMinusSign() {
        var north = reading(AttitudeReading.Status.VALID, -0.4, 0.4, 359.7);
        assertEquals(List.of("HDG 000°", "P +00° R +00°"), lines(north, FULL, false, 2));
    }

    @Test
    void degradedReadingsBlankTheValuesTheUnitIsHolding() {
        var vertical = reading(AttitudeReading.Status.DEGRADED, 88, 15, 270);
        assertEquals(List.of("HDG ---", "P +88° R ---"), lines(vertical, FULL, false, 2));
        assertEquals(List.of("---"), lines(vertical, HEADING, true, 1));
    }

    @Test
    void unavailableReadingsShowDashes() {
        var missing = AttitudeReading.unavailable(0);
        assertEquals(List.of("HDG ---", "P --- R ---"), lines(missing, FULL, false, 2));
        assertEquals(List.of("--- ---"), lines(missing, PITCH_ROLL, true, 1));
    }

    @Test
    void groundReadingsAreShownAsLevelFlight() {
        var ground = reading(AttitudeReading.Status.GROUND, 0, 0, 0);
        assertEquals(List.of("HDG 000°", "P +00° R +00°"), lines(ground, FULL, false, 2));
    }

    @Test
    void silentOrStaleUnitsShowInopAndBlankTheSecondRow() {
        assertEquals(List.of("ATT INOP", ""), EN.lines(AttitudeDisplaySource.format(BANKED, SensorAvailability.UNKNOWN,
                NOW, MAX_AGE, FULL, false, 4)));
        var old = new AttitudeReading(AttitudeReading.Status.VALID, 4, 1, 45, 0, 0, 0, NOW - MAX_AGE - 1);
        assertEquals(List.of("HDG INOP"), lines(old, HEADING, false, 4));
        assertEquals(List.of("INOP"), lines(old, FULL, true, 1));
    }

    @Test
    void theAltitudeIsCountedFromSeaLevelAndTheVerticalSpeedIsSigned() {
        var flying = new AttitudeReading(AttitudeReading.Status.VALID, 0, 0, 90, 0, -2.46, 0, 163.4, NOW);
        assertEquals(List.of("ALT 100"), EN.lines(AttitudeDisplaySource.format(flying, OPERATING, NOW, MAX_AGE,
                AttitudeDisplaySource.Content.ALTITUDE, false, 1, 63)));
        assertEquals(List.of("VS -2.5"), EN.lines(AttitudeDisplaySource.format(flying, OPERATING, NOW, MAX_AGE,
                AttitudeDisplaySource.Content.VERTICAL_SPEED, false, 1, 63)));
        assertEquals(List.of("100"), EN.lines(AttitudeDisplaySource.format(flying, OPERATING, NOW, MAX_AGE,
                AttitudeDisplaySource.Content.ALTITUDE, true, 1, 63)));
    }

    @Test
    void theTurnRateAndTheSlipShowTheirSide() {
        var turning = new AttitudeReading(AttitudeReading.Status.VALID, 0, 0, 90, 2.54, 0, 3.2, 70, NOW);
        var other = new AttitudeReading(AttitudeReading.Status.VALID, 0, 0, 90, -1.0, 0, -4.6, 70, NOW);
        var level = new AttitudeReading(AttitudeReading.Status.VALID, 0, 0, 90, 0.01, 0, 0.2, 70, NOW);
        assertEquals(List.of("TURN R2.5"), EN.lines(AttitudeDisplaySource.format(turning, OPERATING, NOW, MAX_AGE,
                AttitudeDisplaySource.Content.TURN_RATE, false, 1)));
        assertEquals(List.of("TURN L1.0"), EN.lines(AttitudeDisplaySource.format(other, OPERATING, NOW, MAX_AGE,
                AttitudeDisplaySource.Content.TURN_RATE, false, 1)));
        assertEquals(List.of("TURN 0.0"), EN.lines(AttitudeDisplaySource.format(level, OPERATING, NOW, MAX_AGE,
                AttitudeDisplaySource.Content.TURN_RATE, false, 1)));
        // A positive slip (force to the right) puts the ball on the left.
        assertEquals(List.of("SLIP L3"), EN.lines(AttitudeDisplaySource.format(turning, OPERATING, NOW, MAX_AGE,
                AttitudeDisplaySource.Content.SLIP, false, 1)));
        assertEquals(List.of("SLIP R5"), EN.lines(AttitudeDisplaySource.format(other, OPERATING, NOW, MAX_AGE,
                AttitudeDisplaySource.Content.SLIP, false, 1)));
        assertEquals(List.of("SLIP 0"), EN.lines(AttitudeDisplaySource.format(level, OPERATING, NOW, MAX_AGE,
                AttitudeDisplaySource.Content.SLIP, false, 1)));
        assertEquals(List.of("R2.5"), EN.lines(AttitudeDisplaySource.format(turning, OPERATING, NOW, MAX_AGE,
                AttitudeDisplaySource.Content.TURN_RATE, true, 1)));
        assertEquals(List.of("L3"), EN.lines(AttitudeDisplaySource.format(turning, OPERATING, NOW, MAX_AGE,
                AttitudeDisplaySource.Content.SLIP, true, 1)));
    }

    @Test
    void aDegradedUnitBlanksTheTurnRateButKeepsTheSlip() {
        var degraded = new AttitudeReading(AttitudeReading.Status.DEGRADED, 85, 0, 90, 0, 0, 6.0, 70, NOW);
        assertEquals(List.of("TURN ---"), EN.lines(AttitudeDisplaySource.format(degraded, OPERATING, NOW, MAX_AGE,
                AttitudeDisplaySource.Content.TURN_RATE, false, 1)));
        assertEquals(List.of("SLIP L6"), EN.lines(AttitudeDisplaySource.format(degraded, OPERATING, NOW, MAX_AGE,
                AttitudeDisplaySource.Content.SLIP, false, 1)));
        var lost = new SensorAvailability(false, NOW);
        assertEquals(List.of("TURN INOP"), EN.lines(AttitudeDisplaySource.format(degraded, lost, NOW, MAX_AGE,
                AttitudeDisplaySource.Content.TURN_RATE, false, 1)));
        assertEquals(List.of("SLIP INOP"), EN.lines(AttitudeDisplaySource.format(degraded, lost, NOW, MAX_AGE,
                AttitudeDisplaySource.Content.SLIP, false, 1)));
    }

    @Test
    void aReadingWithoutAnAltitudeShowsDashesAndALostSensorShowsInop() {
        var old = reading(AttitudeReading.Status.VALID, 1, 2, 3);
        assertEquals(List.of("ALT ---"), EN.lines(AttitudeDisplaySource.format(old, OPERATING, NOW, MAX_AGE,
                AttitudeDisplaySource.Content.ALTITUDE, false, 1, 63)));
        assertEquals(List.of("ALT INOP"), EN.lines(AttitudeDisplaySource.format(old, new SensorAvailability(false, NOW),
                NOW, MAX_AGE, AttitudeDisplaySource.Content.ALTITUDE, false, 1, 63)));
        assertEquals(List.of("VS INOP"), EN.lines(AttitudeDisplaySource.format(old, new SensorAvailability(false, NOW),
                NOW, MAX_AGE, AttitudeDisplaySource.Content.VERTICAL_SPEED, false, 1, 63)));
    }
}
