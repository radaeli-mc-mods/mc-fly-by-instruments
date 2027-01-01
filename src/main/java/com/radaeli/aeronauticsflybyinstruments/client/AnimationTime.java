package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.ruilib.client.animation.AnimationClock;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;

/** The time block entity renderers animate with. */
final class AnimationTime {
    private AnimationTime() {}

    /**
     * Ticks of the client's own clock in the world, which the server's corrections of the game time do not move. A
     * Ponder scene pauses the game, and that clock with it, so it keeps the time of its own level.
     */
    static double ticks(Level level, float partialTick) {
        return level instanceof ClientLevel ? AnimationClock.ticks() : level.getGameTime() + partialTick;
    }
}
