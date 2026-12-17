package com.radaeli.aeronauticsflybyinstruments.systems.eicas;

import com.radaeli.aeronauticsflybyinstruments.systems.GaugeModuleLogic;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemAlertChannel;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemAlerts;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Auto-page (docs/eicas-plan.md §5.2): which page a screen goes to when a new systems alert appears. Pure; the table
 * keeps the ids it has seen and applies the page.
 */
public final class EicasAutoPage {
    private EicasAutoPage() {}

    /**
     * The alerts that turned active since {@code seen}, most urgent first (the order of the list) and not
     * acknowledged. Without a previous look ({@code seen == null}) nothing is new: a screen that starts watching, or
     * turns auto-page on, does not jump for what was already there.
     */
    public static List<SystemAlerts.Alert> appeared(Set<String> seen, List<SystemAlerts.Alert> alerts,
                                                    Predicate<String> acknowledged) {
        List<SystemAlerts.Alert> result = new ArrayList<>();
        if (seen == null) return result;
        for (var alert : alerts) {
            if (!seen.contains(alert.id()) && !acknowledged.test(alert.id())) result.add(alert);
        }
        return result;
    }

    /** The source keys a widget may use to show the alert: {@code probe:<label>}, or the Stressometers in overstress. */
    public static List<String> keys(SystemAlerts.Alert alert, List<SystemSource> sources) {
        List<String> keys = new ArrayList<>();
        if (alert.channel() != SystemAlertChannel.OVERSTRESS) {
            if (!alert.label().isEmpty()) keys.add(GaugeModuleLogic.PROBE + alert.label());
            return keys;
        }
        for (var source : sources) {
            if (SystemSource.STRESS.equals(source.kind()) && source.ok() && source.severity() > 0) {
                keys.add(GaugeModuleLogic.key(source));
            }
        }
        return keys;
    }

    /**
     * The page for an alert: the lowest page with a widget that reads one of its sources, else the lowest with a CAS
     * list; -1 when there is none. Hidden widgets do not count.
     */
    public static int pageFor(EicasScreenData data, List<String> keys) {
        for (int page = 0; page < data.pages().size(); page++) {
            for (var widget : data.pages().get(page).widgets()) {
                if (widget.hidden()) continue;
                for (String source : widget.sources()) {
                    for (String key : keys) if (source.equalsIgnoreCase(key)) return page;
                }
            }
        }
        for (int page = 0; page < data.pages().size(); page++) {
            for (var widget : data.pages().get(page).widgets()) {
                if (!widget.hidden() && widget.kind() == EicasWidgetType.CAS) return page;
            }
        }
        return -1;
    }

    /**
     * The page the screen goes to for the new alerts (the first that has a page), or -1 to stay; also -1 when it is
     * already there.
     */
    public static int target(EicasScreenData data, List<SystemAlerts.Alert> appeared, List<SystemSource> sources) {
        if (!data.autoPage()) return -1;
        for (var alert : appeared) {
            int page = pageFor(data, keys(alert, sources));
            if (page >= 0) return page == data.activePage() ? -1 : page;
        }
        return -1;
    }
}
