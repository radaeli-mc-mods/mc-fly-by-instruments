package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.panel.ModuleRotation;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.radaeli.aeronauticsflybyinstruments.client.ModuleVariantPreviewSpec.*;
import static org.junit.jupiter.api.Assertions.*;

class ModuleVariantPreviewSpecTest {
    @Test
    void everyModuleTypeHasABoxTheCameraCanFrame() {
        for (String type : ModuleRotation.TYPES) {
            for (boolean wedge : new boolean[] {true, false}) {
                var box = bounds(type, wedge);
                assertTrue(box.maxX() > box.minX() && box.maxY() > box.minY() && box.maxZ() > box.minZ(), type);
                assertTrue(box.radius() > 0.05f && box.radius() < 1, type + " " + box.radius());
                assertTrue(box.minX() >= 0 && box.maxX() <= 16 && box.minZ() >= 0 && box.maxZ() <= 16, type);
            }
        }
    }

    @Test
    void theAttitudeWedgeIsTallerThanThePlateAndOnlyForThatModule() {
        for (String type : List.of(PanelCoordinates.ATTITUDE_INDICATOR, PanelCoordinates.ATTITUDE_INDICATOR_3X3)) {
            assertEquals(12, bounds(type, true).maxY());
            assertEquals(3, bounds(type, false).maxY());
        }
        assertEquals(bounds("lamp", true), bounds("lamp", false));
    }

    @Test
    void theFooterOffersTogglesWhereTheyMeanSomething() {
        assertEquals(List.of(Toggle.POWER, Toggle.LAMP_COLOR), toggles("lamp"));
        assertEquals(List.of(Toggle.POWER, Toggle.LAMP_COLOR), toggles("lamp_2x1"));
        assertEquals(List.of(Toggle.POWER), toggles("switch"));
        assertEquals(List.of(Toggle.POWER), toggles("button"));
        assertEquals(List.of(Toggle.ATTITUDE_SHAPE), toggles(PanelCoordinates.ATTITUDE_INDICATOR));
        assertEquals(List.of(Toggle.ATTITUDE_SHAPE), toggles(PanelCoordinates.ATTITUDE_INDICATOR_3X3));
        for (String type : List.of("buzzer", "dial", "gauge", "fms")) assertTrue(toggles(type).isEmpty(), type);
    }

    @Test
    void aLampOpensLitAndTogglesFlipOneValueEach() {
        var lamp = new State("lamp");
        assertTrue(lamp.on && !lamp.amber && lamp.wedge);
        lamp.flip(Toggle.POWER);
        lamp.flip(Toggle.LAMP_COLOR);
        lamp.flip(Toggle.ATTITUDE_SHAPE);
        assertFalse(lamp.value(Toggle.POWER));
        assertTrue(lamp.value(Toggle.LAMP_COLOR));
        assertFalse(lamp.value(Toggle.ATTITUDE_SHAPE));
        assertFalse(new State("switch").on);
    }

    @Test
    void theDemoValuesStayInRange() {
        for (double t = 0; t < 30; t += 0.37) {
            float ratio = gaugeRatio(t);
            assertTrue(ratio > 0.05f && ratio < 0.95f, "ratio " + ratio);
            assertTrue(gaugeSeverity(ratio) >= 1 && gaugeSeverity(ratio) <= 3);
            assertTrue(dialFraction(t) >= 0 && dialFraction(t) <= 1);
        }
        assertEquals(1, gaugeSeverity(0.3f));
        assertEquals(2, gaugeSeverity(0.75f));
        assertEquals(3, gaugeSeverity(0.9f));
    }
}
