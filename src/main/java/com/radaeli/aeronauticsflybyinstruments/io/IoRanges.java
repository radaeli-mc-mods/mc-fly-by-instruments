package com.radaeli.aeronauticsflybyinstruments.io;

import com.radaeli.aeronauticsflybyinstruments.io.catalog.ValueRange;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Set;

/**
 * The scale of the channels that have one, so a Gauge Module or an EICAS bar can show them as a fill. Pure: it reads
 * only the channel ids and the other numbers of the same port.
 */
public final class IoRanges {
    /** A value placed on its scale: {@code full} is the top of the scale, {@code ratio} the fill (0..1). */
    public record Scaled(double ratio, double full) {
    }

    private static final Set<String> REDSTONE = Set.of("signal", "strength", "power", "position", "redstone_in",
            "redstone_out", "comparator", IoPortBlockEntity.OUTPUT_CHANNEL);
    private static final Set<String> KINETIC = Set.of("rpm", "drill_speed", "target_rpm");
    private static final double MAX_RPM = 256;

    private IoRanges() {
    }

    /** Null for a channel without a natural scale. */
    public static Scaled scale(String channel, double value, Map<String, Double> numbers) {
        if (!Double.isFinite(value)) return null;
        ValueRange range = natural(channel, numbers);
        if (range == null) return null;
        // A speed fills the same whichever way it goes; a full turn without a limit is the same angle again.
        if (KINETIC.contains(channel) || channel.equals("speed")) return fill(Math.abs(value), 0, range.max());
        if (channel.equals("angle") && !numbers.containsKey("angle_limit")) {
            return fill(((value % 360) + 360) % 360, 0, 360);
        }
        return fill(value, range.min(), range.max());
    }

    /**
     * From where to where the channel goes, or null when nothing bounds it. Covers more than {@link #scale}: a setting
     * or a direction has a range worth remapping from, but is not a level to draw as a bar.
     */
    @Nullable
    public static ValueRange range(String channel, Map<String, Double> numbers) {
        ValueRange natural = natural(channel, numbers);
        if (natural != null) return natural;
        return switch (channel) {
            case "relative_angle" -> new ValueRange(0, 360);
            case "angle_limit" -> new ValueRange(1, 360);
            case "speed_max" -> new ValueRange(1, 50);
            case "direction" -> new ValueRange(-1, 1);
            case "ratio" -> new ValueRange(0, 1);
            case "frequency" -> ValueRange.REDSTONE;
            default -> null;
        };
    }

    @Nullable
    private static ValueRange natural(String channel, Map<String, Double> numbers) {
        if (REDSTONE.contains(channel)) return ValueRange.REDSTONE;
        if (KINETIC.contains(channel)) return new ValueRange(-MAX_RPM, MAX_RPM);
        return switch (channel) {
            case "stress_percent" -> new ValueRange(0, 100);
            case "honey" -> new ValueRange(0, 5);
            case "charges" -> new ValueRange(0, 4);
            case "note" -> new ValueRange(0, 24);
            case "level" -> numbers.containsKey("level_max")
                    ? between(numbers.getOrDefault("level_min", 0.0), numbers.get("level_max")) : null;
            case "speed" -> around(numbers.get("speed_max"));
            case "rope_length" -> upTo(numbers.get("rope_max"));
            case "burn_time" -> upTo(numbers.get("burn_time_total"));
            case "balloon_volume" -> upTo(numbers.get("balloon_capacity"));
            case "tilt" -> upTo(numbers.get("tilt_max"));
            case "tilt_x", "tilt_y" -> around(numbers.get("tilt_max"));
            case "angle" -> numbers.containsKey("angle_limit") ? around(numbers.get("angle_limit")) : new ValueRange(0, 360);
            default -> null;
        };
    }

    @Nullable
    private static ValueRange upTo(@Nullable Double full) {
        return full == null ? null : between(0, full);
    }

    @Nullable
    private static ValueRange around(@Nullable Double limit) {
        return limit == null ? null : between(-limit, limit);
    }

    @Nullable
    private static ValueRange between(double min, double max) {
        return Double.isFinite(min) && Double.isFinite(max) && max > min ? new ValueRange(min, max) : null;
    }

    private static Scaled fill(double value, double empty, double full) {
        if (!(full > empty)) return null;
        return new Scaled(Math.max(0, Math.min(1, (value - empty) / (full - empty))), full);
    }
}
