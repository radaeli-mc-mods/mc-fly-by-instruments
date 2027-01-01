package com.radaeli.aeronauticsflybyinstruments.io;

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
        if (REDSTONE.contains(channel)) return fill(value, 0, 15);
        if (KINETIC.contains(channel)) return fill(Math.abs(value), 0, MAX_RPM);
        return switch (channel) {
            case "stress_percent" -> fill(value, 0, 100);
            case "honey" -> fill(value, 0, 5);
            case "charges" -> fill(value, 0, 4);
            case "note" -> fill(value, 0, 24);
            case "level" -> numbers.containsKey("level_max")
                    ? fill(value, numbers.getOrDefault("level_min", 0.0), numbers.get("level_max")) : null;
            case "speed" -> upTo(Math.abs(value), numbers.get("speed_max"));
            case "rope_length" -> upTo(value, numbers.get("rope_max"));
            case "burn_time" -> upTo(value, numbers.get("burn_time_total"));
            case "balloon_volume" -> upTo(value, numbers.get("balloon_capacity"));
            case "tilt" -> upTo(value, numbers.get("tilt_max"));
            case "tilt_x", "tilt_y" -> numbers.containsKey("tilt_max")
                    ? fill(value, -numbers.get("tilt_max"), numbers.get("tilt_max")) : null;
            case "angle" -> numbers.containsKey("angle_limit")
                    ? fill(value, -numbers.get("angle_limit"), numbers.get("angle_limit"))
                    : fill(((value % 360) + 360) % 360, 0, 360);
            default -> null;
        };
    }

    private static Scaled upTo(double value, Double full) {
        return full == null ? null : fill(value, 0, full);
    }

    private static Scaled fill(double value, double empty, double full) {
        if (!(full > empty)) return null;
        return new Scaled(Math.max(0, Math.min(1, (value - empty) / (full - empty))), full);
    }
}
