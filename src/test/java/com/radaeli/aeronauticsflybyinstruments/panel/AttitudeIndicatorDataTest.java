package com.radaeli.aeronauticsflybyinstruments.panel;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AttitudeIndicatorDataTest {
    @Test
    void bothTapesAreOnByDefault() {
        var data = new AttitudeIndicatorData();
        assertTrue(data.altitudeTape());
        assertTrue(data.speedTape());
        assertTrue(AttitudeIndicatorData.load(new CompoundTag()).speedTape(), "a save from before the setting");
    }

    @Test
    void theSpeedTapeSurvivesASaveAndCanBeCopied() {
        var data = new AttitudeIndicatorData();
        data.setSpeedTape(false);
        data.setAltitudeTape(false);
        var loaded = AttitudeIndicatorData.load(data.save());
        assertFalse(loaded.speedTape());
        assertFalse(loaded.altitudeTape());
        assertFalse(data.copy().speedTape());
    }

    @Test
    void theDisplayFollowsTheSkyUntilThePilotHoldsDayOrNight() {
        var data = new AttitudeIndicatorData();
        assertEquals(AttitudeIndicatorData.DisplayMode.AUTO, data.displayMode());
        assertEquals(AttitudeIndicatorData.DisplayMode.AUTO, AttitudeIndicatorData.load(new CompoundTag()).displayMode(),
                "a save from before the setting");
        assertEquals(0.4f, AttitudeIndicatorData.DisplayMode.AUTO.night(0.4f));
        assertEquals(0f, AttitudeIndicatorData.DisplayMode.DAY.night(0.9f));
        assertEquals(1f, AttitudeIndicatorData.DisplayMode.NIGHT.night(0f));
    }

    @Test
    void theDisplayModeSurvivesASaveACopyAndBadData() {
        for (var mode : AttitudeIndicatorData.DisplayMode.values()) {
            var data = new AttitudeIndicatorData();
            data.setDisplayMode(mode);
            assertEquals(mode, AttitudeIndicatorData.load(data.save()).displayMode());
            assertEquals(mode, data.copy().displayMode());
            assertEquals(mode, AttitudeIndicatorData.DisplayMode.byId(mode.id()).orElseThrow());
        }
        var tag = new AttitudeIndicatorData().save();
        tag.putString("DisplayMode", "dusk");
        assertEquals(AttitudeIndicatorData.DisplayMode.AUTO, AttitudeIndicatorData.load(tag).displayMode());
        var data = new AttitudeIndicatorData();
        data.setDisplayMode(null);
        assertEquals(AttitudeIndicatorData.DisplayMode.AUTO, data.displayMode());
    }

    @Test
    void theAltitudeTapeSourceDefaultsToRadioAndSurvivesASaveACopyAndBadData() {
        assertEquals(AttitudeIndicatorData.AltitudeSource.RADIO, new AttitudeIndicatorData().altitudeSource());
        assertEquals(AttitudeIndicatorData.AltitudeSource.RADIO,
                AttitudeIndicatorData.load(new CompoundTag()).altitudeSource(), "a save from before the setting");
        for (var source : AttitudeIndicatorData.AltitudeSource.values()) {
            var data = new AttitudeIndicatorData();
            data.setAltitudeSource(source);
            assertEquals(source, AttitudeIndicatorData.load(data.save()).altitudeSource());
            assertEquals(source, data.copy().altitudeSource());
            assertEquals(source, AttitudeIndicatorData.AltitudeSource.byId(source.id()).orElseThrow());
        }
        var tag = new AttitudeIndicatorData().save();
        tag.putString("AltitudeSource", "sonar");
        assertEquals(AttitudeIndicatorData.AltitudeSource.RADIO, AttitudeIndicatorData.load(tag).altitudeSource());
        var data = new AttitudeIndicatorData();
        data.setAltitudeSource(null);
        assertEquals(AttitudeIndicatorData.AltitudeSource.RADIO, data.altitudeSource());
    }
}
