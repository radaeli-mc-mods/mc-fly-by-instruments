package com.radaeli.aeronauticsflybyinstruments.panel;

import com.radaeli.aeronauticsflybyinstruments.panel.AttitudeIndicatorFeed.AltimeterSource;
import com.radaeli.aeronauticsflybyinstruments.panel.AttitudeIndicatorFeed.AttitudeSource;
import com.radaeli.aeronauticsflybyinstruments.panel.AttitudeIndicatorFeed.Link;

import java.util.List;
import java.util.Locale;

/**
 * What an Altimeter Module and a Vertical Speed Indicator show, chosen from the Attitude Reference Units on the
 * table's cable network. Pure: the sampler gathers the candidates from the world and this class decides which one wins
 * and puts the altitude in the module's reference. Both instruments read the nearest Attitude Reference Unit on the
 * table's aircraft with a fresh reading; the altitude is valid while that unit is {@code VALID}, {@code DEGRADED} or
 * {@code GROUND}. Without one the module is {@link Status#NO_DATA} (the INOP flag).
 *
 * <p>An Altimeter Module set to {@link AltitudeModuleData.Reference#AGL} reads the Radar Altimeters instead and needs no
 * Attitude Reference Unit: the lowest height wins, as on the Attitude Indicator's tape. A healthy altimeter with no
 * ground in range is {@link Status#OK} without an altitude (dashes); none at all is {@code NO_DATA}.
 */
public final class AltitudeModuleFeed {
    /** Altitude change that makes a new sample worth sending to the clients, in blocks. */
    static final double ALTITUDE_STEP = 0.25;
    /** Vertical speed change that makes a new sample worth sending, in blocks per second. */
    static final double VERTICAL_SPEED_STEP = 0.1;

    private AltitudeModuleFeed() {}

    /** Whether the module has an altitude. Declaration order is the wire order: never reorder. */
    public enum Status {
        OK, NO_DATA;

        public String id() { return name().toLowerCase(Locale.ROOT); }

        public static Status of(int ordinal) {
            return ordinal >= 0 && ordinal < values().length ? values()[ordinal] : NO_DATA;
        }
    }

    /**
     * One resolved sample. NaN stands for a missing reading. {@code altitude} is in the module's reference,
     * {@code rawAltitude} is the world Y (what "zero on the runway" takes); the settings are echoed so the clients draw
     * what the server holds. {@code attitude} is the state of the sensor the altitude comes from: the Reference Unit, or
     * the Radar Altimeter in {@code AGL}. {@code alert} is the phase the table's alert has reached.
     */
    public record Sample(Status status, Link attitude, double altitude, double rawAltitude, double verticalSpeed,
                         AltitudeModuleData.Reference reference, int fieldElevation, int selectedAltitude,
                         boolean alertEnabled, AltitudeAlert.Phase alert, AltitudeModuleData.Unit unit) {
        public static final Sample DISCONNECTED = new Sample(Status.NO_DATA, Link.NO_NETWORK, Double.NaN, Double.NaN,
                Double.NaN, AltitudeModuleData.Reference.SEA, 0, 0, true, AltitudeAlert.Phase.OFF,
                AltitudeModuleData.Unit.BLOCKS_PER_SECOND);

        /** This sample with the settings of {@code data}, for the states that do not read the network. */
        public Sample withSettings(AltitudeModuleData data) {
            return new Sample(status, attitude, altitude, rawAltitude, verticalSpeed, data.reference(),
                    data.fieldElevation(), data.selectedAltitude(), data.alertEnabled(), alert, data.unit());
        }

        public Sample withAlert(AltitudeAlert.Phase phase) {
            return new Sample(status, attitude, altitude, rawAltitude, verticalSpeed, reference, fieldElevation,
                    selectedAltitude, alertEnabled, phase, unit);
        }

        /** Whether {@code other} differs enough from this sample to be worth a packet. */
        public boolean differsFrom(Sample other) {
            if (other == null || status != other.status || attitude != other.attitude || reference != other.reference
                    || fieldElevation != other.fieldElevation || selectedAltitude != other.selectedAltitude
                    || alertEnabled != other.alertEnabled || alert != other.alert || unit != other.unit) return true;
            return differs(altitude, other.altitude, ALTITUDE_STEP)
                    || differs(verticalSpeed, other.verticalSpeed, VERTICAL_SPEED_STEP);
        }

        private static boolean differs(double a, double b, double step) {
            if (Double.isNaN(a) != Double.isNaN(b)) return true;
            return !Double.isNaN(a) && Math.abs(a - b) >= step;
        }
    }

    /**
     * @param connected whether the table is on a complete cable network
     * @param seaLevel  the Y of sea level in the table's dimension
     */
    public static Sample resolve(boolean connected, List<AttitudeSource> units, AltitudeModuleData settings,
                                 int seaLevel) {
        return resolve(connected, units, List.of(), settings, seaLevel);
    }

    /** @param altimeters the Radar Altimeters on the network, for the {@code AGL} reference */
    public static Sample resolve(boolean connected, List<AttitudeSource> units, List<AltimeterSource> altimeters,
                                 AltitudeModuleData settings, int seaLevel) {
        if (!connected) return Sample.DISCONNECTED.withSettings(settings);

        AttitudeSource unit = null;
        boolean unitOnThisVessel = false;
        for (AttitudeSource candidate : units) {
            unitOnThisVessel |= candidate.sameVessel();
            if (usable(candidate) && (unit == null || candidate.distanceSquared() < unit.distanceSquared())) {
                unit = candidate;
            }
        }
        Link attitude = unit != null ? Link.OK : link(units.isEmpty(), unitOnThisVessel);
        if (readsGround(settings)) return aboveGround(unit, altimeters, settings);
        if (unit == null) {
            return new Sample(Status.NO_DATA, attitude, Double.NaN, Double.NaN, Double.NaN, settings.reference(),
                    settings.fieldElevation(), settings.selectedAltitude(), settings.alertEnabled(),
                    AltitudeAlert.Phase.OFF, settings.unit());
        }
        double raw = unit.reading().altitude();
        double speed = Double.isFinite(unit.reading().verticalSpeed()) ? unit.reading().verticalSpeed() : Double.NaN;
        return new Sample(Status.OK, Link.OK, settings.altitude(raw, seaLevel), raw, speed, settings.reference(),
                settings.fieldElevation(), settings.selectedAltitude(), settings.alertEnabled(),
                AltitudeAlert.Phase.OFF, settings.unit());
    }

    /** Whether a module with these settings reads the Radar Altimeter. The VSI has no reference. */
    static boolean readsGround(AltitudeModuleData settings) {
        return settings.kind() == AltitudeModuleData.Kind.ALTIMETER
                && settings.reference() == AltitudeModuleData.Reference.AGL;
    }

    private static Sample aboveGround(AttitudeSource unit, List<AltimeterSource> altimeters, AltitudeModuleData settings) {
        boolean usable = false, onThisVessel = false;
        double lowest = Double.NaN;
        for (AltimeterSource candidate : altimeters) {
            onThisVessel |= candidate.sameVessel();
            if (!candidate.usable()) continue;
            usable = true;
            if (candidate.height().isPresent()) {
                double height = candidate.height().getAsDouble();
                lowest = Double.isNaN(lowest) ? height : Math.min(lowest, height);
            }
        }
        double raw = unit == null ? Double.NaN : unit.reading().altitude();
        double speed = unit == null || !Double.isFinite(unit.reading().verticalSpeed())
                ? Double.NaN : unit.reading().verticalSpeed();
        return new Sample(usable ? Status.OK : Status.NO_DATA, usable ? Link.OK : link(altimeters.isEmpty(), onThisVessel),
                lowest, raw, speed, settings.reference(), settings.fieldElevation(), settings.selectedAltitude(),
                settings.alertEnabled(), AltitudeAlert.Phase.OFF, settings.unit());
    }

    /** Any reading with an altitude will do: valid, degraded and on the ground all know where they are. */
    private static boolean usable(AttitudeSource source) {
        return source.usable() && source.reading().hasAltitude();
    }

    private static Link link(boolean none, boolean onThisVessel) {
        return none ? Link.NONE : onThisVessel ? Link.STALE : Link.OTHER_VESSEL;
    }
}
