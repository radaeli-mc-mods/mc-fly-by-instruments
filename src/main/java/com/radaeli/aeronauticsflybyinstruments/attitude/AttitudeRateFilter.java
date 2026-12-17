package com.radaeli.aeronauticsflybyinstruments.attitude;

/**
 * Always-on smoothing of the unit's turn rate and slip (docs/turn-coordinator.md). Both come from finite differences of
 * a single tick (the turn rate multiplies a heading step by 20, the slip a second difference of the position by 400),
 * so any tremor of the physics shows up amplified. A first-order low pass (EMA) per tick removes it; it is independent
 * of the pilot's damping setting, which only acts on pitch, roll and heading.
 *
 * <p>Pure and stateful: {@link #reset()} drops the history (first tick, no host, a jump of the sublevel), and the
 * first value after the settling tick that follows a reset is taken as it is.
 */
final class AttitudeRateFilter {
    static final double TICKS_PER_SECOND = 20;
    /** Time constant of the turn rate, seconds. Starting value, to be validated in game. */
    static final double TURN_RATE_TAU_SECONDS = 0.25;
    /** Time constant of the slip, seconds. Starting value, to be validated in game. */
    static final double SLIP_TAU_SECONDS = 0.5;

    private final double turnAlpha;
    private final double slipAlpha;
    /** Ticks after a reset whose values are dropped: the slip needs two velocities, the first is a spike. */
    static final int SETTLE_TICKS = 1;

    private boolean primed;
    private int settling = SETTLE_TICKS;
    private double turnRate;
    private double slip;

    AttitudeRateFilter() {
        this(TURN_RATE_TAU_SECONDS, SLIP_TAU_SECONDS);
    }

    AttitudeRateFilter(double turnTau, double slipTau) {
        this.turnAlpha = alpha(turnTau);
        this.slipAlpha = alpha(slipTau);
    }

    /** Weight of the new sample for a time constant, at one tick per sample. */
    static double alpha(double tauSeconds) {
        return 1 - Math.exp(-1.0 / (TICKS_PER_SECOND * tauSeconds));
    }

    void reset() {
        primed = false;
        settling = SETTLE_TICKS;
        turnRate = 0;
        slip = 0;
    }

    /** Feeds one tick's raw values. */
    void accept(double rawTurnRate, double rawSlip) {
        if (settling > 0) {
            settling--;
            turnRate = 0;
            slip = 0;
            return;
        }
        if (!primed) {
            turnRate = rawTurnRate;
            slip = rawSlip;
            primed = true;
            return;
        }
        turnRate += turnAlpha * (rawTurnRate - turnRate);
        slip += slipAlpha * (rawSlip - slip);
    }

    double turnRate() { return turnRate; }

    double slip() { return slip; }
}
