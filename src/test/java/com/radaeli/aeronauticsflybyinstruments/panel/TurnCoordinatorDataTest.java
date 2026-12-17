package com.radaeli.aeronauticsflybyinstruments.panel;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TurnCoordinatorDataTest {
    @Test
    void aNewModuleHasTheStandardTurnAndTheAutoPalette() {
        var data = new TurnCoordinatorData();
        assertEquals(3, data.standardRate());
        assertEquals(AttitudeIndicatorData.DisplayMode.AUTO, data.displayMode());
    }

    @Test
    void theStandardRateStaysInRangeAndOnTheStep() {
        var data = new TurnCoordinatorData();
        assertTrue(data.setStandardRate(1.5));
        assertEquals(1.5, data.standardRate());
        assertTrue(data.setStandardRate(6));
        assertEquals(6, data.standardRate());
        assertTrue(data.setStandardRate(2.7));
        assertEquals(2.5, data.standardRate());
        assertFalse(data.setStandardRate(1.4));
        assertFalse(data.setStandardRate(6.1));
        assertFalse(data.setStandardRate(Double.NaN));
        assertEquals(2.5, data.standardRate());
    }

    @Test
    void settingsSurviveASaveAndLoad() {
        var data = new TurnCoordinatorData();
        data.setStandardRate(4.5);
        data.setDisplayMode(AttitudeIndicatorData.DisplayMode.NIGHT);
        var loaded = TurnCoordinatorData.load(data.save());
        assertEquals(data, loaded);
        assertEquals(4.5, loaded.standardRate());
        assertEquals(AttitudeIndicatorData.DisplayMode.NIGHT, loaded.displayMode());
    }

    @Test
    void anEmptyTagReadsAsTheDefaults() {
        assertEquals(new TurnCoordinatorData(), TurnCoordinatorData.load(new CompoundTag()));
    }

    @Test
    void corruptValuesReadAsTheDefaults() {
        var tag = new CompoundTag();
        tag.putDouble("StandardRate", 99);
        tag.putString("DisplayMode", "sepia");
        var loaded = TurnCoordinatorData.load(tag);
        assertEquals(3, loaded.standardRate());
        assertEquals(AttitudeIndicatorData.DisplayMode.AUTO, loaded.displayMode());
        var text = new CompoundTag();
        text.putString("StandardRate", "fast");
        assertEquals(3, TurnCoordinatorData.load(text).standardRate());
    }

    @Test
    void aCopyIsIndependent() {
        var data = new TurnCoordinatorData();
        var copy = data.copy();
        copy.setStandardRate(5);
        assertEquals(3, data.standardRate());
        assertNotEquals(data, copy);
    }
}
