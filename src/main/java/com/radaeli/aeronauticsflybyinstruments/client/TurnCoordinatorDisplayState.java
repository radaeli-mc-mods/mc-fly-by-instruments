package com.radaeli.aeronauticsflybyinstruments.client;

/**
 * What the Turn Coordinator shows at one instant: the contract between the client feed (filled from the server and
 * smoothed every frame) and {@link TurnCoordinatorDisplayLayout}. Values are already in display terms, so the layout
 * only draws: the feed turns the rates into them with
 * {@link com.radaeli.aeronauticsflybyinstruments.panel.TurnCoordinatorMath} and eases them.
 *
 * @param status    {@link Status#NO_DATA} draws the INOP flag only; {@link Status#DEGRADED} the ATT flag and the ball,
 *                  without the aircraft (the unit zeroes the turn rate near the vertical: a level aircraft would lie)
 * @param wingAngle bank of the miniature aircraft, degrees, positive right wing down
 * @param ball      ball along the tube, -1 left stop to 1 right stop
 * @param turnRate  turn rate in degrees per second (positive right), for the digital readout of the 2x2
 */
record TurnCoordinatorDisplayState(Status status, double wingAngle, double ball, double turnRate) {
    enum Status {
        /** Turn rate and slip valid (also a unit on the ground: level aircraft, centred ball). */
        OK,
        /** The unit reads DEGRADED: slip valid, turn rate not. */
        DEGRADED,
        /** No reference unit, incomplete network or a stale feed. */
        NO_DATA
    }

    static final TurnCoordinatorDisplayState NO_DATA =
            new TurnCoordinatorDisplayState(Status.NO_DATA, Double.NaN, Double.NaN, Double.NaN);

    /** Whether the miniature aircraft is drawn. */
    boolean showsAircraft() {
        return status == Status.OK && Double.isFinite(wingAngle);
    }

    /** Whether the ball is drawn. */
    boolean showsBall() {
        return status != Status.NO_DATA && Double.isFinite(ball);
    }
}
