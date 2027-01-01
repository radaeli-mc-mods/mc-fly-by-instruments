package com.radaeli.aeronauticsflybyinstruments.io.command;

import com.radaeli.aeronauticsflybyinstruments.io.catalog.IoValue;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ValueRange;

import javax.annotation.Nullable;

/** Turns what a flow or an autopilot computed into what a command takes. Pure. */
public final class CommandValues {
    /** {@code limited} when the value was outside the range or not one the command knows. */
    public record Converted(Object value, boolean limited) {
    }

    private CommandValues() {
    }

    /**
     * A yes is full strength on a 0 to 15 signal and 1 on any other number; a number is a yes unless it is zero. Null
     * when the value means nothing to the command, such as a word that is not one of its options.
     */
    @Nullable
    public static Converted convert(CommandSpec spec, Object value, boolean whole) {
        return switch (spec.type()) {
            case NUMBER -> {
                Double number = value instanceof Double plain ? plain : value instanceof Boolean flag
                        ? (flag ? (ValueRange.REDSTONE.equals(spec.range()) ? 15.0 : 1.0) : 0.0) : null;
                if (number == null || !Double.isFinite(number)) yield null;
                double kept = spec.range() == null ? number : Math.clamp(number, spec.range().min(), spec.range().max());
                yield new Converted(whole ? (double) Math.round(kept) : kept, kept != number);
            }
            case BOOL -> value instanceof Boolean ? new Converted(value, false)
                    : value instanceof Double number && Double.isFinite(number) ? new Converted(number != 0, false) : null;
            case OPTION -> value instanceof String word && spec.options().contains(word) ? new Converted(word, false) : null;
            case TEXT -> new Converted(value instanceof Double number ? new IoValue("", "", number).format()
                    : value.toString(), false);
        };
    }

    /** What a command that only lasts while it is renewed falls to; {@code safe} is the safe value of the port. */
    public static Object neutral(CommandSpec spec, int safe) {
        return switch (spec.type()) {
            case NUMBER -> ValueRange.REDSTONE.equals(spec.range()) ? (double) safe
                    : spec.range() == null ? 0.0 : Math.clamp(0.0, spec.range().min(), spec.range().max());
            case BOOL -> false;
            case OPTION -> spec.options().getFirst();
            case TEXT -> "";
        };
    }
}
