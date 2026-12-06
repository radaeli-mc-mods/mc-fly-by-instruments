package com.radaeli.aeronauticsflybyinstruments.integration.display;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import com.radaeli.aeronauticsflybyinstruments.avionics.SensorAvailability;
import com.radaeli.aeronauticsflybyinstruments.config.ModConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Text and freshness rules shared by every Display Link source. */
final class DisplayText {
    static final String KEY = AeronauticsFlyByInstruments.MOD_ID + ".display.";
    static final String CONFIG_KEY = AeronauticsFlyByInstruments.MOD_ID + ".display_source.config.";
    /** Placeholder for a value that does not exist right now. */
    static final String NONE = "---";
    /** Ticks between passive refreshes; Create's default of 100 is too slow for flight readings. */
    static final int REFRESH_TICKS = 10;
    /** Source config key shared by every source: 0 is full text, 1 numbers only. */
    static final String FORMAT = "Format";

    private DisplayText() {}

    static MutableComponent tr(String suffix, Object... arguments) {
        return Component.translatable(KEY + suffix, arguments);
    }

    static MutableComponent literal(String text) { return Component.literal(text); }

    static MutableComponent none() { return literal(NONE); }

    static MutableComponent inop() { return tr("inop"); }

    /** Oldest age, in ticks, a sample may have before it stops being shown: two scan intervals. */
    static long maxAge() {
        int interval;
        try {
            interval = ModConfig.SENSOR_SCAN_INTERVAL_TICKS.get();
        } catch (IllegalStateException unloaded) {
            interval = ModConfig.SENSOR_SCAN_INTERVAL_TICKS.getDefault();
        }
        return interval * 2L;
    }

    static boolean fresh(long sampleTime, long now, long maxAge) {
        return sampleTime <= now && now - sampleTime <= maxAge;
    }

    static boolean operating(SensorAvailability availability, long now, long maxAge) {
        return availability.isOperating(now, maxAge);
    }
}
