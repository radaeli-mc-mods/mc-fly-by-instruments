package com.radaeli.aeronauticsflybyinstruments.sound;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Every phrase the Aural Warning Module can say. The id names the sound event ({@code callout.<id>}), the subtitle
 * ({@code subtitles.aeronautics_fly_by_instruments.callout.<id>}) and the audio file
 * ({@code sounds/callout/<id>.ogg}, see docs/callout-audio.md). Never rename an id: resource packs depend on it.
 */
public enum Callout {
    PULL_UP("pull_up", CalloutRank.PULL_UP),
    TERRAIN("terrain", CalloutRank.TERRAIN),
    TERRAIN_TERRAIN("terrain_terrain", CalloutRank.TERRAIN),
    TOO_LOW_TERRAIN("too_low_terrain", CalloutRank.TOO_LOW),
    SINK_RATE("sink_rate", CalloutRank.SINK_RATE),
    DONT_SINK("dont_sink", CalloutRank.DONT_SINK),
    BANK_ANGLE("bank_angle", CalloutRank.BANK_ANGLE),
    BANK_ANGLE_BANK_ANGLE("bank_angle_bank_angle", CalloutRank.BANK_ANGLE),
    APPROACHING_MINIMUMS("approaching_minimums", CalloutRank.MINIMUMS),
    MINIMUMS("minimums", CalloutRank.MINIMUMS),
    ALTITUDE_100("altitude_100", CalloutRank.ALTITUDE),
    ALTITUDE_50("altitude_50", CalloutRank.ALTITUDE),
    ALTITUDE_40("altitude_40", CalloutRank.ALTITUDE),
    ALTITUDE_30("altitude_30", CalloutRank.ALTITUDE),
    ALTITUDE_20("altitude_20", CalloutRank.ALTITUDE),
    ALTITUDE_10("altitude_10", CalloutRank.ALTITUDE),
    ALTITUDE_5("altitude_5", CalloutRank.ALTITUDE),
    MASTER_CAUTION("master_caution", CalloutRank.CHIME),
    GPWS_TEST_OK("gpws_test_ok", CalloutRank.CHIME);

    /** Altitude marks the module can call, highest first (the Radar Altimeter reads up to 128 blocks). */
    public static final List<Integer> ALTITUDE_MARKS = List.of(100, 50, 40, 30, 20, 10, 5);

    private final String id;
    private final CalloutRank rank;

    Callout(String id, CalloutRank rank) {
        this.id = id;
        this.rank = rank;
    }

    public String id() { return id; }

    /** Priority of the phrase when the engine queues it on its own (a Lua request always queues as custom). */
    public CalloutRank rank() { return rank; }

    /** Registry path of the sound event. */
    public String soundPath() { return "callout." + id; }

    public static Optional<Callout> byId(String id) {
        if (id == null) return Optional.empty();
        String wanted = id.toLowerCase(Locale.ROOT);
        for (Callout callout : values()) if (callout.id.equals(wanted)) return Optional.of(callout);
        return Optional.empty();
    }

    /** The phrase for an altitude mark of {@link #ALTITUDE_MARKS}. */
    public static Optional<Callout> altitude(int mark) {
        return byId("altitude_" + mark);
    }
}
