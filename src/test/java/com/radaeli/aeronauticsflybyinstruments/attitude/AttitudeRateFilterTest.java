package com.radaeli.aeronauticsflybyinstruments.attitude;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The always-on smoothing of the turn rate and slip. */
class AttitudeRateFilterTest {
    /** A filter past its settling tick, primed with zeros. */
    private static AttitudeRateFilter primed() {
        var filter = new AttitudeRateFilter();
        filter.reset();
        filter.accept(9, 9);
        filter.accept(0, 0);
        return filter;
    }

    @Test
    void theTickRightAfterAResetIsDroppedAndTheNextOneIsTakenAsItIs() {
        var filter = new AttitudeRateFilter();
        filter.reset();
        filter.accept(500, 500);
        assertEquals(0, filter.turnRate(), 0);
        assertEquals(0, filter.slip(), 0);
        filter.accept(3, -2);
        assertEquals(3, filter.turnRate(), 0);
        assertEquals(-2, filter.slip(), 0);
    }

    @Test
    void aStepConvergesWithTheTimeConstant() {
        var filter = primed();
        int ticks = (int) Math.round(AttitudeRateFilter.TURN_RATE_TAU_SECONDS * AttitudeRateFilter.TICKS_PER_SECOND);
        for (int i = 0; i < ticks; i++) filter.accept(3, 0);
        // After one time constant: 1 - 1/e of the step.
        assertEquals(3 * (1 - Math.exp(-1)), filter.turnRate(), 0.01);
        for (int i = 0; i < 100; i++) filter.accept(3, 0);
        assertEquals(3, filter.turnRate(), 1.0E-6);
        assertEquals(0, filter.slip(), 1.0E-9);
    }

    @Test
    void slipIsSmoothedMoreThanTheTurnRate() {
        var filter = primed();
        for (int i = 0; i < 5; i++) filter.accept(10, 10);
        assertTrue(filter.turnRate() > filter.slip());
        assertTrue(filter.slip() > 0);
    }

    @Test
    void aRampIsFollowedWithAConstantLag() {
        var filter = primed();
        double slope = 0.2; // per tick
        double lag = 0;
        for (int tick = 1; tick <= 200; tick++) {
            filter.accept(slope * tick, 0);
            lag = slope * tick - filter.turnRate();
        }
        // Steady-state lag of a first-order filter on a ramp: slope * tau in ticks.
        double expected = slope * AttitudeRateFilter.TURN_RATE_TAU_SECONDS * AttitudeRateFilter.TICKS_PER_SECOND;
        assertEquals(expected, lag, expected * 0.1);
    }

    @Test
    void aSingleTickTremorIsAttenuated() {
        var filter = primed();
        filter.accept(40, 10);
        assertTrue(filter.turnRate() < 10);
        assertTrue(filter.slip() < 2);
    }

    @Test
    void resetDropsTheHistory() {
        var filter = primed();
        for (int i = 0; i < 100; i++) filter.accept(6, 4);
        filter.reset();
        assertEquals(0, filter.turnRate(), 0);
        assertEquals(0, filter.slip(), 0);
        filter.accept(80, 80);
        filter.accept(1, 1);
        assertEquals(1, filter.turnRate(), 0);
        assertEquals(1, filter.slip(), 0);
    }
}
