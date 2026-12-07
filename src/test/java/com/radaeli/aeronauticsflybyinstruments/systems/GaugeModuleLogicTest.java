package com.radaeli.aeronauticsflybyinstruments.systems;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GaugeModuleLogicTest {
    private static SystemSource probe(String label, SystemProbeReading.Kind kind, long amount, long capacity, int x) {
        return SystemSource.probe(x, 0, 0, new SystemProbeReading(SystemProbeReading.Status.OK, kind, amount, capacity,
                0), SystemProbeConfig.DEFAULT.withLabel(label));
    }

    private static final SystemSource STRESS = SystemSource.stress("", 2, 1, -3,
            new KineticGaugeEndpoint.Stress(240, 256, false));
    private static final SystemSource SPEED = SystemSource.speed("", 4, 0, 0, -128);

    @Test
    void optionsListEachProbeNameOnceThenTheKineticGauges() {
        var options = GaugeModuleLogic.options(List.of(SPEED, STRESS,
                probe("Fuel", SystemProbeReading.Kind.FLUID, 500, 1000, 0),
                probe("fuel", SystemProbeReading.Kind.FLUID, 100, 1000, 1),
                probe("Battery", SystemProbeReading.Kind.ENERGY, 5, 10, 2)));
        assertEquals(List.of("probe:Battery", "probe:Fuel", "stress:2,1,-3", "speed:4,0,0"),
                options.stream().map(GaugeModuleLogic.Option::key).toList());
        assertEquals(SystemSource.ENERGY, options.getFirst().kind());
    }

    @Test
    void aProbeNameSumsEveryTankWithThatName() {
        var sources = List.of(probe("Fuel", SystemProbeReading.Kind.FLUID, 500, 1000, 0),
                probe("FUEL", SystemProbeReading.Kind.FLUID, 100, 1000, 1));
        var display = GaugeModuleLogic.display("probe:fuel", sources);
        assertTrue(display.ok());
        assertEquals(0.3f, display.ratio(), 1e-6);
        assertEquals("Fuel", display.label());
        assertEquals(2, display.severity(), "the worst probe of the name counts, as on the computer");
        var low = GaugeModuleLogic.display("probe:Fuel",
                List.of(probe("Fuel", SystemProbeReading.Kind.FLUID, 30, 1000, 0)));
        assertEquals(3, low.severity());
    }

    @Test
    void autoFollowsTheFirstSource() {
        var display = GaugeModuleLogic.display(GaugeModuleLogic.AUTO, List.of(SPEED, STRESS));
        assertEquals(SystemSource.STRESS, display.kind());
        assertEquals(2, display.severity());
        assertEquals(GaugeModuleLogic.Display.NO_SOURCE, GaugeModuleLogic.display("", List.of()));
    }

    @Test
    void kineticGaugesArePickedByPosition() {
        var speed = GaugeModuleLogic.display("speed:4,0,0", List.of(SPEED, STRESS));
        assertEquals(0.5f, speed.ratio(), 1e-6);
        assertEquals(0, speed.severity());
        assertEquals("no_source", GaugeModuleLogic.display("speed:9,9,9", List.of(SPEED)).status());
        var unread = SystemSource.unavailable(KineticGaugeEndpoint.STRESSOMETER, "", 2, 1, -3, SystemSource.UNLOADED);
        assertEquals("no_data", GaugeModuleLogic.display("stress:2,1,-3", List.of(unread)).status());
    }

    @Test
    void aProbeThatCannotReadShowsNoData() {
        var missing = SystemSource.probe(0, 0, 0, SystemProbeReading.noTarget(0),
                SystemProbeConfig.DEFAULT.withLabel("Aux"));
        assertEquals("no_data", GaugeModuleLogic.display("probe:Aux", List.of(missing)).status());
        assertEquals("no_source", GaugeModuleLogic.display("probe:Other", List.of(missing)).status());
    }

    @Test
    void keysAreValidatedBeforeTheyAreStored() {
        assertTrue(GaugeModuleLogic.validKey(""));
        assertTrue(GaugeModuleLogic.validKey("probe:Left tank"));
        assertTrue(GaugeModuleLogic.validKey("stress:-1,2,30"));
        assertFalse(GaugeModuleLogic.validKey("probe:"));
        assertFalse(GaugeModuleLogic.validKey("probe:a;b"));
        assertFalse(GaugeModuleLogic.validKey("stress:1,2"));
        assertFalse(GaugeModuleLogic.validKey("speed:a,b,c"));
        assertFalse(GaugeModuleLogic.validKey("gpws.any"));
        assertFalse(GaugeModuleLogic.validKey(null));
    }

    @Test
    void theCurrentPickStaysListedWhenItsSourceLeaves() {
        var options = GaugeModuleLogic.withCurrent(List.of(), "probe:Fuel");
        assertEquals("missing", options.getFirst().status());
        assertEquals(1, GaugeModuleLogic.withCurrent(options, "probe:FUEL").size());
        assertTrue(GaugeModuleLogic.withCurrent(List.of(), "").isEmpty());
    }

    @Test
    void displaysOnlyResyncOnVisibleChanges() {
        var display = new GaugeModuleLogic.Display("ok", SystemSource.FLUID, "Fuel", 0.5f, 0);
        assertFalse(display.differsVisibly(new GaugeModuleLogic.Display("ok", SystemSource.FLUID, "Fuel", 0.505f, 0)));
        assertTrue(display.differsVisibly(new GaugeModuleLogic.Display("ok", SystemSource.FLUID, "Fuel", 0.52f, 0)));
        assertTrue(display.differsVisibly(new GaugeModuleLogic.Display("ok", SystemSource.FLUID, "Fuel", 0.5f, 2)));
        assertTrue(display.differsVisibly(null));
        assertEquals(1f, new GaugeModuleLogic.Display("ok", "stress", "", 1.4f, 3).ratio(), "the bar stops full");
        assertEquals("50%", GaugeModuleLogic.percent(display));
        assertEquals("---", GaugeModuleLogic.percent(GaugeModuleLogic.Display.NO_SOURCE));
    }
}
