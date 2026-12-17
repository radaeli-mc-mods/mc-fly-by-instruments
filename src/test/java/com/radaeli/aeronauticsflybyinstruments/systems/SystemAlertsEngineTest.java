package com.radaeli.aeronauticsflybyinstruments.systems;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class SystemAlertsEngineTest {
    private static final SystemProbeConfig CONFIG = SystemProbeConfig.DEFAULT;

    private static SystemSource probe(String label, SystemProbeReading.Kind kind, long amount, long capacity, int x) {
        return SystemSource.probe(x, 0, 0, new SystemProbeReading(SystemProbeReading.Status.OK, kind, amount, capacity,
                0), CONFIG.withLabel(label));
    }

    private static SystemSource stress(double used, double capacity, boolean overstressed) {
        return SystemSource.stress("", 0, 1, 0, new KineticGaugeEndpoint.Stress(used, capacity, overstressed));
    }

    @Test
    void withoutSourcesEveryGroupIsUnavailable() {
        var evaluation = SystemAlerts.evaluate(List.of(), Set.of());
        for (SystemAlertChannel channel : SystemAlertChannel.values()) {
            assertEquals(SystemAlerts.State.UNAVAILABLE, evaluation.channel(channel).state());
        }
        assertEquals("none", evaluation.level());
        assertTrue(evaluation.alerts().isEmpty());
    }

    @Test
    void overstressWarnsAndHighStressCautions() {
        assertEquals(3, SystemAlerts.evaluate(List.of(stress(300, 256, true)), Set.of())
                .channel(SystemAlertChannel.OVERSTRESS).severity());
        assertEquals(2, SystemAlerts.evaluate(List.of(stress(240, 256, false)), Set.of())
                .channel(SystemAlertChannel.OVERSTRESS).severity());
        var quiet = SystemAlerts.evaluate(List.of(stress(100, 256, false)), Set.of());
        assertEquals(SystemAlerts.State.INACTIVE, quiet.channel(SystemAlertChannel.OVERSTRESS).state());
        assertEquals("normal", quiet.level());
    }

    @Test
    void probesWithTheSameNameAreOneAlertWhateverTheirCase() {
        var evaluation = SystemAlerts.evaluate(List.of(
                probe("Fuel", SystemProbeReading.Kind.FLUID, 900, 1000, 0),
                probe("fuel", SystemProbeReading.Kind.FLUID, 40, 1000, 1),
                probe("Battery", SystemProbeReading.Kind.ENERGY, 900, 1000, 2)), Set.of());
        assertEquals(2, evaluation.labels().size());
        assertEquals(3, evaluation.labels().get("Fuel"));
        assertEquals(0, evaluation.labels().get("Battery"));
        assertEquals(1, evaluation.alerts().size());
        assertEquals("probe:Fuel", evaluation.alerts().getFirst().id());
        assertEquals(3, evaluation.channel(SystemAlertChannel.LOW_FLUID).severity());
        assertEquals(SystemAlerts.State.INACTIVE, evaluation.channel(SystemAlertChannel.LOW_ENERGY).state());
        assertEquals("warning", evaluation.level());
    }

    @Test
    void inventoryProbesAlertInTheirOwnGroup() {
        var evaluation = SystemAlerts.evaluate(List.of(
                probe("Cargo", SystemProbeReading.Kind.ITEMS, 30, 1000, 0),
                probe("Fuel", SystemProbeReading.Kind.FLUID, 900, 1000, 1)), Set.of());
        assertEquals(3, evaluation.channel(SystemAlertChannel.LOW_ITEMS).severity());
        assertEquals(SystemAlerts.State.ACTIVE, evaluation.channel(SystemAlertChannel.LOW_ITEMS).state());
        assertEquals(SystemAlerts.State.INACTIVE, evaluation.channel(SystemAlertChannel.LOW_FLUID).state());
        assertEquals(List.of("probe:Cargo"), evaluation.alerts().stream().map(SystemAlerts.Alert::id).toList());
        assertEquals(SystemAlertChannel.LOW_ITEMS, evaluation.alerts().getFirst().channel());

        var inhibited = SystemAlerts.evaluate(List.of(probe("Cargo", SystemProbeReading.Kind.ITEMS, 0, 1000, 0)),
                Set.of(SystemAlertChannel.LOW_ITEMS));
        assertEquals(SystemAlerts.State.INHIBITED, inhibited.channel(SystemAlertChannel.LOW_ITEMS).state());
        assertTrue(inhibited.alerts().isEmpty());
    }

    @Test
    void severalNamedTanksAlertApartWarningsFirst() {
        var evaluation = SystemAlerts.evaluate(List.of(
                probe("Left tank", SystemProbeReading.Kind.FLUID, 150, 1000, 0),
                probe("Right tank", SystemProbeReading.Kind.FLUID, 10, 1000, 1),
                stress(240, 256, false)), Set.of());
        assertEquals(List.of("probe:Right tank", "overstress", "probe:Left tank"),
                evaluation.alerts().stream().map(SystemAlerts.Alert::id).toList());
    }

    @Test
    void inhibitedGroupsStayQuiet() {
        var evaluation = SystemAlerts.evaluate(List.of(probe("Fuel", SystemProbeReading.Kind.FLUID, 0, 1000, 0)),
                Set.of(SystemAlertChannel.LOW_FLUID));
        assertEquals(SystemAlerts.State.INHIBITED, evaluation.channel(SystemAlertChannel.LOW_FLUID).state());
        assertEquals(0, evaluation.labels().get("Fuel"));
        assertTrue(evaluation.alerts().isEmpty());
    }

    @Test
    void aProbeWithNothingToReadKeepsItsNameButDoesNotAlert() {
        var missing = SystemSource.probe(0, 0, 0, SystemProbeReading.noTarget(0), CONFIG.withLabel("Aux"));
        var evaluation = SystemAlerts.evaluate(List.of(missing), Set.of());
        assertEquals(0, evaluation.labels().get("Aux"));
        assertEquals(SystemAlerts.State.UNAVAILABLE, evaluation.channel(SystemAlertChannel.LOW_FLUID).state());
    }

    @Test
    void channelsAndSeverityNames() {
        assertEquals("system.low_fluid", SystemAlertChannel.LOW_FLUID.channel());
        assertEquals("system.probe:Fuel", SystemAlertChannel.probeChannel("Fuel"));
        assertEquals(SystemAlertChannel.OVERSTRESS, SystemAlertChannel.byId("overstress").orElseThrow());
        assertTrue(SystemAlertChannel.byId("nope").isEmpty());
        assertEquals("warning", SystemAlerts.severityId(3));
        assertEquals("caution", SystemAlerts.severityId(2));
        assertEquals("none", SystemAlerts.severityId(0));
    }
}
