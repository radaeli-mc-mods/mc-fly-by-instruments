package com.radaeli.aeronauticsflybyinstruments.fms;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NavMathTest {
    @Test
    void bearingsAreDegreesClockwiseFromNorthAndMinusZIsNorth() {
        assertEquals(0, NavMath.bearingDegrees(0, 0, 0, -10), 1e-9);
        assertEquals(90, NavMath.bearingDegrees(0, 0, 10, 0), 1e-9);
        assertEquals(180, NavMath.bearingDegrees(0, 0, 0, 10), 1e-9);
        assertEquals(270, NavMath.bearingDegrees(0, 0, -10, 0), 1e-9);
        assertEquals(45, NavMath.bearingDegrees(0, 0, 10, -10), 1e-9);
        assertEquals(0, NavMath.bearingDegrees(3, 3, 3, 3), "The same point reads as north");
        assertEquals(Math.toDegrees(FmsMountedPose.bearing(1, 2, -30, 40)) + 360,
                NavMath.bearingDegrees(1, 2, -30, 40), 1e-9, "The FMS convention, folded into 0-360");
    }

    @Test
    void anglesFoldIntoZeroToThreeSixty() {
        assertEquals(350, NavMath.normalizeDegrees(-10), 1e-9);
        assertEquals(0, NavMath.normalizeDegrees(360), 1e-9);
        assertEquals(10, NavMath.normalizeDegrees(730), 1e-9);
    }

    @Test
    void crossTrackIsPositiveRightOfTheCourse() {
        // Course due north, from (0, 0) to (0, -100): east is on the right.
        assertEquals(10, NavMath.crossTrack(0, 0, 0, -100, 10, -50), 1e-9);
        assertEquals(-10, NavMath.crossTrack(0, 0, 0, -100, -10, -50), 1e-9);
        assertEquals(0, NavMath.crossTrack(0, 0, 0, -100, 0, -50), 1e-9);
        // Course due east: south is on the right.
        assertEquals(7, NavMath.crossTrack(0, 0, 100, 0, 40, 7), 1e-9);
        assertEquals(-7, NavMath.crossTrack(0, 0, 100, 0, 40, -7), 1e-9);
        // Course due south: west is on the right; due west: north is on the right.
        assertEquals(4, NavMath.crossTrack(0, 0, 0, 100, -4, 30), 1e-9);
        assertEquals(4, NavMath.crossTrack(0, 0, -100, 0, -30, -4), 1e-9);
    }

    @Test
    void crossTrackIsPerpendicularDistanceOnADiagonalAndExtendsPastTheEnds() {
        // Course north-east: a point on its right (south-east) by 10 along the perpendicular.
        double side = 10 / Math.sqrt(2);
        assertEquals(10, NavMath.crossTrack(0, 0, 100, -100, side, side), 1e-9);
        assertEquals(10, NavMath.crossTrack(0, 0, 0, -100, 10, 500), 1e-9, "Past the origin");
        assertEquals(-10, NavMath.crossTrack(0, 0, 0, -100, -10, -500), 1e-9, "Past the waypoint");
    }

    @Test
    void withoutACourseOrAPositionTheDeviationIsUnknown() {
        assertTrue(Double.isNaN(NavMath.crossTrack(5, 5, 5, 5, 0, 0)), "Origin on the waypoint");
        assertTrue(Double.isNaN(NavMath.crossTrack(0, 0, 0, -10, Double.NaN, 0)));
    }

    @Test
    void groundSpeedIsTheHorizontalPartOfTheSensorAxis() {
        assertEquals(10, NavMath.groundSpeed(10, 1, 0), 1e-9);
        assertEquals(10, NavMath.groundSpeed(-10, 0, -1), 1e-9, "A sensor pointing backward reads negative");
        assertEquals(6, NavMath.groundSpeed(10, 0.6, 0), 1e-9, "A pitched nose: only the horizontal part counts");
        assertEquals(0, NavMath.groundSpeed(10, 0, 0), 1e-9, "A sensor pointing straight up sees nothing horizontal");
        assertTrue(Double.isNaN(NavMath.groundSpeed(Double.NaN, 1, 0)));
    }

    @Test
    void closingSpeedProjectsTheVelocityOnTheWayToThePoint() {
        // Sensor on the nose pointing north, 10 b/s; the waypoint is due north: closing at 10.
        assertEquals(10, NavMath.closingSpeed(10, 0, -1, 0, -100), 1e-9);
        // Waypoint due east: no closing at all.
        assertEquals(0, NavMath.closingSpeed(10, 0, -1, 100, 0), 1e-9);
        // Waypoint behind: opening.
        assertEquals(-10, NavMath.closingSpeed(10, 0, -1, 0, 100), 1e-9);
        // 60 degrees off the track: cos 60 of the speed.
        assertEquals(5, NavMath.closingSpeed(10, 0, -1, Math.sin(Math.PI / 3) * 100, -Math.cos(Math.PI / 3) * 100), 1e-9);
        // A sensor facing backward on an aircraft flying toward the point still closes.
        assertEquals(10, NavMath.closingSpeed(-10, 0, 1, 0, -100), 1e-9);
        assertTrue(Double.isNaN(NavMath.closingSpeed(10, 0, -1, 0, 0)), "On the point");
        assertTrue(Double.isNaN(NavMath.closingSpeed(Double.NaN, 0, -1, 0, -100)));
    }

    @Test
    void theEtaIsTheDistanceOverTheClosingSpeed() {
        assertEquals(20, NavMath.eta(200, 10), 1e-9);
        assertEquals(0, NavMath.eta(0, 10), 1e-9);
    }

    @Test
    void theEtaIsUnknownWithZeroSlowOrNegativeSpeed() {
        assertTrue(Double.isNaN(NavMath.eta(200, 0)));
        assertTrue(Double.isNaN(NavMath.eta(200, NavMath.MIN_CLOSING_SPEED)), "At the threshold");
        assertTrue(Double.isNaN(NavMath.eta(200, 0.01)));
        assertTrue(Double.isNaN(NavMath.eta(200, -5)), "Moving away");
        assertEquals(200 / 0.06, NavMath.eta(200, 0.06), 1e-9);
        assertTrue(Double.isNaN(NavMath.eta(Double.NaN, 10)));
        assertTrue(Double.isNaN(NavMath.eta(200, Double.NaN)));
        assertTrue(Double.isNaN(NavMath.eta(-1, 10)));
    }
}
