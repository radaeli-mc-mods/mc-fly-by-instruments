package com.radaeli.aeronauticsflybyinstruments.io.command;

import java.util.UUID;

/** Who commands an output. {@code name} is what the screens show. */
public record CommandOwner(Kind kind, UUID id, String name) {
    /** In the order of precedence of the ones that take an output from another. */
    public enum Kind {
        COMPUTER, FLOW, AUTOPILOT, SCREEN;

        /** Whether the command only lasts while it is renewed. */
        public boolean leased() {
            return this == FLOW || this == AUTOPILOT;
        }

        private int rank() {
            return switch (this) {
                case COMPUTER, FLOW -> 0;
                case AUTOPILOT -> 1;
                case SCREEN -> 2;
            };
        }
    }

    public static final CommandOwner SCREEN = new CommandOwner(Kind.SCREEN, new UUID(0, 0), "");

    public static CommandOwner computer(int id) {
        return new CommandOwner(Kind.COMPUTER, new UUID(0, id), "#" + id);
    }

    /** The same one, whatever it is called now. */
    public boolean same(CommandOwner other) {
        return kind == other.kind && id.equals(other.id);
    }

    /** Whether this one may take an output {@code holder} has. Between computers the last one wins. */
    public boolean takesFrom(CommandOwner holder) {
        if (same(holder) || kind == Kind.SCREEN) return true;
        if (kind == Kind.COMPUTER && holder.kind == Kind.COMPUTER) return true;
        return kind.rank() > holder.kind.rank();
    }
}
