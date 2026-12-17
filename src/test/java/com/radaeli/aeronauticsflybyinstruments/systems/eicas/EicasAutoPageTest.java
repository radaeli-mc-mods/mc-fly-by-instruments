package com.radaeli.aeronauticsflybyinstruments.systems.eicas;

import com.radaeli.aeronauticsflybyinstruments.systems.KineticGaugeEndpoint;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemAlertChannel;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemAlerts;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemSource;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData.Page;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData.Widget;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Auto-page: only on the transition to a new alert, to the lowest page that shows its source, else a CAS. */
class EicasAutoPageTest {
    private static final SystemAlerts.Alert FUEL = new SystemAlerts.Alert("probe:Fuel", "Fuel",
            SystemAlertChannel.LOW_FLUID, 2);
    private static final SystemAlerts.Alert OVERSTRESS = new SystemAlerts.Alert("overstress", "",
            SystemAlertChannel.OVERSTRESS, 3);

    private static Widget bar(String key) {
        return Widget.of(EicasWidgetType.BAR, 0, 0).withSources(List.of(key));
    }

    private static Widget cas() { return Widget.of(EicasWidgetType.CAS, 0, 0); }

    private static EicasScreenData screen(boolean auto, Page... pages) {
        return new EicasScreenData(1, 1, List.of(pages), 0, auto, EicasScreenData.DisplayMode.AUTO);
    }

    @Test
    void onlyAlertsNewSinceTheLastLookAreNew() {
        assertEquals(List.of(), EicasAutoPage.appeared(null, List.of(FUEL), id -> false), "first look: nothing is new");
        assertEquals(List.of(FUEL), EicasAutoPage.appeared(Set.of(), List.of(FUEL), id -> false));
        assertEquals(List.of(), EicasAutoPage.appeared(Set.of("probe:Fuel"), List.of(FUEL), id -> false),
                "a standing alert is not a transition");
        assertEquals(List.of(OVERSTRESS), EicasAutoPage.appeared(Set.of("probe:Fuel"), List.of(OVERSTRESS, FUEL),
                id -> false));
    }

    @Test
    void anAlertAcknowledgedBeforeTheLookIsNotNew() {
        assertEquals(List.of(), EicasAutoPage.appeared(Set.of(), List.of(FUEL), "probe:Fuel"::equals));
    }

    @Test
    void goesToTheLowestPageThatShowsTheSource() {
        var data = screen(true, new Page("A", List.of(bar("probe:Oil"))), new Page("B", List.of(bar("probe:fuel"))),
                new Page("C", List.of(bar("probe:Fuel"))));
        assertEquals(1, EicasAutoPage.target(data, List.of(FUEL), List.of()), "case does not matter");
    }

    @Test
    void fallsBackToTheFirstPageWithACasList() {
        var data = screen(true, new Page("A", List.of(bar("probe:Oil"))), new Page("B", List.of(cas())),
                new Page("C", List.of(cas())));
        assertEquals(1, EicasAutoPage.target(data, List.of(FUEL), List.of()));
    }

    @Test
    void staysWhenNothingShowsTheAlertOrItIsAlreadyThere() {
        var none = screen(true, new Page("A", List.of(bar("probe:Oil"))));
        assertEquals(-1, EicasAutoPage.target(none, List.of(FUEL), List.of()));
        var here = screen(true, new Page("A", List.of(bar("probe:Fuel"))), new Page("B", List.of(cas())));
        assertEquals(-1, EicasAutoPage.target(here, List.of(FUEL), List.of()), "already on page A");
    }

    @Test
    void doesNothingWithAutoPageOff() {
        var data = screen(false, new Page("A", List.of()), new Page("B", List.of(bar("probe:Fuel"))));
        assertEquals(-1, EicasAutoPage.target(data, List.of(FUEL), List.of()));
    }

    @Test
    void aHiddenWidgetDoesNotCount() {
        var data = screen(true, new Page("A", List.of(bar("probe:Fuel").withHidden(true))),
                new Page("B", List.of(bar("probe:Fuel"))));
        assertEquals(1, EicasAutoPage.target(data, List.of(FUEL), List.of()));
    }

    @Test
    void overstressFollowsTheStressometerThatIsOver() {
        var calm = SystemSource.stress("", 1, 0, 0, new KineticGaugeEndpoint.Stress(10, 100, false));
        var over = SystemSource.stress("", 2, 0, 0, new KineticGaugeEndpoint.Stress(150, 100, true));
        var data = screen(true, new Page("A", List.of(bar("stress:1,0,0"))), new Page("B", List.of(bar("stress:2,0,0"))));
        assertEquals(List.of("stress:2,0,0"), EicasAutoPage.keys(OVERSTRESS, List.of(calm, over)));
        assertEquals(1, EicasAutoPage.target(data, List.of(OVERSTRESS), List.of(calm, over)));
    }

    @Test
    void theMostUrgentAlertWithAPageDecides() {
        var data = screen(true, new Page("A", List.of()), new Page("B", List.of(bar("probe:Fuel"))));
        assertEquals(1, EicasAutoPage.target(data, List.of(OVERSTRESS, FUEL), List.of()),
                "overstress has no page here, the next alert has");
    }
}
