package com.radaeli.aeronauticsflybyinstruments.panel;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LampIndicationTest {
    private static PanelGrid.Module module(String type, String source, String channel, int severity) {
        return new PanelGrid.Module(type, 0, 0, 1, 1, "test", 0.5, source, channel, severity, 100);
    }

    @Test
    void storedFieldsReadAsIndications() {
        assertEquals("warning", LampIndication.of(module("lamp", "gpws", "gpws.any", 3)));
        assertEquals("caution", LampIndication.of(module("lamp", "gpws", "gpws.any", 2)));
        assertEquals("caution", LampIndication.of(module("lamp", "gpws", "gpws.any", 1)));
        assertEquals("inop", LampIndication.of(module("lamp", "gpws", "gpws.sensor_fail", 2)));
        assertEquals("function:terrain", LampIndication.of(module("lamp", "gpws", "gpws.terrain", 3)));
        assertEquals("test", LampIndication.of(module("lamp", "test", "gpws.any", 2)));
        assertEquals("redstone_link", LampIndication.of(module("lamp", "redstone_link", "gpws.any", 2)));
        assertEquals("lua", LampIndication.of(module("lamp", "lua", "gpws.any", 2)));
    }

    @Test
    void everyOfferedIndicationRoundTripsThroughTheStoredFields() {
        for (String type : new String[]{"lamp", "buzzer"}) {
            for (String indication : LampIndication.choices(type)) {
                var fields = LampIndication.fields(indication).orElseThrow();
                var stored = module(type, fields.source(), fields.alertChannel(), fields.minimumSeverity());
                assertEquals(indication, LampIndication.of(stored), indication);
            }
        }
        assertTrue(LampIndication.fields("function:sensor_fail").isEmpty(), "INOP has its own indication");
        assertTrue(LampIndication.fields("anything").isEmpty());
    }

    @Test
    void lowAltitudeModeIsALampOnlyAmberIndication() {
        assertTrue(LampIndication.choices("lamp").contains(LampIndication.LOW_ALTITUDE));
        assertFalse(LampIndication.choices("buzzer").contains(LampIndication.LOW_ALTITUDE));
        assertEquals(LampIndication.Color.AMBER, LampIndication.color(LampIndication.LOW_ALTITUDE, 2));
    }

    @Test
    void buzzersChooseGpwsSystemsOrAllEachForEveryAlertOrRedOnly() {
        assertEquals(java.util.List.of("caution", "warning", "system_caution", "system_warning", "all_caution",
                "all_warning"), LampIndication.choices("buzzer"));
        assertEquals("warning", LampIndication.next("buzzer", "caution", 1));
        assertEquals("system_caution", LampIndication.next("buzzer", "warning", 1));
        assertEquals("caution", LampIndication.next("buzzer", "all_warning", 1));
    }

    @Test
    void systemsIndicationsMapOntoTheSystemChannels() {
        assertEquals("system_warning", LampIndication.of(module("lamp", "gpws", "system.any", 3)));
        assertEquals("system_caution", LampIndication.of(module("lamp", "gpws", "system.any", 2)));
        assertEquals("all_warning", LampIndication.of(module("buzzer", "gpws", "alert.any", 3)));
        assertEquals("system:overstress", LampIndication.of(module("lamp", "gpws", "system.overstress", 2)));
        assertEquals("probe:Fuel", LampIndication.of(module("lamp", "gpws", "system.probe:Fuel", 2)));
        assertEquals("system.probe:Left tank", LampIndication.fields("probe:Left tank").orElseThrow().alertChannel());
        assertTrue(LampIndication.choices("lamp").containsAll(java.util.List.of("system:overstress",
                "system:low_fluid", "system:low_energy", "system:low_items", "system_warning", "all_caution")));
    }

    @Test
    void probeLabelsAreOfferedFromTheNetworkAndAcceptedWhenValid() {
        var choices = LampIndication.choices("lamp", java.util.List.of("Fuel", "Battery", "Left tank"));
        assertTrue(choices.containsAll(java.util.List.of("probe:Fuel", "probe:Battery", "probe:Left tank")));
        assertTrue(LampIndication.offered("lamp", "probe:Aux"), "a probe may be off the network for a moment");
        assertFalse(LampIndication.offered("buzzer", "probe:Fuel"));
        assertFalse(LampIndication.offered("lamp", "probe:"));
        assertFalse(LampIndication.offered("lamp", "probe:bad;label"));
        assertEquals(LampIndication.Color.RED, LampIndication.color("probe:Fuel", 3));
        assertEquals(LampIndication.Color.AMBER, LampIndication.color("probe:Fuel", 2));
        assertEquals(LampIndication.Color.RED, LampIndication.color("system_warning", 0));
        assertEquals(LampIndication.Color.AMBER, LampIndication.color("all_caution", 3));
    }

    @Test
    void redstoneLinkAndLuaAreOfferedAndPartOfWrenchScrollCycle() {
        assertTrue(LampIndication.choices("lamp").contains("redstone_link"));
        assertTrue(LampIndication.choices("lamp").contains("lua"));
        assertTrue(LampIndication.available("redstone_link"));
        assertTrue(LampIndication.available("lua"));
        assertEquals("caution", LampIndication.next("lamp", "warning", 1));
        assertEquals("system_warning", LampIndication.next("lamp", "caution", 1));
        assertEquals("system_caution", LampIndication.next("lamp", "system_warning", 1));
        assertEquals("redstone_link", LampIndication.next("lamp", "system_caution", 1));
        assertEquals("lua", LampIndication.next("lamp", "redstone_link", 1));
        assertEquals("warning", LampIndication.next("lamp", "lua", 1));
        assertEquals("redstone_link", LampIndication.next("lamp", "lua", -1));
        assertEquals("warning", LampIndication.next("lamp", "caution", -1));
        assertEquals("warning", LampIndication.next("lamp", "function:terrain", 1), "Other indications restart the cycle");
    }

    @Test
    void colourFollowsTheIndicationAndSingleFunctionsFollowSeverity() {
        assertEquals(LampIndication.Color.RED, LampIndication.color("warning", 0));
        assertEquals(LampIndication.Color.AMBER, LampIndication.color("caution", 3));
        assertEquals(LampIndication.Color.AMBER, LampIndication.color("inop", 2));
        assertEquals(LampIndication.Color.AMBER, LampIndication.color("function:pull_up", 0));
        assertEquals(LampIndication.Color.AMBER, LampIndication.color("function:pull_up", 2));
        assertEquals(LampIndication.Color.RED, LampIndication.color("function:pull_up", 3));
    }

    @Test
    void theAltitudeAlertIsALampOnlyIndicationOnItsOwnChannel() {
        assertTrue(LampIndication.choices("lamp").contains(LampIndication.ALT_ALERT));
        assertFalse(LampIndication.choices("buzzer").contains(LampIndication.ALT_ALERT));
        var fields = LampIndication.fields(LampIndication.ALT_ALERT).orElseThrow();
        assertEquals("gpws", fields.source());
        assertEquals(LampIndication.ALT_ALERT_CHANNEL, fields.alertChannel());
        assertEquals(LampIndication.ALT_ALERT, LampIndication.of(module("lamp", fields.source(), fields.alertChannel(),
                fields.minimumSeverity())));
    }
}
