package com.radaeli.aeronauticsflybyinstruments.systems.eicas;

import com.radaeli.aeronauticsflybyinstruments.systems.EicasReading;
import com.radaeli.aeronauticsflybyinstruments.systems.GaugeModuleLogic;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

import java.util.Locale;

/**
 * Where a widget's amber and red bands start. {@link Mode#SOURCE} follows the severity the source reports (the probe's
 * own limits, the stress limits); {@link Mode#CUSTOM} uses the widget's own percentages, with the same contract as
 * {@code SystemProbeConfig.severity}: normally the level alerts as it drops to them (caution above warning);
 * {@code inverted} alerts as it rises to them (caution below warning).
 */
public record EicasRanges(Mode mode, int cautionPercent, int warningPercent, boolean inverted) {
    public enum Mode {
        SOURCE, CUSTOM;

        public String id() { return name().toLowerCase(Locale.ROOT); }

        public static Mode byId(String id) {
            for (Mode mode : values()) if (mode.id().equalsIgnoreCase(id == null ? "" : id)) return mode;
            return SOURCE;
        }
    }

    public static final EicasRanges SOURCE = new EicasRanges(Mode.SOURCE, 20, 5, false);
    /** A Speedometer reports no severity: its widgets start with the top of the scale as the bands. */
    public static final EicasRanges SPEED = new EicasRanges(Mode.CUSTOM, 80, 95, true);

    public EicasRanges {
        mode = mode == null ? Mode.SOURCE : mode;
    }

    public static EicasRanges custom(int caution, int warning, boolean inverted) {
        return new EicasRanges(Mode.CUSTOM, caution, warning, inverted);
    }

    /** The ranges a widget starts with when its first source is {@code key}. */
    public static EicasRanges defaultFor(String key) {
        return key != null && key.startsWith(GaugeModuleLogic.SPEED) ? SPEED : SOURCE;
    }

    /** Thresholds in range and in the right order for the direction. */
    public boolean valid() {
        if (mode == Mode.SOURCE) return true;
        if (cautionPercent < 0 || cautionPercent > 100 || warningPercent < 0 || warningPercent > 100) return false;
        return inverted ? cautionPercent < warningPercent : warningPercent < cautionPercent;
    }

    /** Severity of a fill ratio under the custom thresholds: 3 warning, 2 caution, 0 none (not a number: 0). */
    public int customSeverity(double ratio) {
        if (!Double.isFinite(ratio)) return 0;
        double percent = ratio * 100.0;
        if (inverted) {
            if (percent >= warningPercent) return 3;
            if (percent >= cautionPercent) return 2;
        } else {
            if (percent <= warningPercent) return 3;
            if (percent <= cautionPercent) return 2;
        }
        return 0;
    }

    /** The severity the widget shows for a reading: the source's, or the custom bands on a readable reading. */
    public int severity(EicasReading reading) {
        if (reading == null) return 0;
        if (mode == Mode.SOURCE) return reading.severity();
        return reading.ok() ? customSeverity(reading.ratio()) : 0;
    }

    /** The reading with the severity this widget gives it. */
    public EicasReading apply(EicasReading reading) {
        int severity = severity(reading);
        return severity == reading.severity() ? reading : reading.withSeverity(severity);
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Mode", mode.id());
        tag.putInt("Caution", cautionPercent);
        tag.putInt("Warning", warningPercent);
        tag.putBoolean("Inverted", inverted);
        return tag;
    }

    /** Invalid thresholds of a custom range fall back to the defaults of the saved direction. */
    public static EicasRanges load(CompoundTag tag) {
        if (tag == null) return SOURCE;
        Mode mode = Mode.byId(tag.getString("Mode"));
        boolean inverted = tag.getBoolean("Inverted");
        int caution = tag.contains("Caution", Tag.TAG_INT) ? tag.getInt("Caution") : inverted ? 80 : 20;
        int warning = tag.contains("Warning", Tag.TAG_INT) ? tag.getInt("Warning") : inverted ? 95 : 5;
        EicasRanges ranges = new EicasRanges(mode, caution, warning, inverted);
        if (ranges.valid()) return ranges;
        return new EicasRanges(mode, inverted ? 80 : 20, inverted ? 95 : 5, inverted);
    }
}
