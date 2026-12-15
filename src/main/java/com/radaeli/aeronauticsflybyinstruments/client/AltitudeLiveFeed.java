package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.client.AltitudeDisplayState.Alert;
import com.radaeli.aeronauticsflybyinstruments.client.AltitudeDisplayState.Reference;
import com.radaeli.aeronauticsflybyinstruments.client.AltitudeDisplayState.Status;
import com.radaeli.aeronauticsflybyinstruments.client.AltitudeDisplayState.Unit;

/**
 * The client's view of one Altimeter Module or Vertical Speed Indicator: keeps the last sample the server sent and moves
 * the displayed altitude and vertical speed toward it every frame, so ten samples a second look continuous. Pure and
 * clock-free (the caller passes the frame time), which keeps it testable.
 *
 * <p>The first sample, a sample after a loss of data and a change of reference (the zero moved, not the aircraft) are
 * taken as they are: the needle should not sweep from the old value. A feed nobody has updated for
 * {@link #STALE_SECONDS} goes to the INOP flag, as when the table is out of range of the server or the server has
 * stopped. The vertical speed is eased more slowly than the altitude, like the lag of a real instrument.
 */
final class AltitudeLiveFeed {
    /** Time constant of the altitude smoothing: the display closes about two thirds of the gap in this time. */
    static final double ALTITUDE_SMOOTHING_SECONDS = 0.08;
    /** The same for the vertical speed. */
    static final double VERTICAL_SPEED_SMOOTHING_SECONDS = 0.25;
    /** The server repeats an unchanged feed every second; three seconds without one is a lost feed. */
    static final double STALE_SECONDS = 3;

    private Status status = Status.NO_DATA;
    private Reference reference = Reference.SEA;
    private Unit unit = Unit.BLOCKS_PER_SECOND;
    private Alert alert = Alert.OFF;
    private int selectedAltitude;
    private double targetAltitude = Double.NaN, targetSpeed = Double.NaN;

    private double altitude = Double.NaN, speed = Double.NaN;
    private double sinceSample = Double.POSITIVE_INFINITY;
    private boolean live;

    void accept(Status next, Reference reference, Unit unit, Alert alert, int selectedAltitude, double altitude,
                double verticalSpeed) {
        boolean snap = !live || status == Status.NO_DATA || sinceSample > STALE_SECONDS || reference != this.reference;
        this.status = next;
        this.reference = reference;
        this.unit = unit;
        this.alert = alert;
        this.selectedAltitude = selectedAltitude;
        this.targetAltitude = altitude;
        this.targetSpeed = verticalSpeed;
        this.sinceSample = 0;
        this.live = true;
        if (snap) {
            this.altitude = altitude;
            this.speed = verticalSpeed;
        }
    }

    /** The state to draw after {@code seconds} more have passed. */
    AltitudeDisplayState advance(double seconds) {
        sinceSample += seconds;
        if (!live || status == Status.NO_DATA || sinceSample > STALE_SECONDS) return AltitudeDisplayState.NO_DATA;
        altitude = value(altitude, targetAltitude, 1 - Math.exp(-seconds / ALTITUDE_SMOOTHING_SECONDS));
        speed = value(speed, targetSpeed, 1 - Math.exp(-seconds / VERTICAL_SPEED_SMOOTHING_SECONDS));
        return new AltitudeDisplayState(status, altitude, speed, reference, selectedAltitude, alert, unit);
    }

    /** Eases a value; NaN on either side (a reading appearing or vanishing) takes the target at once. */
    private static double value(double current, double target, double blend) {
        return Double.isNaN(target) || Double.isNaN(current) ? target : current + (target - current) * blend;
    }
}
