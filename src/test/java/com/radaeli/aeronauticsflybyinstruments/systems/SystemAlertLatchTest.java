package com.radaeli.aeronauticsflybyinstruments.systems;

import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasSampling;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** The acknowledgement of the systems alerts: new until acknowledged, steady after, new again once cleared. */
class SystemAlertLatchTest {
    @Test
    void aNewAlertIsReportedOnceAndStartsUnacknowledged() {
        var latch = new SystemAlertLatch();
        assertEquals(List.of("probe:Fuel"), latch.update(List.of("probe:Fuel")));
        assertFalse(latch.acknowledged("probe:Fuel"));
        assertEquals(List.of(), latch.update(List.of("probe:Fuel")), "still active is not new");
        assertEquals(List.of("overstress"), latch.update(List.of("probe:Fuel", "overstress")));
    }

    @Test
    void acknowledgingMarksTheActiveOnesAndNotTheFuture() {
        var latch = new SystemAlertLatch();
        latch.update(List.of("probe:Fuel"));
        latch.acknowledgeAll();
        assertTrue(latch.acknowledged("probe:Fuel"));
        latch.update(List.of("probe:Fuel", "overstress"));
        assertTrue(latch.acknowledged("probe:Fuel"), "stays steady while it holds");
        assertFalse(latch.acknowledged("overstress"), "a later alert is new");
    }

    @Test
    void anAcknowledgedAlertThatClearsIsNewWhenItComesBack() {
        var latch = new SystemAlertLatch();
        latch.update(List.of("probe:Fuel"));
        latch.acknowledgeAll();
        latch.update(List.of());
        assertEquals(Set.of(), latch.acknowledgedIds(), "it left the set with the alert");
        assertEquals(List.of("probe:Fuel"), latch.update(List.of("probe:Fuel")));
        assertFalse(latch.acknowledged("probe:Fuel"));
    }

    @Test
    void acknowledgingWithoutAlertsDoesNothing() {
        var latch = new SystemAlertLatch();
        latch.acknowledgeAll();
        latch.update(List.of("probe:Fuel"));
        assertFalse(latch.acknowledged("probe:Fuel"));
    }

    @Test
    void theCasListsAcknowledgedAlertsSteadyAndKeepsTheirOrder() {
        var alerts = new SystemAlerts.Evaluation(java.util.Map.of(), java.util.Map.of(), List.of(
                new SystemAlerts.Alert("overstress", "", SystemAlertChannel.OVERSTRESS, 3),
                new SystemAlerts.Alert("probe:Fuel", "Fuel", SystemAlertChannel.LOW_FLUID, 2)));
        var messages = EicasSampling.systemMessages(alerts, "probe:Fuel"::equals);
        assertEquals(2, messages.size());
        assertEquals("OVERSTRESS", messages.get(0).text());
        assertFalse(messages.get(0).acknowledged());
        assertEquals("FUEL LOW", messages.get(1).text());
        assertTrue(messages.get(1).acknowledged());
        assertFalse(EicasSampling.systemMessages(alerts).get(1).acknowledged());
    }
}
