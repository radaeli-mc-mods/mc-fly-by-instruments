package com.radaeli.aeronauticsflybyinstruments.panel;

import java.util.Locale;

/**
 * The altitude alert of one Altimeter Module, a caution-level advisory (not GPWS): the aircraft closes on the
 * altitude the pilot selected, holds it, and is told when it leaves it. Pure state machine; the table feeds it at
 * every sample.
 *
 * <ul>
 *   <li><b>Arming.</b> The alert starts disarmed, so a default bug of 0 on a runway does not light a lamp. It arms
 *       when the selected altitude changes, or when the aircraft is more than {@link #REARM_BLOCKS} from the selected
 *       altitude.</li>
 *   <li><b>Approaching.</b> Armed and within {@link #APPROACH_BLOCKS} of the selected altitude, not yet captured:
 *       {@link Phase#APPROACHING} (the displays blink).</li>
 *   <li><b>Capture.</b> Within {@link #CAPTURE_BLOCKS}: captured, the alert goes quiet.</li>
 *   <li><b>Deviation.</b> Captured and then more than {@link #CAPTURE_BLOCKS} away: {@link Phase#DEVIATION}, steady.
 *       Beyond {@link #REARM_BLOCKS} the capture is forgotten (the pilot left on purpose): disarmed, then armed
 *       again by the distance, so the next arrival blinks and captures once more.</li>
 *   <li>Off when the alert is disabled or there is no altitude. A missing altitude keeps the state, so a moment
 *       without data does not forget a capture.</li>
 * </ul>
 */
public final class AltitudeAlert {
    /** Distance from the selected altitude at which the alert starts to blink, in blocks. */
    public static final double APPROACH_BLOCKS = 20;
    /** Distance at which the altitude counts as captured, and past which a captured altitude is a deviation. */
    public static final double CAPTURE_BLOCKS = 10;
    /** Distance past which the aircraft has left the altitude for good: the alert re-arms. */
    public static final double REARM_BLOCKS = 60;

    /** The state the displays and lamps follow. Declaration order is the wire order: never reorder. */
    public enum Phase {
        OFF, APPROACHING, DEVIATION;

        public String id() { return name().toLowerCase(Locale.ROOT); }

        /** Severity on the panel's {@code alt_alert} channel: 0 off, 1 advisory (blinking), 2 caution (steady). */
        public int severity() { return ordinal(); }

        public static Phase of(int ordinal) {
            return ordinal >= 0 && ordinal < values().length ? values()[ordinal] : OFF;
        }
    }

    private boolean armed;
    private boolean captured;
    private boolean hasSelected;
    private int selected;

    /**
     * Advances the alert.
     *
     * @param enabled  whether the module's alert is switched on
     * @param altitude the aircraft's altitude, NaN without one, in the same reference as {@code selected}
     * @param selected the altitude bug
     */
    public Phase update(boolean enabled, double altitude, int selected) {
        if (hasSelected && this.selected != selected) {
            // A new bug is a new target: the next approach blinks again, whatever happened to the old one.
            armed = true;
            captured = false;
        }
        this.selected = selected;
        hasSelected = true;
        if (!enabled || !Double.isFinite(altitude)) return Phase.OFF;

        double distance = Math.abs(altitude - selected);
        if (distance > REARM_BLOCKS) {
            armed = true;
            captured = false;
            return Phase.OFF;
        }
        if (!armed) return Phase.OFF;
        if (captured) return distance > CAPTURE_BLOCKS ? Phase.DEVIATION : Phase.OFF;
        if (distance <= CAPTURE_BLOCKS) {
            captured = true;
            return Phase.OFF;
        }
        return distance <= APPROACH_BLOCKS ? Phase.APPROACHING : Phase.OFF;
    }

    /** Forgets everything (the module was removed, or the alert is being tested from scratch). */
    public void reset() {
        armed = false;
        captured = false;
        hasSelected = false;
    }

    public boolean captured() { return captured; }
}
