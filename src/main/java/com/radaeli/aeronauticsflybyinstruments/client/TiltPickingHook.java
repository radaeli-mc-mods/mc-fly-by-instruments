package com.radaeli.aeronauticsflybyinstruments.client;

/** The mixin's way into the package-private {@link TiltPicking}. */
public final class TiltPickingHook {
    private TiltPickingHook() {}

    public static void afterPick(float partialTick) {
        TiltPicking.refine(partialTick);
    }
}
