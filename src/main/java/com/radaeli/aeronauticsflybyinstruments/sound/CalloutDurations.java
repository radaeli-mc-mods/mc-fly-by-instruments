package com.radaeli.aeronauticsflybyinstruments.sound;

/**
 * How long each callout holds the voice, in game ticks (20 per second). The engine speaks one callout at a time per
 * avionics network and only starts the next one when this time is up, so these values must follow the real audio.
 *
 * <p>Each value is the length of the matching OGG rounded up to the next tick (see docs/callout-audio.md).
 * {@code MASTER_CAUTION} and {@code GPWS_TEST_OK} have no audio yet and still use placeholder estimates.</p>
 */
public final class CalloutDurations {
    private CalloutDurations() {}

    public static int ticks(Callout callout) {
        return switch (callout) {
            case PULL_UP -> 16;
            case TERRAIN -> 17;
            case TERRAIN_TERRAIN -> 36;
            case TOO_LOW_TERRAIN -> 36;
            case SINK_RATE -> 19;
            case DONT_SINK -> 27;
            case BANK_ANGLE -> 18;
            case BANK_ANGLE_BANK_ANGLE -> 44;
            case APPROACHING_MINIMUMS -> 35;
            case MINIMUMS -> 20;
            case ALTITUDE_100 -> 21;
            case ALTITUDE_50 -> 14;
            case ALTITUDE_40 -> 13;
            case ALTITUDE_30 -> 13;
            case ALTITUDE_20 -> 16;
            case ALTITUDE_10 -> 12;
            case ALTITUDE_5 -> 15;
            case MASTER_CAUTION -> 20;
            case GPWS_TEST_OK -> 30;
        };
    }
}
