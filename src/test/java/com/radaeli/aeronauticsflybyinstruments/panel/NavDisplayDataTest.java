package com.radaeli.aeronauticsflybyinstruments.panel;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class NavDisplayDataTest {
    @Test
    void theDefaultsAreTheRoseHeadingUpAtFiveHundredBlocksWithTwentyFiveBlocksPerDot() {
        var data = new NavDisplayData();
        assertEquals(NavDisplayData.Mode.ROSE, data.mode());
        assertEquals(NavDisplayData.Orientation.HEADING_UP, data.orientation());
        assertFalse(data.northUp());
        assertEquals(500, data.range());
        assertEquals(25, data.cdiScale());
        assertTrue(data.fmsLink().isEmpty(), "Automatic");
        assertEquals(AttitudeIndicatorData.DisplayMode.AUTO, data.displayMode());
        assertEquals(data, NavDisplayData.load(new CompoundTag()), "A save from before every setting");
    }

    @Test
    void everySettingSurvivesASaveAndACopy() {
        var data = new NavDisplayData();
        UUID fms = UUID.randomUUID();
        data.setMode(NavDisplayData.Mode.ARC);
        data.setOrientation(NavDisplayData.Orientation.NORTH_UP);
        assertTrue(data.setRange(2000));
        assertTrue(data.setCdiScale(50));
        data.setFmsLink(fms);
        data.setDisplayMode(AttitudeIndicatorData.DisplayMode.NIGHT);
        var loaded = NavDisplayData.load(data.save());
        assertEquals(data, loaded);
        assertEquals(data, data.copy());
        assertEquals(NavDisplayData.Mode.ARC, loaded.mode());
        assertEquals(2000, loaded.range());
        assertEquals(50, loaded.cdiScale());
        assertEquals(fms, loaded.fmsLink().orElseThrow());
        assertEquals(AttitudeIndicatorData.DisplayMode.NIGHT, loaded.displayMode());
        assertTrue(loaded.northUp());
        data.setFmsLink(null);
        assertTrue(data.copy().fmsLink().isEmpty());
        assertFalse(data.save().hasUUID("FmsLink"));
        assertNotEquals(data, loaded);
    }

    @Test
    void northUpOnlyAppliesToTheMap() {
        var data = new NavDisplayData();
        data.setOrientation(NavDisplayData.Orientation.NORTH_UP);
        assertFalse(data.northUp(), "The rose always turns with the heading");
        data.setMode(NavDisplayData.Mode.ARC);
        assertTrue(data.northUp());
    }

    @Test
    void onlyTheOfferedRangesAndScalesAreAccepted() {
        var data = new NavDisplayData();
        assertFalse(data.setRange(300));
        assertFalse(data.setRange(0));
        assertEquals(500, data.range());
        assertFalse(data.setCdiScale(30));
        assertEquals(25, data.cdiScale());
        for (int range : NavDisplayData.RANGES) assertTrue(data.setRange(range));
        for (int scale : NavDisplayData.CDI_SCALES) assertTrue(data.setCdiScale(scale));
    }

    @Test
    void theRangeCyclesAndWraps() {
        var data = new NavDisplayData();
        data.setRange(250);
        int[] expected = {500, 1000, 2000, 125, 250};
        for (int range : expected) {
            data.cycleRange();
            assertEquals(range, data.range());
        }
        assertEquals(NavDisplayData.Mode.ARC, NavDisplayData.Mode.ROSE.toggled());
        assertEquals(NavDisplayData.Mode.ROSE, NavDisplayData.Mode.ARC.toggled());
    }

    @Test
    void theTerrainMapIsOffByDefaultAndSurvivesASave() {
        var data = new NavDisplayData();
        assertFalse(data.terrain());
        // A save from before the terrain map reads as off.
        assertFalse(NavDisplayData.load(new net.minecraft.nbt.CompoundTag()).terrain());
        data.setTerrain(true);
        var loaded = NavDisplayData.load(data.save());
        assertTrue(loaded.terrain());
        assertEquals(data, loaded);
        assertNotEquals(new NavDisplayData(), loaded);
        assertTrue(data.copy().terrain());
        assertTrue(NavDisplayData.RANGES.contains(NavDisplayData.TERRAIN_POP_UP_RANGE));
        assertEquals(NavDisplayData.TERRAIN_POP_UP_RANGE, NavDisplayData.RANGES.getFirst());
    }

    @Test
    void badSavedValuesReadAsDefaults() {
        var tag = new NavDisplayData().save();
        tag.putString("Mode", "radar");
        tag.putString("Orientation", "down");
        tag.putInt("Range", 123);
        tag.putInt("CdiScale", -4);
        tag.putString("DisplayMode", "dusk");
        var loaded = NavDisplayData.load(tag);
        assertEquals(new NavDisplayData(), loaded);
        var wrongTypes = new CompoundTag();
        wrongTypes.putInt("Mode", 1);
        wrongTypes.putString("Range", "1000");
        assertEquals(new NavDisplayData(), NavDisplayData.load(wrongTypes));
    }

    @Test
    void identifiersRoundTrip() {
        for (var mode : NavDisplayData.Mode.values()) assertEquals(mode, NavDisplayData.Mode.byId(mode.id()).orElseThrow());
        for (var orientation : NavDisplayData.Orientation.values()) {
            assertEquals(orientation, NavDisplayData.Orientation.byId(orientation.id()).orElseThrow());
        }
        assertTrue(NavDisplayData.Mode.byId("map").isEmpty());
    }
}
