package com.radaeli.aeronauticsflybyinstruments.panel;

import com.radaeli.aeronauticsflybyinstruments.panel.AltitudeAlert.Phase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AltitudeAlertTest {
    /** An alert that has flown far from the selected altitude, so it is armed. */
    private static AltitudeAlert armed(int selected) {
        var alert = new AltitudeAlert();
        alert.update(true, selected + 200, selected);
        return alert;
    }

    @Test
    void aFreshAlertOnTheGroundStaysQuietEvenWithTheDefaultSelection() {
        var alert = new AltitudeAlert();
        assertEquals(Phase.OFF, alert.update(true, 2, 0));
        assertEquals(Phase.OFF, alert.update(true, 0, 0));
    }

    @Test
    void approachingBlinksWithinTwentyBlocksAndCaptureSilencesIt() {
        var alert = armed(500);
        assertEquals(Phase.OFF, alert.update(true, 540, 500));
        assertEquals(Phase.OFF, alert.update(true, 521, 500));
        assertEquals(Phase.APPROACHING, alert.update(true, 519, 500));
        assertEquals(Phase.APPROACHING, alert.update(true, 511, 500));
        assertEquals(Phase.OFF, alert.update(true, 509, 500));
        assertTrue(alert.captured());
        assertEquals(Phase.OFF, alert.update(true, 505, 500));
    }

    @Test
    void leavingACapturedAltitudeBeyondTenBlocksIsADeviation() {
        var alert = armed(500);
        alert.update(true, 500, 500);
        assertEquals(Phase.OFF, alert.update(true, 508, 500));
        assertEquals(Phase.DEVIATION, alert.update(true, 511, 500));
        assertEquals(Phase.DEVIATION, alert.update(true, 480, 500));
        assertEquals(Phase.OFF, alert.update(true, 495, 500), "Back within ten blocks ends the deviation");
    }

    @Test
    void movingAwayThenBackReArmsAfterSixtyBlocks() {
        var alert = armed(500);
        alert.update(true, 500, 500);
        assertEquals(Phase.DEVIATION, alert.update(true, 530, 500));
        assertEquals(Phase.DEVIATION, alert.update(true, 559, 500));
        assertEquals(Phase.OFF, alert.update(true, 561, 500), "A new leg: the capture is dropped");
        assertFalse(alert.captured());
        assertEquals(Phase.APPROACHING, alert.update(true, 515, 500));
    }

    @Test
    void aNewSelectionStartsANewApproach() {
        var alert = armed(500);
        alert.update(true, 500, 500);
        assertTrue(alert.captured());
        assertEquals(Phase.OFF, alert.update(true, 500, 800));
        assertFalse(alert.captured());
        assertEquals(Phase.APPROACHING, alert.update(true, 785, 800));
    }

    @Test
    void aDisabledAlertOrMissingAltitudeIsOffButKeepsItsState() {
        var alert = armed(500);
        assertEquals(Phase.OFF, alert.update(false, 515, 500));
        assertEquals(Phase.APPROACHING, alert.update(true, 515, 500));
        assertEquals(Phase.OFF, alert.update(true, Double.NaN, 500));
        assertEquals(Phase.APPROACHING, alert.update(true, 515, 500));
        alert.update(true, 500, 500);
        alert.update(true, Double.NaN, 500);
        assertTrue(alert.captured());
    }

    @Test
    void resetForgetsEverything() {
        var alert = armed(500);
        alert.update(true, 500, 500);
        alert.reset();
        assertFalse(alert.captured());
        assertEquals(Phase.OFF, alert.update(true, 510, 500));
    }

    @Test
    void severitiesMatchTheLampChannel() {
        assertEquals(0, Phase.OFF.severity());
        assertEquals(1, Phase.APPROACHING.severity());
        assertEquals(2, Phase.DEVIATION.severity());
        assertEquals(Phase.DEVIATION, Phase.of(2));
        assertEquals(Phase.OFF, Phase.of(9));
    }
}
