package com.radaeli.aeronauticsflybyinstruments.panel;

import java.util.HashMap;
import java.util.Map;

/**
 * Keeps a silenced panel silent while alerts come and go. Manoeuvring makes the same alerts start, end and start again,
 * and a second alert often joins the first, so a silence that ended on anything new never lasted. It ends when:
 *
 * <ul>
 *   <li>no alert has sounded for {@link #CALM_TICKS};</li>
 *   <li>a GPWS alert gets louder than every GPWS alert heard lately (a warning after only cautions);</li>
 *   <li>a new or louder Systems alert shows up.</li>
 * </ul>
 * PULL UP stays a spoken callout through a silence whatever happens here (see the callout engine).
 */
public final class PanelSilence {
    /** How long an alert is remembered after it was last active, and how long calm ends a silence. */
    public static final int CALM_TICKS = 200;

    private record Heard(String key, int severity) {
        boolean gpws() {
            return key.substring(key.indexOf('|') + 1).startsWith("gpws.");
        }
    }

    private final Map<Heard, Long> recent = new HashMap<>();

    /**
     * Takes the alerts the panel's buzzers and voice follow now ({@code module|channel} to severity) and answers
     * whether a silenced panel should sound again. Call it on every sample, silenced or not.
     */
    public boolean update(Map<String, Integer> active, boolean muted, long now) {
        recent.values().removeIf(seen -> now - seen >= CALM_TICKS);
        boolean release = muted && released(active);
        active.forEach((key, severity) -> recent.put(new Heard(key, severity), now));
        return release;
    }

    private boolean released(Map<String, Integer> active) {
        if (active.isEmpty()) return recent.isEmpty();
        int loudestGpws = recent.keySet().stream().filter(Heard::gpws).mapToInt(Heard::severity).max().orElse(0);
        return active.entrySet().stream().anyMatch(alert -> new Heard(alert.getKey(), alert.getValue()).gpws()
                ? alert.getValue() > loudestGpws
                : recent.keySet().stream().noneMatch(heard -> heard.key().equals(alert.getKey())
                        && heard.severity() >= alert.getValue()));
    }
}
