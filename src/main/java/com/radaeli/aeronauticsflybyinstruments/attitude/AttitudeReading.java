package com.radaeli.aeronauticsflybyinstruments.attitude;

/**
 * One published attitude sample. {@link Status#GROUND} is a block that is not on a moving
 * aircraft: it reports level flight (0, 0, 0) as a valid reading. {@link Status#DEGRADED} keeps the
 * last defined roll and heading while the nose is nearly vertical.
 *
 * <p>{@code altitude} is the world Y of the unit (the centre of its block, through the sublevel pose when it is on an
 * aircraft), in blocks, and stays valid in {@link Status#VALID}, {@link Status#DEGRADED} and {@link Status#GROUND}:
 * the zero is chosen where the value is read (sea level, a field elevation or none; see AltitudeModuleData).
 * {@code NaN} when unknown. {@code verticalSpeed} is in blocks per second, positive climbing.
 */
public record AttitudeReading(Status status, double pitch, double roll, double heading, double turnRate,
                              double verticalSpeed, double slip, double altitude, long gameTime) {
    public enum Status {
        VALID, DEGRADED, GROUND, UNAVAILABLE;

        public String lowerName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** A reading without an altitude (readings built before the unit reported one). */
    public AttitudeReading(Status status, double pitch, double roll, double heading, double turnRate,
                           double verticalSpeed, double slip, long gameTime) {
        this(status, pitch, roll, heading, turnRate, verticalSpeed, slip, Double.NaN, gameTime);
    }

    public static AttitudeReading unavailable(long gameTime) {
        return new AttitudeReading(Status.UNAVAILABLE, 0, 0, 0, 0, 0, 0, Double.NaN, gameTime);
    }

    /** Whether the reading carries a usable altitude: any status but unavailable, with a finite value. */
    public boolean hasAltitude() {
        return hasValues() && Double.isFinite(altitude);
    }

    public boolean hasValues() {
        return status != Status.UNAVAILABLE;
    }
}
