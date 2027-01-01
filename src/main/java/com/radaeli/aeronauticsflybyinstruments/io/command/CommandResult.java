package com.radaeli.aeronauticsflybyinstruments.io.command;

import javax.annotation.Nullable;

/**
 * What became of a command.
 *
 * @param sent  the value the block received, after the limits and the rounding; null when it was refused
 * @param owner who has the output, when that is why it was refused
 */
public record CommandResult(Status status, @Nullable Object sent, @Nullable CommandOwner owner) {
    public enum Status {
        OK,
        /** Sent, but the value was outside what the block takes. */
        LIMITED,
        /** The output, or the direct commands, are switched off on the port. */
        OFF,
        OWNED,
        /** The player has not allowed assembly commands on the port. */
        LOCKED,
        /** No such command here now. */
        UNAVAILABLE,
        FAILED;

        public boolean accepted() {
            return this == OK || this == LIMITED;
        }
    }

    public static CommandResult sent(Object value, boolean limited) {
        return new CommandResult(limited ? Status.LIMITED : Status.OK, value, null);
    }

    public static CommandResult refused(Status status) {
        return new CommandResult(status, null, null);
    }

    public static CommandResult owned(@Nullable CommandOwner owner) {
        return new CommandResult(Status.OWNED, null, owner);
    }

    public boolean accepted() {
        return status.accepted();
    }
}
