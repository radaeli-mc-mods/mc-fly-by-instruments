package com.radaeli.aeronauticsflybyinstruments.sound;

import java.util.Set;

/**
 * What the speaking Aural Warning Module lets the engine say: the altitude marks it calls, the minimums in blocks
 * above ground ({@code 0} turns minimums off) and the alert groups it speaks.
 */
public record CalloutSettings(Set<Integer> marks, int minimums, boolean gpws, boolean bankAngle, boolean systemsChime) {
    public static final Set<Integer> DEFAULT_MARKS = Set.of(50, 40, 30, 20, 10);
    public static final CalloutSettings DEFAULTS = new CalloutSettings(DEFAULT_MARKS, 0, true, true, true);

    public CalloutSettings {
        marks = marks == null ? Set.of() : Set.copyOf(marks);
        minimums = Math.max(0, minimums);
    }
}
