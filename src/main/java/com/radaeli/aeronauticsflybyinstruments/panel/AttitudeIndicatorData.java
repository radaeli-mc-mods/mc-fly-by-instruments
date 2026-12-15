package com.radaeli.aeronauticsflybyinstruments.panel;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

import java.util.Locale;
import java.util.Optional;

/**
 * What the player set on one Attitude Indicator module. Both tapes are on by default; each one shows only while its
 * source is on the network: the altitude tape needs a Radar Altimeter, the speed tape a Velocity Sensor. The display
 * palette follows the sky by default ({@link DisplayMode#AUTO}) and can be held on day or night.
 */
public final class AttitudeIndicatorData {
    /** Which palette the display uses: the world's day cycle, or one held by the pilot. */
    public enum DisplayMode {
        AUTO, DAY, NIGHT;

        public String id() { return name().toLowerCase(Locale.ROOT); }

        public static Optional<DisplayMode> byId(String id) {
            for (DisplayMode mode : values()) if (mode.id().equals(id)) return Optional.of(mode);
            return Optional.empty();
        }

        /**
         * The night factor the display draws with (0 day to 1 night): {@code AUTO} keeps the one the world gives,
         * {@code DAY} and {@code NIGHT} hold their end of the palette.
         */
        public float night(float world) {
            return switch (this) {
                case AUTO -> world;
                case DAY -> 0;
                case NIGHT -> 1;
            };
        }
    }

    /**
     * Where the altitude tape reads from. {@code RADIO}, the Radar Altimeter: height above the ground, only where its
     * beam reaches. {@code BARO}, the altitude of the Attitude Reference Unit in the reference of the panel's
     * Altimeter Module (sea level without one). {@code AUTO}: radio below {@link #AUTO_RADIO_BLOCKS} blocks above the
     * ground, baro above.
     */
    public enum AltitudeSource {
        RADIO, BARO, AUTO;

        public String id() { return name().toLowerCase(Locale.ROOT); }

        public static Optional<AltitudeSource> byId(String id) {
            for (AltitudeSource source : values()) if (source.id().equals(id)) return Optional.of(source);
            return Optional.empty();
        }
    }

    /** Height above ground below which {@link AltitudeSource#AUTO} reads the Radar Altimeter, in blocks. */
    public static final double AUTO_RADIO_BLOCKS = 100;

    private boolean altitudeTape = true;
    private boolean speedTape = true;
    private DisplayMode displayMode = DisplayMode.AUTO;
    private AltitudeSource altitudeSource = AltitudeSource.RADIO;

    public AttitudeIndicatorData() {}

    public AttitudeIndicatorData(boolean altitudeTape) {
        this(altitudeTape, true);
    }

    public AttitudeIndicatorData(boolean altitudeTape, boolean speedTape) {
        this(altitudeTape, speedTape, DisplayMode.AUTO);
    }

    public AttitudeIndicatorData(boolean altitudeTape, boolean speedTape, DisplayMode displayMode) {
        this(altitudeTape, speedTape, displayMode, AltitudeSource.RADIO);
    }

    public AttitudeIndicatorData(boolean altitudeTape, boolean speedTape, DisplayMode displayMode,
                                 AltitudeSource altitudeSource) {
        this.altitudeTape = altitudeTape;
        this.speedTape = speedTape;
        this.displayMode = displayMode == null ? DisplayMode.AUTO : displayMode;
        this.altitudeSource = altitudeSource == null ? AltitudeSource.RADIO : altitudeSource;
    }

    public boolean altitudeTape() { return altitudeTape; }

    public void setAltitudeTape(boolean value) { altitudeTape = value; }

    public boolean speedTape() { return speedTape; }

    public void setSpeedTape(boolean value) { speedTape = value; }

    public DisplayMode displayMode() { return displayMode; }

    public void setDisplayMode(DisplayMode value) { displayMode = value == null ? DisplayMode.AUTO : value; }

    public AltitudeSource altitudeSource() { return altitudeSource; }

    public void setAltitudeSource(AltitudeSource value) {
        altitudeSource = value == null ? AltitudeSource.RADIO : value;
    }

    public AttitudeIndicatorData copy() {
        return new AttitudeIndicatorData(altitudeTape, speedTape, displayMode, altitudeSource);
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("AltitudeTape", altitudeTape);
        tag.putBoolean("SpeedTape", speedTape);
        tag.putString("DisplayMode", displayMode.id());
        tag.putString("AltitudeSource", altitudeSource.id());
        return tag;
    }

    /**
     * A save from before a setting existed keeps that setting's default (the tape source is the Radar Altimeter); an
     * unknown display mode reads as auto and an unknown source as radio.
     */
    public static AttitudeIndicatorData load(CompoundTag tag) {
        DisplayMode mode = tag.contains("DisplayMode", Tag.TAG_STRING)
                ? DisplayMode.byId(tag.getString("DisplayMode")).orElse(DisplayMode.AUTO) : DisplayMode.AUTO;
        return new AttitudeIndicatorData(
                !tag.contains("AltitudeTape", Tag.TAG_BYTE) || tag.getBoolean("AltitudeTape"),
                !tag.contains("SpeedTape", Tag.TAG_BYTE) || tag.getBoolean("SpeedTape"),
                mode, tag.contains("AltitudeSource", Tag.TAG_STRING)
                        ? AltitudeSource.byId(tag.getString("AltitudeSource")).orElse(AltitudeSource.RADIO)
                        : AltitudeSource.RADIO);
    }
}
