package com.radaeli.aeronauticsflybyinstruments.io.command;

/** What happens to a command when nobody gives it any more. */
public enum CommandKind {
    /** Holds while it is renewed, then falls to its safe value. */
    HOLD,
    /** Changes a setting of the block, which goes back to what it was. */
    SETTING,
    /** Happens once; there is nothing to undo. */
    EVENT
}
