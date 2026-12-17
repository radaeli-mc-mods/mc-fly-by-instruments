package com.radaeli.aeronauticsflybyinstruments.panel;

/**
 * The Turn Coordinator's two indications, from the Attitude Reference Unit's rates (docs/turn-coordinator-plan.md §3.2
 * and §3.3). Pure: the client feed, the CC peripheral and the display layout all use these, so they always agree.
 */
public final class TurnCoordinatorMath {
    /** Bank of the miniature aircraft at the standard rate: the L / R marks of the dial, in degrees. */
    public static final double STANDARD_MARK_DEGREES = 20;
    /** The aircraft stops against its stop at this multiple of the standard rate (twice: ±40 degrees). */
    public static final double SATURATION = 2;
    /** Lateral specific force that puts the ball against the end of the tube, in degrees of slip. */
    public static final double BALL_FULL_SCALE_DEGREES = 15;
    /** Standard rate limits and step, degrees per second (default 3: a 360 in two minutes). */
    public static final double MIN_STANDARD_RATE = 1.5;
    public static final double MAX_STANDARD_RATE = 6;
    public static final double STANDARD_RATE_STEP = 0.5;
    public static final double DEFAULT_STANDARD_RATE = 3;

    private TurnCoordinatorMath() {}

    /**
     * Bank of the miniature aircraft in degrees, positive with the right wing down (turning right), limited to
     * ±{@code STANDARD_MARK_DEGREES × SATURATION}. NaN for a missing rate.
     */
    public static double wingAngle(double turnRate, double standardRate) {
        if (!Double.isFinite(turnRate)) return Double.NaN;
        double rate = Double.isFinite(standardRate) && standardRate > 0 ? standardRate : DEFAULT_STANDARD_RATE;
        double limit = STANDARD_MARK_DEGREES * SATURATION;
        return Math.clamp(turnRate / rate * STANDARD_MARK_DEGREES, -limit, limit);
    }

    /**
     * Ball position along the tube, -1 (left stop) to 1 (right stop), 0 centred. A positive slip (force to the
     * aircraft's right) moves the ball left, as in a real inclinometer. NaN for a missing slip.
     */
    public static double ballOffset(double slip) {
        if (!Double.isFinite(slip)) return Double.NaN;
        return Math.clamp(-slip / BALL_FULL_SCALE_DEGREES, -1, 1);
    }

    /** A standard rate snapped to the step and limited to the allowed range. */
    public static double clampStandardRate(double rate) {
        if (!Double.isFinite(rate)) return DEFAULT_STANDARD_RATE;
        double snapped = Math.round(rate / STANDARD_RATE_STEP) * STANDARD_RATE_STEP;
        return Math.clamp(snapped, MIN_STANDARD_RATE, MAX_STANDARD_RATE);
    }
}
