package com.radaeli.aeronauticsflybyinstruments.io.device;

import java.util.Locale;

/** Why a channel has no value. A missing value never stands in for zero. */
public enum NoReading {
    /** Nothing to measure: no ground below, no tank, no such contact. */
    NO_TARGET,
    /** The sensor has not measured yet, or is not where it can measure. */
    UNAVAILABLE,
    /** The reading was tried and broke. */
    FAILED,
    /** The block of this device has no such channel, usually because it was replaced. */
    NO_CHANNEL,
    /** The device is not on the network, or its chunk is not loaded. */
    OFF_NETWORK,
    /** An input of a node in a flow has no wire and no value of its own. */
    NOT_CONNECTED,
    DIVISION_BY_ZERO;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
