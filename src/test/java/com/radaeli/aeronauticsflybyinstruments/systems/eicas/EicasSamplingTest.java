package com.radaeli.aeronauticsflybyinstruments.systems.eicas;

import com.radaeli.aeronauticsflybyinstruments.systems.EicasReading;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemAlertChannel;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemAlerts;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasSampling.Cas;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasSampling.CasMessage;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData.Page;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData.Widget;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** What a screen sends: only the active page's visible widgets, only visible changes, a heartbeat, the CAS. */
class EicasSamplingTest {
    private static EicasScreenData screen(Widget... widgets) {
        return new EicasScreenData(1, 5, List.of(new Page("A", List.of(widgets)),
                new Page("B", List.of(Widget.of(EicasWidgetType.BAR, 0, 0).withSources(List.of("probe:Other"))))),
                0, false, EicasScreenData.DisplayMode.AUTO);
    }

    private static EicasReading reading(float ratio, double value) {
        return new EicasReading("ok", "fluid", "", ratio, value, 1000, "mB", 0);
    }

    private static EicasSampling.Sample sample(EicasReading reading) {
        return new EicasSampling.Sample(5, 0, List.of(List.of(reading)), List.of(0), Cas.NO_COMPUTER);
    }

    @Test
    void onlyTheActivePageIsRead() {
        var data = screen(Widget.of(EicasWidgetType.BAR, 0, 0).withSources(List.of("probe:Fuel")));
        var sample = EicasSampling.build(data, 4, 4, List.of(), Cas.NO_COMPUTER);
        assertEquals(1, sample.readings().size(), "one widget on page A, none from page B");
        assertEquals(1, sample.readings().get(0).size());
        assertEquals(0, sample.activePage());
        assertEquals(5, sample.revision());
        var second = EicasSampling.build(data.withActivePage(1), 4, 4, List.of(), Cas.NO_COMPUTER);
        assertEquals(1, second.readings().size());
        assertEquals(1, second.activePage());
    }

    @Test
    void aWidgetOutsideTheSlotGridReadsNothing() {
        var data = screen(Widget.of(EicasWidgetType.BAR, 3, 3, 1, 1).withSources(List.of("probe:Fuel")));
        var sample = EicasSampling.build(data, 2, 2, List.of(), Cas.NO_COMPUTER);
        assertEquals(List.of(List.of()), sample.readings());
    }

    @Test
    void differsVisiblyIgnoresWhatTheWidgetDoesNotPrint() {
        assertTrue(EicasSampling.differsVisibly(null, sample(reading(0.5f, 500))));
        assertFalse(EicasSampling.differsVisibly(sample(reading(0.5f, 500)), sample(reading(0.5f, 500.2))));
        assertTrue(EicasSampling.differsVisibly(sample(reading(0.5f, 500)), sample(reading(0.5f, 501))));
        assertTrue(EicasSampling.differsVisibly(sample(reading(0.5f, 500)), sample(reading(0.9f, 500))));
    }

    @Test
    void aNewRevisionPageOrCasAlwaysDiffers() {
        var base = sample(reading(0.5f, 500));
        var revised = new EicasSampling.Sample(6, 0, base.readings(), base.decimals(), base.cas());
        var paged = new EicasSampling.Sample(5, 1, base.readings(), base.decimals(), base.cas());
        var alarmed = new EicasSampling.Sample(5, 0, base.readings(), base.decimals(),
                new Cas(true, List.of(new CasMessage("OVERSTRESS", 3, false)), List.of()));
        assertTrue(EicasSampling.differsVisibly(base, revised));
        assertTrue(EicasSampling.differsVisibly(base, paged));
        assertTrue(EicasSampling.differsVisibly(base, alarmed));
    }

    @Test
    void theHeartbeatSendsAnUnchangedSample() {
        var shown = sample(reading(0.5f, 500));
        assertTrue(EicasSampling.due(null, 0, shown, 0));
        assertFalse(EicasSampling.due(shown, 100, shown, 100 + EicasSampling.HEARTBEAT_TICKS - 1));
        assertTrue(EicasSampling.due(shown, 100, shown, 100 + EicasSampling.HEARTBEAT_TICKS));
        assertTrue(EicasSampling.due(shown, 100, sample(reading(0.1f, 100)), 101));
    }

    @Test
    void systemsAlertsBecomeMessagesBySeverity() {
        var evaluation = new SystemAlerts.Evaluation(Map.of(), Map.of(), List.of(
                new SystemAlerts.Alert("a", "Fuel", SystemAlertChannel.LOW_FLUID, 2),
                new SystemAlerts.Alert("b", "", SystemAlertChannel.OVERSTRESS, 3)));
        var messages = EicasSampling.systemMessages(evaluation);
        assertEquals(List.of("OVERSTRESS", "FUEL LOW"), messages.stream().map(CasMessage::text).toList());
        assertTrue(messages.stream().noneMatch(CasMessage::acknowledged));
    }

    @Test
    void gpwsMessagesSortBySeverityAndListPullUpFirst() {
        var messages = EicasSampling.gpwsMessages(Map.of("gpws.terrain", 2, "gpws.pull_up", 2, "gpws.sink_rate", 3,
                "gpws.any", 3));
        assertEquals(List.of("SINK RATE", "PULL UP", "TERRAIN"), messages.stream().map(CasMessage::text).toList());
    }

    @Test
    void withoutAComputerTheCasIsEmptyAndFlagged() {
        assertFalse(Cas.NO_COMPUTER.computer());
        assertTrue(Cas.NO_COMPUTER.systems().isEmpty());
    }

    @Test
    void theCasIsOnlyAskedForWhenAVisibleListNeedsIt() {
        var cas = Widget.of(EicasWidgetType.CAS, 0, 0, 2, 2);
        assertTrue(EicasSampling.showsCas(screen(cas), 4, 4));
        assertFalse(EicasSampling.showsCas(screen(cas), 1, 1));
        assertFalse(EicasSampling.showsCas(screen(Widget.of(EicasWidgetType.BAR, 0, 0)), 4, 4));
        assertFalse(EicasSampling.showsGpws(screen(cas), 4, 4));
    }
}
