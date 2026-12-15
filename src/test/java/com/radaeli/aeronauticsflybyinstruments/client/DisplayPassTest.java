package com.radaeli.aeronauticsflybyinstruments.client;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DisplayPassTest {
    @AfterEach
    void reset() {
        DisplayPass.reset();
    }

    @Test
    void autoDrawsBeaconUnderAShaderPack() {
        assertEquals(DisplayPass.Pass.BEACON, DisplayPass.resolve(DisplayPass.Mode.AUTO, true, false));
        assertEquals(DisplayPass.Pass.BEACON, DisplayPass.resolve(DisplayPass.Mode.AUTO, true, true));
        assertEquals(DisplayPass.Pass.FLAT, DisplayPass.resolve(DisplayPass.Mode.AUTO, false, false));
        assertEquals(DisplayPass.Pass.BEACON, DisplayPass.resolve(null, true, false), "no mode reads as auto");
    }

    @Test
    void forcedModesIgnoreThePackAndTheDimension() {
        for (boolean pack : new boolean[] {true, false}) {
            for (boolean end : new boolean[] {true, false}) {
                assertEquals(DisplayPass.Pass.FLAT, DisplayPass.resolve(DisplayPass.Mode.FLAT, pack, end));
                assertEquals(DisplayPass.Pass.LIGHTNING, DisplayPass.resolve(DisplayPass.Mode.LIGHTNING, pack, end));
                assertEquals(DisplayPass.Pass.BEACON, DisplayPass.resolve(DisplayPass.Mode.BEACON, pack, end));
            }
        }
    }

    @Test
    void defaultsAreAutoAtTheCalibratedDayAndNightBrightness() {
        assertEquals(DisplayPass.Mode.AUTO, DisplayPass.mode());
        assertEquals(0.75f, DisplayPass.dayBrightness());
        assertEquals(0.6f, DisplayPass.nightBrightness());
    }

    @Test
    void brightnessIsClampedToItsRange() {
        assertEquals(DisplayPass.MIN_BRIGHTNESS, DisplayPass.setDayBrightness(0));
        assertEquals(DisplayPass.MAX_BRIGHTNESS, DisplayPass.setNightBrightness(9));
        assertEquals(0.7f, DisplayPass.setDayBrightness(0.7f));
        assertEquals(DisplayPass.DEFAULT_DAY_BRIGHTNESS, DisplayPass.setDayBrightness(Float.NaN));
        assertEquals(DisplayPass.DEFAULT_NIGHT_BRIGHTNESS, DisplayPass.setNightBrightness(Float.NaN));
    }

    @Test
    void daylightRunsFromTheNightToTheNoonSky() {
        assertEquals(0f, DisplayPass.daylight(0.2f));
        assertEquals(1f, DisplayPass.daylight(1f));
        assertEquals(0.5f, DisplayPass.daylight(0.6f), 1e-6f);
        assertEquals(0f, DisplayPass.daylight(0f), "clamped below");
        assertEquals(1f, DisplayPass.daylight(Float.NaN));
    }

    @Test
    void brightnessFollowsTheDaylightBetweenNightAndDay() {
        assertEquals(0.6f, DisplayPass.brightness(0), 1e-6f);
        assertEquals(0.75f, DisplayPass.brightness(1), 1e-6f);
        assertEquals(0.675f, DisplayPass.brightness(0.5f), 1e-6f);
        assertEquals(0.75f, DisplayPass.brightness(3), 1e-6f, "daylight clamped");
    }

    @Test
    void scaledChannelsRoundAndStayInByteRange() {
        assertEquals(0xE4, DisplayPass.scale(0xE4, 1));
        assertEquals(114, DisplayPass.scale(0xE4, 0.5f));
        assertEquals(255, DisplayPass.scale(200, 2));
        assertEquals(0, DisplayPass.scale(0, 2));
    }

    @Test
    void modesReadBackFromTheirCommandIds() {
        for (DisplayPass.Mode mode : DisplayPass.Mode.values()) {
            assertEquals(mode, DisplayPass.Mode.byId(mode.id()).orElseThrow());
        }
        assertTrue(DisplayPass.Mode.byId("bright").isEmpty());
    }

    @Test
    void gammaDarkensMidTonesAndKeepsTheEnds() {
        assertEquals(0, DisplayPass.scale(0, 1, 2.2f));
        assertEquals(255, DisplayPass.scale(255, 1, 2.2f));
        // Mid grey to about a fifth: the sRGB to linear step.
        assertEquals(56, DisplayPass.scale(128, 1, 2.2f));
        assertEquals(DisplayPass.scale(128, 0.7f), DisplayPass.scale(128, 0.7f, 1));
    }

    @Test
    void curveIsNullOnlyWhenItChangesNothing() {
        DisplayPass.setDayBrightness(1);
        assertNull(DisplayPass.curve(1));
        assertEquals(DisplayPass.scale(128, 0.6f), DisplayPass.curve(0)[128], "night brightness at night");
        DisplayPass.setGamma(2.2f);
        assertEquals(56, DisplayPass.curve(1)[128]);
        assertEquals(DisplayPass.MAX_GAMMA, DisplayPass.setGamma(9));
        assertEquals(DisplayPass.DEFAULT_GAMMA, DisplayPass.setGamma(Float.NaN));
    }
}
