package com.radaeli.aeronauticsflybyinstruments.panel;

import com.radaeli.aeronauticsflybyinstruments.attitude.AttitudeReading;
import com.radaeli.aeronauticsflybyinstruments.panel.AttitudeIndicatorFeed.AttitudeSource;
import com.radaeli.aeronauticsflybyinstruments.panel.AttitudeIndicatorFeed.Link;

import java.util.List;
import java.util.Locale;

/**
 * What a Turn Coordinator shows, chosen from the Attitude Reference Units on the table's cable network. Pure: the
 * sampler gathers the candidates from the world and this class decides which one wins. The module reads the nearest
 * unit on the table's aircraft with a fresh reading. {@link Status#OK} has both the turn rate and the slip;
 * {@link Status#DEGRADED} (the unit's nose is near the vertical, where it zeroes the turn rate) has the slip only;
 * without a unit the module is {@link Status#NO_DATA} (the INOP flag). A unit on the ground (a table off an aircraft)
 * counts as OK: it reports level flight.
 */
public final class TurnCoordinatorFeed {
    /** Turn rate change that makes a new sample worth sending to the clients, in degrees per second. */
    static final double TURN_RATE_STEP = 0.1;
    /** Slip change that makes a new sample worth sending, in degrees. */
    static final double SLIP_STEP = 0.25;

    private TurnCoordinatorFeed() {}

    /** Declaration order is the wire order: never reorder. */
    public enum Status {
        OK, DEGRADED, NO_DATA;

        public String id() { return name().toLowerCase(Locale.ROOT); }

        public static Status of(int ordinal) {
            return ordinal >= 0 && ordinal < values().length ? values()[ordinal] : NO_DATA;
        }
    }

    /**
     * One resolved sample. NaN stands for a missing reading ({@code turnRate} while DEGRADED, both without data). The
     * standard rate is echoed so the clients draw what the server holds.
     */
    public record Sample(Status status, Link attitude, double turnRate, double slip, double standardRate) {
        public static final Sample DISCONNECTED = new Sample(Status.NO_DATA, Link.NO_NETWORK, Double.NaN, Double.NaN,
                TurnCoordinatorMath.DEFAULT_STANDARD_RATE);

        /** This sample with the settings of {@code data}, for the states that do not read the network. */
        public Sample withSettings(TurnCoordinatorData data) {
            return new Sample(status, attitude, turnRate, slip, data.standardRate());
        }

        /** Whether {@code other} differs enough from this sample to be worth a packet. */
        public boolean differsFrom(Sample other) {
            if (other == null || status != other.status || attitude != other.attitude
                    || standardRate != other.standardRate) return true;
            return differs(turnRate, other.turnRate, TURN_RATE_STEP) || differs(slip, other.slip, SLIP_STEP);
        }

        private static boolean differs(double a, double b, double step) {
            if (Double.isNaN(a) != Double.isNaN(b)) return true;
            return !Double.isNaN(a) && Math.abs(a - b) >= step;
        }
    }

    /** @param connected whether the table is on a complete cable network */
    public static Sample resolve(boolean connected, List<AttitudeSource> units, TurnCoordinatorData settings) {
        if (!connected) return Sample.DISCONNECTED.withSettings(settings);

        AttitudeSource unit = null;
        boolean unitOnThisVessel = false;
        for (AttitudeSource candidate : units) {
            unitOnThisVessel |= candidate.sameVessel();
            if (candidate.sameVessel() && candidate.fresh() && candidate.reading().hasValues()
                    && (unit == null || candidate.distanceSquared() < unit.distanceSquared())) {
                unit = candidate;
            }
        }
        if (unit == null) {
            Link link = units.isEmpty() ? Link.NONE : unitOnThisVessel ? Link.STALE : Link.OTHER_VESSEL;
            return new Sample(Status.NO_DATA, link, Double.NaN, Double.NaN, settings.standardRate());
        }
        AttitudeReading reading = unit.reading();
        double slip = Double.isFinite(reading.slip()) ? reading.slip() : Double.NaN;
        if (reading.status() == AttitudeReading.Status.DEGRADED || !Double.isFinite(reading.turnRate())) {
            return new Sample(Status.DEGRADED, Link.OK, Double.NaN, slip, settings.standardRate());
        }
        return new Sample(Status.OK, Link.OK, reading.turnRate(), slip, settings.standardRate());
    }
}
