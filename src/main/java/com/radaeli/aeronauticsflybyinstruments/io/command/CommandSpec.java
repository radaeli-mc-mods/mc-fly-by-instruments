package com.radaeli.aeronauticsflybyinstruments.io.command;

import com.radaeli.aeronauticsflybyinstruments.io.catalog.ChannelSpec;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ValueRange;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ValueType;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Something a device accepts. {@code name} picks its text on screen, which can differ from the id: the redstone of a
 * port is "Disengage" on a clutch and "Strength" on a burner.
 *
 * @param locked moves or assembles blocks, so the player has to allow it on the port first
 */
public record CommandSpec(String name, CommandKind kind, ChannelSpec value, boolean locked) {
    /** The redstone output every port has. */
    public static final String REDSTONE = "redstone";

    public CommandSpec(CommandKind kind, ChannelSpec value) {
        this(value.id(), kind, value, false);
    }

    public String id() { return value.id(); }
    public ValueType type() { return value.type(); }
    public String unit() { return value.unit(); }
    @Nullable public ValueRange range() { return value.range(); }
    public List<String> options() { return value.options(); }
}
