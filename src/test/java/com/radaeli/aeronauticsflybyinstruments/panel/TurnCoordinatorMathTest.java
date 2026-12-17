package com.radaeli.aeronauticsflybyinstruments.panel;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TurnCoordinatorMathTest {
    @Test
    void theStandardRateMeetsTheMarkWithTheRightWingDownForARightTurn() {
        assertEquals(20, TurnCoordinatorMath.wingAngle(3, 3), 1e-9);
        assertEquals(-20, TurnCoordinatorMath.wingAngle(-3, 3), 1e-9);
        assertEquals(0, TurnCoordinatorMath.wingAngle(0, 3), 1e-9);
    }

    @Test
    void theAngleScalesWithTheConfiguredStandardRate() {
        assertEquals(10, TurnCoordinatorMath.wingAngle(3, 6), 1e-9);
        assertEquals(20, TurnCoordinatorMath.wingAngle(1.5, 1.5), 1e-9);
        assertEquals(15, TurnCoordinatorMath.wingAngle(1.5, 2), 1e-9);
    }

    @Test
    void theAircraftStopsAtTwiceTheStandardRate() {
        assertEquals(40, TurnCoordinatorMath.wingAngle(6, 3), 1e-9);
        assertEquals(40, TurnCoordinatorMath.wingAngle(90, 3), 1e-9);
        assertEquals(-40, TurnCoordinatorMath.wingAngle(-90, 3), 1e-9);
    }

    @Test
    void aMissingRateHasNoAircraft() {
        assertTrue(Double.isNaN(TurnCoordinatorMath.wingAngle(Double.NaN, 3)));
        assertTrue(Double.isNaN(TurnCoordinatorMath.wingAngle(Double.POSITIVE_INFINITY, 3)));
    }

    @Test
    void anInvalidStandardRateFallsBackToTheDefault() {
        assertEquals(20, TurnCoordinatorMath.wingAngle(3, 0), 1e-9);
        assertEquals(20, TurnCoordinatorMath.wingAngle(3, Double.NaN), 1e-9);
    }

    @Test
    void aPositiveSlipPutsTheBallOnTheLeft() {
        assertTrue(TurnCoordinatorMath.ballOffset(5) < 0);
        assertTrue(TurnCoordinatorMath.ballOffset(-5) > 0);
        assertEquals(0, TurnCoordinatorMath.ballOffset(0), 1e-9);
        assertEquals(-1.0 / 3, TurnCoordinatorMath.ballOffset(5), 1e-9);
    }

    @Test
    void theBallStopsAtTheEndsOfTheTube() {
        assertEquals(-1, TurnCoordinatorMath.ballOffset(TurnCoordinatorMath.BALL_FULL_SCALE_DEGREES), 1e-9);
        assertEquals(1, TurnCoordinatorMath.ballOffset(-40), 1e-9);
        assertEquals(-1, TurnCoordinatorMath.ballOffset(40), 1e-9);
        assertTrue(Double.isNaN(TurnCoordinatorMath.ballOffset(Double.NaN)));
    }

    @Test
    void theStandardRateIsSnappedToItsStepAndRange() {
        assertEquals(3, TurnCoordinatorMath.clampStandardRate(3), 0);
        assertEquals(2.5, TurnCoordinatorMath.clampStandardRate(2.6), 0);
        assertEquals(1.5, TurnCoordinatorMath.clampStandardRate(0.2), 0);
        assertEquals(6, TurnCoordinatorMath.clampStandardRate(99), 0);
        assertEquals(TurnCoordinatorMath.DEFAULT_STANDARD_RATE, TurnCoordinatorMath.clampStandardRate(Double.NaN), 0);
    }
}
