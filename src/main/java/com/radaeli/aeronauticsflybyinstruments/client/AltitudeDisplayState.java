package com.radaeli.aeronauticsflybyinstruments.client;

/**
 * What the Altimeter Module and the Vertical Speed Indicator show at one instant: the contract between the client feed
 * ({@link AltitudeDisplayClient}, filled from the server) and {@link AltimeterDisplayLayout} / {@link VsiDisplayLayout}.
 * One state serves both modules: the altimeter ignores {@code unit}, the VSI ignores the altitude fields.
 *
 * <p>Distances in blocks, vertical speed in blocks per second (positive climbing). The layouts convert to blocks per
 * minute themselves when {@code unit} asks for it.
 *
 * @param status           {@link Status#NO_DATA} draws the INOP flag and dashes, never a frozen value
 * @param altitude         altitude in the active reference (may be negative: below sea level or the field)
 * @param verticalSpeed    damped vertical speed, blocks per second
 * @param reference        which zero the altitude uses: sea level, a field elevation, or raw world Y
 * @param selectedAltitude the altitude bug, in the same reference
 * @param alert            the altitude alert phase; the layout blinks {@link Alert#APPROACHING} itself
 * @param unit             VSI display unit
 */
record AltitudeDisplayState(Status status, double altitude, double verticalSpeed, Reference reference,
                            int selectedAltitude, Alert alert, Unit unit) {
    enum Status {
        /**
         * The sensor answers: the ARU reads VALID, DEGRADED or GROUND (altitude stays valid in all three). In AGL the
         * altitude is NaN while the Radar Altimeter has no ground in range.
         */
        OK,
        /** No reference unit, incomplete network or a stale feed. */
        NO_DATA
    }

    /** Altitude reference (plan: SEA default, FIELD = "QFE", RAW = world Y, AGL = Radar Altimeter). */
    enum Reference {
        SEA("SEA"), FIELD("FLD"), RAW("RAW"), AGL("AGL");

        final String label;

        Reference(String label) {
            this.label = label;
        }
    }

    enum Alert {
        OFF,
        /** Within 20 blocks of the selected altitude before capturing it: blinks. */
        APPROACHING,
        /** Captured, then more than 10 blocks away: steady. */
        DEVIATION
    }

    enum Unit { BLOCKS_PER_SECOND, BLOCKS_PER_MINUTE }

    static final AltitudeDisplayState NO_DATA = new AltitudeDisplayState(Status.NO_DATA, Double.NaN, Double.NaN,
            Reference.SEA, 0, Alert.OFF, Unit.BLOCKS_PER_SECOND);

    boolean valid() {
        return status == Status.OK && Double.isFinite(altitude);
    }

    /** Whether the alert LED and the ALT flag are lit at this game time: steady on deviation, 2 Hz blink approaching. */
    boolean alertLit(long millis) {
        if (status != Status.OK) return false;
        return alert == Alert.DEVIATION || (alert == Alert.APPROACHING && (millis / 250) % 2 == 0);
    }
}
