package com.radaeli.aeronauticsflybyinstruments.io.flow;

import java.util.List;
import javax.annotation.Nullable;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ChannelSpec;
import com.radaeli.aeronauticsflybyinstruments.io.command.CommandSpec;

/**
 * A pin of a node.
 *
 * @param name     picks its text on screen, which can differ from the id
 * @param spec     unit, range and options of a value; null for what runs next and where nothing is known
 * @param command  for a command of a device, what it is; null otherwise
 * @param fallback what an input without a wire is worth until the player sets it; null when it then has no value
 * @param missing  the device no longer has it, but a wire still holds on to it
 */
public record FlowPin(String id, boolean output, FlowType type, Kind kind, String name, @Nullable ChannelSpec spec,
                      @Nullable CommandSpec command, @Nullable Object fallback, boolean missing) {
    public enum Kind {
        /** Of the node itself. */
        NODE,
        /** Measured by a device. */
        READ,
        /** Accepted by a device. Without a wire and without a value it is left alone. */
        COMMAND,
        /** Asked of a sensor, such as which contact. Its id starts with {@link #INPUT}. */
        QUESTION
    }

    /** Before the id of a question, which could otherwise be mistaken for a command. */
    public static final String INPUT = "@";

    public static FlowPin flow(String id, boolean output) {
        return new FlowPin(id, output, FlowType.FLOW, Kind.NODE, id, null, null, null, false);
    }

    public static FlowPin in(String id, FlowType type, @Nullable Object fallback) {
        return new FlowPin(id, false, type, Kind.NODE, id, null, null, fallback, false);
    }

    public static FlowPin out(String id, FlowType type) {
        return new FlowPin(id, true, type, Kind.NODE, id, null, null, null, false);
    }

    public static FlowPin out(String id, ChannelSpec spec) {
        return new FlowPin(id, true, FlowType.of(spec.type()), Kind.NODE, id, spec, null, null, false);
    }

    public static FlowPin read(ChannelSpec spec) {
        return new FlowPin(spec.id(), true, FlowType.of(spec.type()), Kind.READ, spec.id(), spec, null, null, false);
    }

    public static FlowPin command(CommandSpec command) {
        return new FlowPin(command.id(), false, FlowType.of(command.type()), Kind.COMMAND, command.name(), command.value(),
                command, null, false);
    }

    public static FlowPin question(ChannelSpec spec) {
        return new FlowPin(INPUT + spec.id(), false, FlowType.of(spec.type()), Kind.QUESTION, spec.id(), spec, null,
                spec.range() == null ? null : spec.range().min(), false);
    }

    public static FlowPin missing(String id, boolean output, FlowType type) {
        return new FlowPin(id, output, type, output ? Kind.READ : Kind.COMMAND, id.startsWith(INPUT) ? id.substring(1) : id,
                null, null, null, true);
    }

    /** The name the player gave it, in a subflow. */
    public FlowPin named(String text) {
        return new FlowPin(id, output, type, kind, text, spec, command, fallback, missing);
    }

    public List<String> options() {
        return spec == null ? List.of() : spec.options();
    }
}
