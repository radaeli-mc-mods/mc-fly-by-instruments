package com.radaeli.aeronauticsflybyinstruments.panel;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class PanelSilenceTest {
    private static final String BANK = "1:0,0|gpws.bank_angle";
    private static final String SINK = "1:0,0|gpws.sink_rate";
    private static final String FUEL = "1:0,0|system.low_fluid";

    private final PanelSilence silence = new PanelSilence();

    @Test
    void alertsThatComeAndGoStaySilenced() {
        assertFalse(silence.update(Map.of(BANK, 2), false, 0));
        for (long now = 5; now <= 600; now += 50) {
            assertFalse(silence.update(Map.of(), true, now), "gone at " + now);
            assertFalse(silence.update(Map.of(BANK, 2), true, now + 25), "back at " + now);
        }
        // Another alert no louder than what was heard does not bring the sound back either.
        assertFalse(silence.update(Map.of(BANK, 2, SINK, 2), true, 640));
    }

    @Test
    void aLouderGpwsAlertEndsTheSilenceOnce() {
        silence.update(Map.of(BANK, 2), false, 0);
        assertTrue(silence.update(Map.of(BANK, 2, SINK, 3), true, 5));
        // Silenced again with a warning heard: further warnings no longer undo it.
        assertFalse(silence.update(Map.of(BANK, 3), true, 10));
    }

    @Test
    void calmEndsTheSilence() {
        silence.update(Map.of(SINK, 3), false, 0);
        assertFalse(silence.update(Map.of(), true, PanelSilence.CALM_TICKS - 1));
        assertTrue(silence.update(Map.of(), true, PanelSilence.CALM_TICKS));
    }

    @Test
    void silencingAQuietPanelDoesNotHold() {
        assertTrue(silence.update(Map.of(), true, 0));
    }

    @Test
    void aNewSystemsAlertEndsTheSilenceButAFlickeringOneDoesNot() {
        silence.update(Map.of(SINK, 3), false, 0);
        assertTrue(silence.update(Map.of(SINK, 3, FUEL, 2), true, 5));
        assertFalse(silence.update(Map.of(SINK, 3), true, 10));
        assertFalse(silence.update(Map.of(SINK, 3, FUEL, 2), true, 15));
        assertTrue(silence.update(Map.of(FUEL, 3), true, 20), "Louder");
    }
}
