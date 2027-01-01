package com.radaeli.aeronauticsflybyinstruments.gametest;

import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * {@code runAfterDelay} that can be called from inside another one. The game walks its map of delayed steps while it
 * runs them, so a step that adds the next one to it now and then breaks the whole run; this adds it after the tick.
 */
final class Later {
    private static final List<Runnable> WAITING = new ArrayList<>();

    static {
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> {
            List<Runnable> now = List.copyOf(WAITING);
            WAITING.clear();
            now.forEach(Runnable::run);
        });
    }

    private Later() {
    }

    static void run(GameTestHelper h, long ticks, Runnable step) {
        WAITING.add(() -> h.runAfterDelay(ticks, step));
    }
}
