package com.radaeli.aeronauticsflybyinstruments.systems;

import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasRanges;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SystemReadingsTest {
    private static SystemSource probe(String label, SystemProbeReading.Kind kind, long amount, long capacity, int x) {
        return SystemSource.probe(x, 0, 0, new SystemProbeReading(SystemProbeReading.Status.OK, kind, amount, capacity,
                0), SystemProbeConfig.DEFAULT.withLabel(label));
    }

    private static final SystemSource STRESS = SystemSource.stress("", 2, 1, -3,
            new KineticGaugeEndpoint.Stress(240, 256, false));
    private static final SystemSource SPEED = SystemSource.speed("", 4, 0, 0, -128);

    @Test
    void displayIsDerivedFromTheReadingForEveryKindOfKey() {
        var sources = List.of(SPEED, STRESS, probe("Fuel", SystemProbeReading.Kind.FLUID, 500, 1000, 0),
                probe("fuel", SystemProbeReading.Kind.FLUID, 100, 1000, 1),
                SystemSource.unavailable(SystemProbeBlockEntity.TYPE, "Dead", 9, 0, 0, SystemSource.NO_TARGET),
                SystemSource.unavailable(KineticGaugeEndpoint.SPEEDOMETER, "", 7, 7, 7, SystemSource.UNLOADED));
        for (String key : List.of("probe:Fuel", "probe:fuel", "probe:Dead", "probe:Nope", "stress:2,1,-3",
                "speed:4,0,0", "speed:7,7,7", "stress:0,0,0", "stress:1,2", "bogus", "probe:")) {
            assertEquals(SystemReadings.resolve(key, sources).toDisplay(), GaugeModuleLogic.display(key, sources), key);
        }
        assertEquals(GaugeModuleLogic.display("", sources), GaugeModuleLogic.display(
                GaugeModuleLogic.options(sources).getFirst().key(), sources));
    }

    @Test
    void probesWithTheSameLabelAddUp() {
        var sources = List.of(probe("Fuel", SystemProbeReading.Kind.FLUID, 500, 1000, 0),
                probe("FUEL", SystemProbeReading.Kind.FLUID, 100, 1000, 1));
        var reading = SystemReadings.resolve("probe:fuel", sources);
        assertTrue(reading.ok());
        assertEquals(0.3f, reading.ratio(), 1e-6);
        assertEquals(600, reading.value(), 1e-9);
        assertEquals(2000, reading.capacity(), 1e-9);
        assertEquals("Fuel", reading.label());
        assertEquals("mB", reading.unit());
        assertEquals(2, reading.severity());
    }

    @Test
    void anotherKindUnderTheSameLabelIsNotMixedIn() {
        var sources = List.of(probe("Aux", SystemProbeReading.Kind.FLUID, 500, 1000, 0),
                probe("Aux", SystemProbeReading.Kind.ENERGY, 10, 10, 1));
        var reading = SystemReadings.resolve("probe:Aux", sources);
        assertEquals(SystemSource.FLUID, reading.kind());
        assertEquals(1000, reading.capacity(), 1e-9);
    }

    @Test
    void kineticReadingsCarryTheRawNumbers() {
        var stress = SystemReadings.resolve("stress:2,1,-3", List.of(STRESS));
        assertEquals(240, stress.value(), 1e-9);
        assertEquals(256, stress.capacity(), 1e-9);
        assertEquals("su", stress.unit());
        var speed = SystemReadings.resolve("speed:4,0,0", List.of(SPEED));
        assertEquals(-128, speed.value(), 1e-9);
        assertEquals("rpm", speed.unit());
        assertEquals(0.5f, speed.ratio(), 1e-6);
    }

    @Test
    void stressAboveTheCapacityKeepsItsRatioInTheReadingButClampsInTheDisplay() {
        var over = SystemSource.stress("", 0, 0, 0, new KineticGaugeEndpoint.Stress(300, 256, true));
        var reading = SystemReadings.resolve("stress:0,0,0", List.of(over));
        assertTrue(reading.ratio() > 1f);
        assertEquals(1f, reading.toDisplay().ratio());
    }

    @Test
    void missingAndUnreadableSources() {
        assertEquals(EicasReading.NO_SOURCE, SystemReadings.resolve("", List.of(STRESS)));
        assertEquals(EicasReading.NO_SOURCE, SystemReadings.resolve("probe:Fuel", List.of(STRESS)));
        var dead = SystemSource.unavailable(SystemProbeBlockEntity.TYPE, "Fuel", 0, 0, 0, SystemSource.NO_TARGET);
        var reading = SystemReadings.resolve("probe:Fuel", List.of(dead));
        assertEquals("no_data", reading.status());
        assertEquals("Fuel", reading.label());
        assertFalse(reading.ok());
    }

    @Test
    void sourceRangesFollowTheSourceAndCustomRangesTheRatio() {
        var low = SystemReadings.resolve("probe:Fuel", List.of(probe("Fuel", SystemProbeReading.Kind.FLUID, 30, 1000, 0)));
        assertEquals(3, low.severity());
        assertEquals(3, EicasRanges.SOURCE.severity(low));
        var custom = EicasRanges.custom(50, 10, false);
        assertEquals(3, custom.severity(low.withSeverity(0)));
        var half = SystemReadings.resolve("probe:Fuel", List.of(probe("Fuel", SystemProbeReading.Kind.FLUID, 400, 1000, 0)));
        assertEquals(2, custom.severity(half));
        assertEquals(0, custom.severity(SystemReadings.resolve("probe:Fuel",
                List.of(probe("Fuel", SystemProbeReading.Kind.FLUID, 900, 1000, 0)))));
        assertEquals(2, custom.apply(half).severity());
    }

    @Test
    void invertedCustomRangesAlertOnTheWayUp() {
        var ranges = EicasRanges.custom(80, 95, true);
        assertTrue(ranges.valid());
        assertFalse(EicasRanges.custom(95, 80, true).valid());
        assertFalse(EicasRanges.custom(5, 20, false).valid());
        assertEquals(0, ranges.customSeverity(0.79));
        assertEquals(2, ranges.customSeverity(0.8));
        assertEquals(3, ranges.customSeverity(0.96));
        assertEquals(0, ranges.customSeverity(Double.NaN));
    }

    @Test
    void customRangesNeverAlertWithoutAReading() {
        assertEquals(0, EicasRanges.custom(50, 10, false).severity(EicasReading.NO_SOURCE));
    }

    @Test
    void speedometersStartWithCustomRangesAndTheRestFollowTheSource() {
        assertEquals(EicasRanges.Mode.CUSTOM, EicasRanges.defaultFor("speed:1,2,3").mode());
        assertEquals(EicasRanges.Mode.SOURCE, EicasRanges.defaultFor("stress:1,2,3").mode());
        assertEquals(EicasRanges.Mode.SOURCE, EicasRanges.defaultFor("probe:Fuel").mode());
        var fast = SystemReadings.resolve("speed:4,0,0", List.of(SystemSource.speed("", 4, 0, 0, 250)));
        assertEquals(0, fast.severity(), "the Speedometer reports no severity itself");
        assertEquals(3, EicasRanges.defaultFor("speed:4,0,0").severity(fast));
    }

    @Test
    void differsVisiblyChecksTheNumbersToo() {
        var a = SystemReadings.resolve("probe:Fuel", List.of(probe("Fuel", SystemProbeReading.Kind.FLUID, 500, 1000, 0)));
        var b = SystemReadings.resolve("probe:Fuel", List.of(probe("Fuel", SystemProbeReading.Kind.FLUID, 501, 1000, 0)));
        assertTrue(a.differsVisibly(b), "the printed value changed even though the bar did not");
        assertFalse(a.differsVisibly(a));
        assertTrue(a.differsVisibly(null));
    }
}
