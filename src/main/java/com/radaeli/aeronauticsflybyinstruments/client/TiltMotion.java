package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.block.ModularTableBaseBlock;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelTilt;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelTiltFrame;
import com.radaeli.ruilib.client.animation.AnimatedValue;
import com.radaeli.ruilib.client.animation.AnimationClock;
import net.minecraft.client.multiplayer.ClientLevel;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The tilt each table is drawn and aimed at with. The server only says the tilt a panel was set to; this client turns
 * the panel there from where it draws it. A table first seen, or back in view, is already at its tilt. Render thread
 * only.
 */
final class TiltMotion {
    private TiltMotion() {}

    private static final class Shown {
        final AnimatedValue x = new AnimatedValue(PanelTilt.ANIMATION_TICKS);
        final AnimatedValue y = new AnimatedValue(PanelTilt.ANIMATION_TICKS);
    }

    private static final Map<ModularTableBlockEntity, Shown> SHOWN = new WeakHashMap<>();
    /** A change of tilt, the same for every table of the panel: the server tick it was made at and the tilt set. */
    private record Change(long at, PanelTilt tilt) {}

    /**
     * When this client saw the first table of each recent change: the tables of a panel turn as one even when their
     * data arrives in different frames.
     */
    private static final Map<Change, Double> STARTS = new HashMap<>();

    /** The frame to draw {@code table} in now. */
    static PanelTiltFrame frame(ModularTableBlockEntity table) {
        var state = table.tiltState();
        var facing = table.getBlockState().getValue(ModularTableBaseBlock.FACING);
        // A Ponder scene pauses the animation clock and turns its panels step by step.
        if (!(table.getLevel() instanceof ClientLevel)) return state.target(facing, table.getBlockPos());
        double now = AnimationClock.ticks();
        var shown = follow(table, now);
        return state.frame(facing, table.getBlockPos(), shown.x.at(now), shown.y.at(now));
    }

    /** Keeps track of a table drawn at rest, so that it turns from there when it is tilted. */
    static void watch(ModularTableBlockEntity table) {
        if (table.getLevel() instanceof ClientLevel) follow(table, AnimationClock.ticks());
    }

    private static Shown follow(ModularTableBlockEntity table, double now) {
        var tilt = table.tiltState().tilt();
        var shown = SHOWN.computeIfAbsent(table, ignored -> new Shown());
        double start = now;
        if (tilt.x() != shown.x.target() || tilt.y() != shown.y.target()) {
            STARTS.values().removeIf(started -> now - started > PanelTilt.ANIMATION_TICKS);
            start = STARTS.computeIfAbsent(new Change(table.tiltState().changedAt(), tilt), ignored -> now);
        }
        shown.x.follow(tilt.x(), start, now);
        shown.y.follow(tilt.y(), start, now);
        return shown;
    }
}
