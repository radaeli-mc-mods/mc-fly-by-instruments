package com.radaeli.aeronauticsflybyinstruments.integration.display;

import com.radaeli.aeronauticsflybyinstruments.avionics.SensorAvailability;
import com.radaeli.aeronauticsflybyinstruments.avionics.SensorReading;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RadarAltimeterDisplaySourceTest {
    private static final RenderedText EN = RenderedText.of("en_us");
    private static final long NOW = 1000, MAX_AGE = 10;
    private static final SensorAvailability OPERATING = new SensorAvailability(true, NOW);

    private static String text(SensorReading<Double> reading, SensorAvailability availability, boolean compact) {
        return EN.text(RadarAltimeterDisplaySource.format(reading, availability, NOW, MAX_AGE, compact));
    }

    @Test
    void validReadingIsRoundedToWholeBlocks() {
        var reading = SensorReading.valid(47.6, "blocks", NOW);
        assertEquals("AGL: 48 m", text(reading, OPERATING, false));
        assertEquals("48", text(reading, OPERATING, true));
    }

    @Test
    void noTerrainInRangeShowsDashes() {
        var reading = SensorReading.<Double>unavailable("blocks", NOW);
        assertEquals("AGL: ---", text(reading, OPERATING, false));
        assertEquals("---", text(reading, OPERATING, true));
    }

    @Test
    void failedOrSilentSensorsShowInop() {
        var failed = SensorReading.<Double>failed("blocks", NOW);
        var valid = SensorReading.valid(48.0, "blocks", NOW);
        assertEquals("AGL: INOP", text(failed, OPERATING, false));
        assertEquals("AGL: INOP", text(valid, SensorAvailability.UNKNOWN, false));
        assertEquals("INOP", text(valid, new SensorAvailability(true, NOW - MAX_AGE - 1), true));
    }

    @Test
    void anOldValueIsNeverFrozenOnTheDisplay() {
        assertEquals("AGL: 48 m", text(SensorReading.valid(48.0, "blocks", NOW - MAX_AGE), OPERATING, false));
        assertEquals("AGL: INOP", text(SensorReading.valid(48.0, "blocks", NOW - MAX_AGE - 1), OPERATING, false));
    }

    @Test
    void impossibleValuesShowInop() {
        assertEquals("INOP", text(SensorReading.valid(Double.NaN, "blocks", NOW), OPERATING, true));
        assertEquals("INOP", text(SensorReading.valid(-1.0, "blocks", NOW), OPERATING, true));
    }

    @Test
    void portugueseUsesTheSameShapes() {
        var component = RadarAltimeterDisplaySource.format(SensorReading.valid(3.0, "blocks", NOW), OPERATING, NOW,
                MAX_AGE, false);
        assertEquals("AGL: 3 m", RenderedText.of("pt_br").text(component));
    }
}
