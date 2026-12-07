package com.radaeli.aeronauticsflybyinstruments.systems;

import com.radaeli.aeronauticsflybyinstruments.avionics.ReadingStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class KineticGaugeEndpointTest {
    @Test
    void stressRatioAndSeverity() {
        var normal = new KineticGaugeEndpoint.Stress(128, 256, false);
        assertEquals(0.5, normal.ratio(), 1e-9);
        assertEquals(0, normal.severity());
        assertEquals(2, new KineticGaugeEndpoint.Stress(231, 256, false).severity(), "90% cautions");
        assertEquals(3, new KineticGaugeEndpoint.Stress(300, 256, true).severity());
        assertEquals(1.0, new KineticGaugeEndpoint.Stress(10, 0, false).ratio(), "load without capacity");
        assertEquals(0.0, new KineticGaugeEndpoint.Stress(0, 0, false).ratio());
    }

    @Test
    void speedIsNormalisedOnCreatesTopSpeedEitherWay() {
        assertEquals(0.5, KineticGaugeEndpoint.speedRatio(128), 1e-9);
        assertEquals(0.5, KineticGaugeEndpoint.speedRatio(-128), 1e-9);
        assertEquals(1.0, KineticGaugeEndpoint.speedRatio(512), 1e-9);
        assertTrue(Double.isNaN(KineticGaugeEndpoint.speedRatio(Double.NaN)));
    }

    @Test
    void stressometerSignals() {
        var signals = KineticGaugeEndpoint.stressSignals(new KineticGaugeEndpoint.Stress(64, 256, false), 5);
        assertEquals(java.util.List.of(KineticGaugeEndpoint.STRESS_USED, KineticGaugeEndpoint.STRESS_CAPACITY,
                KineticGaugeEndpoint.STRESS_RATIO, KineticGaugeEndpoint.OVERSTRESSED),
                signals.stream().map(signal -> signal.name()).toList());
        assertTrue(signals.stream().allMatch(signal -> signal.reading().status() == ReadingStatus.VALID));
    }

    @Test
    void onlyCreateGaugesAreKineticEndpoints() {
        assertNull(KineticGaugeEndpoint.typeOf(null));
        assertNull(KineticGaugeEndpoint.typeOf("not a block entity"));
        assertFalse(KineticGaugeEndpoint.is(new Object()));
    }

    @Test
    void gaugesAreSystemsSources() {
        assertTrue(SystemSources.isSystemType(KineticGaugeEndpoint.SPEEDOMETER));
        assertTrue(SystemSources.isSystemType(KineticGaugeEndpoint.STRESSOMETER));
        assertTrue(SystemSources.isSystemType(SystemProbeBlockEntity.TYPE));
        assertFalse(SystemSources.isSystemType("radar_altimeter"));
        var speed = SystemSource.speed("", 0, 0, 0, 64);
        assertNull(speed.channel(), "a Speedometer never alerts");
        assertEquals(0.25, speed.ratio(), 1e-9);
    }
}
