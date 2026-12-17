package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.client.TurnCoordinatorDisplayState.Status;
import com.radaeli.aeronauticsflybyinstruments.panel.TurnCoordinatorMath;

/**
 * The client's view of one Turn Coordinator: keeps the last sample the server sent and moves what is drawn toward it
 * every frame, so ten samples a second look continuous. Pure and clock-free (the caller passes the frame time), which
 * keeps it testable. Same shape as {@link AltitudeLiveFeed}.
 *
 * <p>The miniature aircraft eases with a first-order lag, like the inertia of a gyroscope. The ball is a
 * second-order spring-damper, so it overshoots a little and settles, like the liquid of an inclinometer. The first
 * sample, a sample after a loss of data and one after {@link #STALE_SECONDS} without any are taken as they are: nothing
 * should sweep from an old value. A feed nobody has updated for {@link #STALE_SECONDS} goes to the INOP flag.
 */
final class TurnLiveFeed {
    /** Time constant of the aircraft: it closes about two thirds of the gap in this time. */
    static final double AIRCRAFT_SMOOTHING_SECONDS = 0.3;
    /** Damping ratio of the ball (0.7: a slight overshoot, about 5 percent, no oscillation). */
    static final double BALL_DAMPING = 0.7;
    /** Natural frequency of the ball, radians per second. */
    static final double BALL_FREQUENCY = 6;
    /** The server repeats an unchanged feed every second; three seconds without one is a lost feed. */
    static final double STALE_SECONDS = 3;
    /** Longest step of the ball integration, seconds (well under the ball's period, so the integration is stable). */
    private static final double MAX_STEP = 1.0 / 120;
    /** The most a single frame advances the ball, seconds: after a long pause the ball just settles. */
    private static final double MAX_FRAME = 0.5;

    private Status status = Status.NO_DATA;
    private double targetWing = Double.NaN, targetBall = Double.NaN, targetRate = Double.NaN;

    private double wing = Double.NaN, ball = Double.NaN, ballSpeed, rate = Double.NaN;
    private double sinceSample = Double.POSITIVE_INFINITY;
    private boolean live;

    /**
     * @param turnRate     degrees per second, positive right; NaN when the unit cannot tell (DEGRADED)
     * @param slip         degrees, positive when the force points right
     * @param standardRate degrees per second at which the aircraft meets its mark
     */
    void accept(Status next, double turnRate, double slip, double standardRate) {
        boolean snap = !live || status == Status.NO_DATA || sinceSample > STALE_SECONDS;
        this.status = next;
        this.targetWing = next == Status.OK ? TurnCoordinatorMath.wingAngle(turnRate, standardRate) : Double.NaN;
        this.targetBall = TurnCoordinatorMath.ballOffset(slip);
        this.targetRate = next == Status.OK ? turnRate : Double.NaN;
        this.sinceSample = 0;
        this.live = true;
        if (snap) {
            wing = targetWing;
            ball = targetBall;
            ballSpeed = 0;
            rate = targetRate;
        }
    }

    /** The state to draw after {@code seconds} more have passed. */
    TurnCoordinatorDisplayState advance(double seconds) {
        sinceSample += seconds;
        if (!live || status == Status.NO_DATA || sinceSample > STALE_SECONDS) return TurnCoordinatorDisplayState.NO_DATA;
        double blend = 1 - Math.exp(-seconds / AIRCRAFT_SMOOTHING_SECONDS);
        wing = value(wing, targetWing, blend);
        rate = value(rate, targetRate, blend);
        advanceBall(Math.min(seconds, MAX_FRAME));
        return new TurnCoordinatorDisplayState(status, wing, ball, rate);
    }

    private void advanceBall(double seconds) {
        if (Double.isNaN(targetBall) || Double.isNaN(ball)) {
            ball = targetBall;
            ballSpeed = 0;
            return;
        }
        double stiffness = BALL_FREQUENCY * BALL_FREQUENCY;
        double damping = 2 * BALL_DAMPING * BALL_FREQUENCY;
        double left = seconds;
        while (left > 1.0e-9) {
            double step = Math.min(left, MAX_STEP);
            // Semi-implicit Euler: the speed first, then the position with the new speed.
            ballSpeed += (stiffness * (targetBall - ball) - damping * ballSpeed) * step;
            ball += ballSpeed * step;
            left -= step;
        }
        // The ball stops against the ends of the tube.
        if (ball > 1 || ball < -1) {
            ball = Math.clamp(ball, -1, 1);
            ballSpeed = 0;
        }
    }

    /** Eases a value; NaN on either side (a reading appearing or vanishing) takes the target at once. */
    private static double value(double current, double target, double blend) {
        return Double.isNaN(target) || Double.isNaN(current) ? target : current + (target - current) * blend;
    }
}
