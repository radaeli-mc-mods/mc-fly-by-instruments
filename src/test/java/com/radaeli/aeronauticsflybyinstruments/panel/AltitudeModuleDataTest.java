package com.radaeli.aeronauticsflybyinstruments.panel;

import com.radaeli.aeronauticsflybyinstruments.panel.AltitudeModuleData.Kind;
import com.radaeli.aeronauticsflybyinstruments.panel.AltitudeModuleData.Reference;
import com.radaeli.aeronauticsflybyinstruments.panel.AltitudeModuleData.Unit;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AltitudeModuleDataTest {
    @Test
    void aNewModuleReadsFromSeaLevelWithTheAlertOn() {
        var data = new AltitudeModuleData(Kind.ALTIMETER);
        assertEquals(Reference.SEA, data.reference());
        assertEquals(0, data.fieldElevation());
        assertEquals(0, data.selectedAltitude());
        assertTrue(data.alertEnabled());
        assertEquals(Unit.BLOCKS_PER_SECOND, data.unit());
        assertEquals(AttitudeIndicatorData.DisplayMode.AUTO, data.displayMode());
    }

    @Test
    void theModuleTypesMapToTheirKind() {
        assertEquals(Kind.ALTIMETER, Kind.ofType(PanelCoordinates.ALTIMETER));
        assertEquals(Kind.VSI, Kind.ofType(PanelCoordinates.VERTICAL_SPEED_INDICATOR));
        assertEquals(Kind.ALTIMETER, Kind.ofType(PanelCoordinates.ALTIMETER_2X2));
        assertEquals(Kind.VSI, Kind.ofType(PanelCoordinates.VERTICAL_SPEED_INDICATOR_2X2));
    }

    @Test
    void theAltitudeIsCountedFromTheChosenZero() {
        assertEquals(37, Reference.SEA.altitude(100, 63, 80));
        assertEquals(20, Reference.FIELD.altitude(100, 63, 80));
        assertEquals(100, Reference.RAW.altitude(100, 63, 80));
        assertEquals(-3, Reference.SEA.altitude(60, 63, 80));
        var data = new AltitudeModuleData(Kind.ALTIMETER);
        data.setReference(Reference.FIELD);
        data.setFieldElevation(70);
        assertEquals(30, data.altitude(100, 63));
    }

    @Test
    void theVerticalSpeedUnitConverts() {
        assertEquals(5, Unit.BLOCKS_PER_SECOND.convert(5));
        assertEquals(300, Unit.BLOCKS_PER_MINUTE.convert(5));
        assertEquals(-120, Unit.BLOCKS_PER_MINUTE.convert(-2));
        assertEquals(Unit.BLOCKS_PER_MINUTE, Unit.byId("bpm").orElseThrow());
        assertTrue(Unit.byId("knots").isEmpty());
    }

    @Test
    void settingsRoundTripThroughNbt() {
        var data = new AltitudeModuleData(Kind.ALTIMETER);
        data.setReference(Reference.FIELD);
        data.setFieldElevation(-12);
        data.setSelectedAltitude(250);
        data.setAlertEnabled(false);
        data.setUnit(Unit.BLOCKS_PER_MINUTE);
        data.setDisplayMode(AttitudeIndicatorData.DisplayMode.NIGHT);
        var loaded = AltitudeModuleData.load(data.save(), Kind.ALTIMETER);
        assertEquals(data, loaded);
        assertEquals(Reference.FIELD, loaded.reference());
        assertEquals(-12, loaded.fieldElevation());
        assertEquals(250, loaded.selectedAltitude());
        assertFalse(loaded.alertEnabled());
        assertEquals(Unit.BLOCKS_PER_MINUTE, loaded.unit());
        assertEquals(AttitudeIndicatorData.DisplayMode.NIGHT, loaded.displayMode());
    }

    @Test
    void anOldOrDamagedSaveFallsBackToTheDefaults() {
        var empty = AltitudeModuleData.load(new CompoundTag(), Kind.VSI);
        assertEquals(new AltitudeModuleData(Kind.VSI), empty);
        assertTrue(empty.alertEnabled(), "A missing alert flag keeps the default (on)");
        var tag = new CompoundTag();
        tag.putString("Reference", "moon");
        tag.putString("Unit", "furlongs");
        tag.putString("DisplayMode", "plaid");
        tag.putInt("SelectedAltitude", 999_999);
        var loaded = AltitudeModuleData.load(tag, Kind.ALTIMETER);
        assertEquals(Reference.SEA, loaded.reference());
        assertEquals(Unit.BLOCKS_PER_SECOND, loaded.unit());
        assertEquals(AttitudeIndicatorData.DisplayMode.AUTO, loaded.displayMode());
        assertTrue(AltitudeModuleData.validAltitude(loaded.selectedAltitude()));
    }

    @Test
    void outOfRangeAltitudesAreRefused() {
        var data = new AltitudeModuleData(Kind.ALTIMETER);
        assertFalse(AltitudeModuleData.validAltitude(AltitudeModuleData.LIMIT + 1));
        assertTrue(AltitudeModuleData.validAltitude(-AltitudeModuleData.LIMIT));
        assertFalse(data.setSelectedAltitude(AltitudeModuleData.LIMIT + 1));
        assertEquals(0, data.selectedAltitude());
        assertTrue(data.setSelectedAltitude(120));
        assertEquals(120, data.selectedAltitude());
    }

    @Test
    void aCopyIsIndependent() {
        var data = new AltitudeModuleData(Kind.ALTIMETER);
        var copy = data.copy();
        assertEquals(data, copy);
        copy.setSelectedAltitude(40);
        assertNotEquals(data, copy);
        assertEquals(0, data.selectedAltitude());
    }
}
