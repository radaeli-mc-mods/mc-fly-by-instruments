package com.radaeli.aeronauticsflybyinstruments.io.catalog;

import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A channel described without its value, so a pin can be listed while there is nothing to read. {@code range} is null
 * where nothing bounds the value; {@code options} holds the words of an {@link ValueType#OPTION} and is empty otherwise.
 */
public record ChannelSpec(String id, ValueType type, String unit, @Nullable ValueRange range, List<String> options) {
    public ChannelSpec {
        options = List.copyOf(options);
        if ((type == ValueType.OPTION) == options.isEmpty()) {
            throw new IllegalArgumentException("Only an option channel lists options: " + id);
        }
        if (range != null && type != ValueType.NUMBER) throw new IllegalArgumentException("Only a number has a range: " + id);
    }

    public static ChannelSpec number(String id, String unit, @Nullable ValueRange range) {
        return new ChannelSpec(id, ValueType.NUMBER, unit, range, List.of());
    }

    public static ChannelSpec flag(String id) {
        return new ChannelSpec(id, ValueType.BOOL, "", null, List.of());
    }

    public static ChannelSpec option(String id, List<String> options) {
        return new ChannelSpec(id, ValueType.OPTION, "", null, options);
    }

    public static ChannelSpec text(String id) {
        return new ChannelSpec(id, ValueType.TEXT, "", null, List.of());
    }

    public ChannelSpec withRange(@Nullable ValueRange updated) {
        return new ChannelSpec(id, type, unit, updated, options);
    }
}
