package com.radaeli.aeronauticsflybyinstruments.io.command;

import javax.annotation.Nullable;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * A command the port gives its block without redstone, bound to one block for the moment it is asked for.
 *
 * @param current  what the block is set to now: what a setting goes back to
 * @param apply    sets it; called with a value inside the range, whole where the block counts in units
 * @param whole    the block only takes whole numbers
 * @param released how the block is let go; null for the usual way of its kind
 */
public record DirectCommand(CommandSpec spec, Supplier<Object> current, Consumer<Object> apply, boolean whole,
                            @Nullable Runnable released) {
    public DirectCommand(CommandSpec spec, Supplier<Object> current, Consumer<Object> apply, boolean whole) {
        this(spec, current, apply, whole, null);
    }

    DirectCommand releasedBy(Runnable action) {
        return new DirectCommand(spec, current, apply, whole, action);
    }
}
