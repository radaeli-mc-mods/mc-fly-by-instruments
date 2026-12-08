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

    private boolean altitudeTape = true;
    private boolean speedTape = true;
    private DisplayMode displayMode = DisplayMode.AUTO;

    public AttitudeIndicatorData() {}

    public AttitudeIndicatorData(boolean altitudeTape) {
        this(altitudeTape, true);
    }

    public AttitudeIndicatorData(boolean altitudeTape, boolean speedTape) {
        this(altitudeTape, speedTape, DisplayMode.AUTO);
    }

    public AttitudeIndicatorData(boolean altitudeTape, boolean speedTape, DisplayMode displayMode) {
        this.altitudeTape = altitudeTape;
        this.speedTape = speedTape;
        this.displayMode = displayMode == null ? DisplayMode.AUTO : displayMode;
    }

    public boolean altitudeTape() { return altitudeTape; }

    public void setAltitudeTape(boolean value) { altitudeTape = value; }

    public boolean speedTape() { return speedTape; }

    public void setSpeedTape(boolean value) { speedTape = value; }

    public DisplayMode displayMode() { return displayMode; }

    public void setDisplayMode(DisplayMode value) { displayMode = value == null ? DisplayMode.AUTO : value; }

    public AttitudeIndicatorData copy() { return new AttitudeIndicatorData(altitudeTape, speedTape, displayMode); }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("AltitudeTape", altitudeTape);
        tag.putBoolean("SpeedTape", speedTape);
        tag.putString("DisplayMode", displayMode.id());
        return tag;
    }

    /** A save from before a setting existed keeps that setting's default; an unknown display mode reads as auto. */
    public static AttitudeIndicatorData load(CompoundTag tag) {
        DisplayMode mode = tag.contains("DisplayMode", Tag.TAG_STRING)
                ? DisplayMode.byId(tag.getString("DisplayMode")).orElse(DisplayMode.AUTO) : DisplayMode.AUTO;
        return new AttitudeIndicatorData(
                !tag.contains("AltitudeTape", Tag.TAG_BYTE) || tag.getBoolean("AltitudeTape"),
                !tag.contains("SpeedTape", Tag.TAG_BYTE) || tag.getBoolean("SpeedTape"),
                mode);
    }
}
