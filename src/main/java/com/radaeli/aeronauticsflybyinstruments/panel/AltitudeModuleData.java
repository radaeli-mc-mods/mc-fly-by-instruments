package com.radaeli.aeronauticsflybyinstruments.panel;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * What the player set on one Altimeter Module or Vertical Speed Indicator: the zero of the altitude ({@link Reference}),
 * the altitude bug and its alert, the unit of the vertical speed and the display palette. One class serves both
 * modules ({@link Kind}); each simply ignores the settings it does not draw. Every setting has a safe default, so a
 * save from before a setting existed (or a corrupt value) reads as the default.
 *
 * <p>The reference is a setting of the module, not of the Attitude Reference Unit: two instruments on one panel may
 * show the sea-level altitude and the height over the field at once.
 */
public final class AltitudeModuleData {
    /** Which instrument the data belongs to. The module type decides it; it is also saved, for the record. */
    public enum Kind {
        ALTIMETER, VSI;

        public String id() { return this == ALTIMETER ? "altimeter" : "vsi"; }

        public static Kind ofType(String moduleType) {
            return PanelCoordinates.isVsi(moduleType) ? VSI : ALTIMETER;
        }

        public static Optional<Kind> byId(String id) {
            for (Kind kind : values()) if (kind.id().equals(id)) return Optional.of(kind);
            return Optional.empty();
        }
    }

    /** The zero of the altitude. Declaration order is the wire order of the action: never reorder. */
    public enum Reference {
        /** Y minus the sea level of the dimension (63 in a normal overworld). */
        SEA,
        /** Y minus the elevation of a field the player set ("QFE"): zero on the runway. */
        FIELD,
        /** The world Y as it is. */
        RAW,
        /** Height above the ground, read from a Radar Altimeter instead of the Attitude Reference Unit. */
        AGL;

        public String id() { return name().toLowerCase(Locale.ROOT); }

        public static Optional<Reference> byId(String id) {
            for (Reference reference : values()) if (reference.id().equals(id)) return Optional.of(reference);
            return Optional.empty();
        }

        /** The world height that reads zero in this reference; sea level for {@link #AGL}, which has no fixed one. */
        public int zero(int seaLevel, int fieldElevation) {
            return switch (this) {
                case SEA, AGL -> seaLevel;
                case FIELD -> fieldElevation;
                case RAW -> 0;
            };
        }

        /** The altitude of the world height {@code y} in this reference; {@link #AGL} does not come from it. */
        public double altitude(double y, int seaLevel, int fieldElevation) {
            return this == AGL ? Double.NaN : y - zero(seaLevel, fieldElevation);
        }
    }

    /** Unit the vertical speed indicator shows. Declaration order is the wire order of the action: never reorder. */
    public enum Unit {
        BLOCKS_PER_SECOND("bps", 1), BLOCKS_PER_MINUTE("bpm", 60);

        private final String id;
        private final int perSecond;

        Unit(String id, int perSecond) {
            this.id = id;
            this.perSecond = perSecond;
        }

        public String id() { return id; }

        /** A vertical speed in blocks per second expressed in this unit. */
        public double convert(double blocksPerSecond) { return blocksPerSecond * perSecond; }

        public static Optional<Unit> byId(String id) {
            for (Unit unit : values()) if (unit.id.equals(id)) return Optional.of(unit);
            return Optional.empty();
        }
    }

    /** Largest altitude, field elevation or selected altitude the module accepts (either sign), in blocks. */
    public static final int LIMIT = 10_000;
    /** Blocks one detent of a Dial Knob set to Selected Altitude adds to the selected altitude. */
    public static final int DIAL_STEP = 10;
    /** Positions of that dial: 0 to {@code DIAL_STEPS} detents, so 0 to 400 blocks. */
    public static final int DIAL_STEPS = 40;

    private final Kind kind;
    private Reference reference = Reference.SEA;
    private int fieldElevation;
    private int selectedAltitude;
    private boolean alertEnabled = true;
    private Unit unit = Unit.BLOCKS_PER_SECOND;
    private AttitudeIndicatorData.DisplayMode displayMode = AttitudeIndicatorData.DisplayMode.AUTO;

    public AltitudeModuleData(Kind kind) {
        this.kind = kind == null ? Kind.ALTIMETER : kind;
    }

    /** Whether {@code value} is an altitude the module accepts (field elevation, selected altitude). */
    public static boolean validAltitude(int value) {
        return value >= -LIMIT && value <= LIMIT;
    }

    public Kind kind() { return kind; }

    public Reference reference() { return reference; }

    public void setReference(Reference value) { reference = value == null ? Reference.SEA : value; }

    public int fieldElevation() { return fieldElevation; }

    /** Sets the elevation of the field; a value out of range is ignored. Returns whether it was accepted. */
    public boolean setFieldElevation(int value) {
        if (!validAltitude(value)) return false;
        fieldElevation = value;
        return true;
    }

    public int selectedAltitude() { return selectedAltitude; }

    /** Sets the altitude bug; a value out of range is ignored. Returns whether it was accepted. */
    public boolean setSelectedAltitude(int value) {
        if (!validAltitude(value)) return false;
        selectedAltitude = value;
        return true;
    }

    public boolean alertEnabled() { return alertEnabled; }

    public void setAlertEnabled(boolean value) { alertEnabled = value; }

    public Unit unit() { return unit; }

    public void setUnit(Unit value) { unit = value == null ? Unit.BLOCKS_PER_SECOND : value; }

    public AttitudeIndicatorData.DisplayMode displayMode() { return displayMode; }

    public void setDisplayMode(AttitudeIndicatorData.DisplayMode value) {
        displayMode = value == null ? AttitudeIndicatorData.DisplayMode.AUTO : value;
    }

    /** The altitude of the world height {@code y} in this module's reference. */
    public double altitude(double y, int seaLevel) {
        return reference.altitude(y, seaLevel, fieldElevation);
    }

    public AltitudeModuleData copy() {
        AltitudeModuleData copy = new AltitudeModuleData(kind);
        copy.reference = reference;
        copy.fieldElevation = fieldElevation;
        copy.selectedAltitude = selectedAltitude;
        copy.alertEnabled = alertEnabled;
        copy.unit = unit;
        copy.displayMode = displayMode;
        return copy;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Kind", kind.id());
        tag.putString("Reference", reference.id());
        tag.putInt("FieldElevation", fieldElevation);
        tag.putInt("SelectedAltitude", selectedAltitude);
        tag.putBoolean("AlertEnabled", alertEnabled);
        tag.putString("Unit", unit.id());
        tag.putString("DisplayMode", displayMode.id());
        return tag;
    }

    /**
     * A missing, unknown or out-of-range value reads as that setting's default. {@code kind} is the one the module
     * type says; the saved one is only informative.
     */
    public static AltitudeModuleData load(CompoundTag tag, Kind kind) {
        AltitudeModuleData data = new AltitudeModuleData(kind);
        if (tag.contains("Reference", Tag.TAG_STRING)) {
            data.setReference(Reference.byId(tag.getString("Reference")).orElse(Reference.SEA));
        }
        if (tag.contains("FieldElevation", Tag.TAG_INT)) data.setFieldElevation(tag.getInt("FieldElevation"));
        if (tag.contains("SelectedAltitude", Tag.TAG_INT)) data.setSelectedAltitude(tag.getInt("SelectedAltitude"));
        data.alertEnabled = !tag.contains("AlertEnabled", Tag.TAG_BYTE) || tag.getBoolean("AlertEnabled");
        if (tag.contains("Unit", Tag.TAG_STRING)) {
            data.setUnit(Unit.byId(tag.getString("Unit")).orElse(Unit.BLOCKS_PER_SECOND));
        }
        if (tag.contains("DisplayMode", Tag.TAG_STRING)) {
            data.setDisplayMode(AttitudeIndicatorData.DisplayMode.byId(tag.getString("DisplayMode"))
                    .orElse(AttitudeIndicatorData.DisplayMode.AUTO));
        }
        return data;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof AltitudeModuleData data && kind == data.kind && reference == data.reference
                && fieldElevation == data.fieldElevation && selectedAltitude == data.selectedAltitude
                && alertEnabled == data.alertEnabled && unit == data.unit && displayMode == data.displayMode;
    }

    @Override
    public int hashCode() {
        return Objects.hash(kind, reference, fieldElevation, selectedAltitude, alertEnabled, unit, displayMode);
    }
}
