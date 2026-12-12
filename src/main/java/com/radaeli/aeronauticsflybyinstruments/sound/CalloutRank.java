package com.radaeli.aeronauticsflybyinstruments.sound;

/**
 * Priority of a queued callout, highest first: a callout of an earlier rank interrupts one of a later rank. Lua
 * announcements ({@link #CUSTOM}) come last.
 */
public enum CalloutRank {
    PULL_UP,
    TERRAIN,
    TOO_LOW,
    SINK_RATE,
    DONT_SINK,
    BANK_ANGLE,
    MINIMUMS,
    ALTITUDE,
    CHIME,
    CUSTOM;

    /** Whether a callout of this rank interrupts one of {@code other}. */
    public boolean preempts(CalloutRank other) {
        return ordinal() < other.ordinal();
    }

    /** Height callouts lose their meaning when late: they are dropped instead of spoken out of time. */
    public boolean expires() {
        return this == MINIMUMS || this == ALTITUDE;
    }
}
