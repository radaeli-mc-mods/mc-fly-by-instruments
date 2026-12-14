package com.radaeli.aeronauticsflybyinstruments.panel;

import com.radaeli.aeronauticsflybyinstruments.block.ModularTableBaseBlock;
import com.radaeli.aeronauticsflybyinstruments.block.TableHolderBlock;
import com.radaeli.aeronauticsflybyinstruments.config.ModConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;

import java.util.LinkedHashSet;
import java.util.List;

/**
 * The server side of the ball-joint tilt: applies a tilt the disc or a computer asked for to every table of the
 * panel, and keeps it honest afterwards. The panel's leader watches it: after a change of tables or holders (or members
 * that disagree) the whole panel takes the tilt it had again when that still fits; a change that no longer fits, a
 * block placed in the way or a lowered limit level the panel (animated); once it is back at rest the
 * tables and holders leave the tilted state and are drawn by their block models again.
 */
public final class PanelTiltControl {
    private PanelTiltControl() {}

    /** Ticks between two clearance checks of a tilted panel. */
    static final int CHECK_INTERVAL = 20;

    public static int limit() {
        return PanelTilt.limit(ModConfig.TABLE_TILT_MAX_DEGREES.get());
    }

    /** Applies {@code target} to the whole panel when it fits; the outcome says why not otherwise. */
    public static PanelTiltCheck.Outcome request(ServerLevel level, TablePanel panel, PanelTilt target) {
        var outcome = PanelTiltCheck.check(level, panel, target, limit());
        if (outcome.ok() && !target.equals(panel.leader().tiltState().tilt())) apply(level, panel, target);
        return outcome;
    }

    static void apply(ServerLevel level, TablePanel panel, PanelTilt target) {
        long now = level.getGameTime();
        var holders = PanelTiltCheck.holders(level, panel);
        long signature = PanelTiltCheck.signature(level, panel);
        if (!target.isZero()) setTilted(level, panel, true);
        for (var member : panel.members()) member.applyTilt(target, now, signature, holders);
    }

    /** Levels the panel, each member animating about the holders it was tilted on. */
    static void levelOut(ServerLevel level, TablePanel panel) {
        long now = level.getGameTime();
        for (var member : panel.members()) {
            var state = member.tiltState();
            member.applyTilt(PanelTilt.ZERO, now, state.signature(), state.holders(member.getBlockPos()));
        }
    }

    /** Run by every table each server tick; only the panel's leader acts. */
    static void tick(ServerLevel level, ModularTableBlockEntity table, TablePanel panel, long now) {
        if (table != panel.leader()) return;
        PanelTilt shared = null;
        boolean tilted = false, disagree = false, drawnTilted = false, settled = true;
        for (var member : panel.members()) {
            var state = member.tiltState();
            if (!state.tilt().isZero()) tilted = true;
            if (shared == null) shared = state.tilt();
            else if (!shared.equals(state.tilt())) disagree = true;
            if (member.getBlockState().getValue(ModularTableBaseBlock.TILTED)) drawnTilted = true;
            if (now - state.changedAt() < PanelTilt.ANIMATION_TICKS) settled = false;
        }
        if (!tilted) {
            if (drawnTilted && settled) setTilted(level, panel, false);
            return;
        }
        long signature = PanelTiltCheck.signature(level, panel);
        boolean changed = disagree;
        for (var member : panel.members()) changed |= member.tiltState().signature() != signature;
        if (!changed && Math.floorMod(now + table.getBlockPos().hashCode(), CHECK_INTERVAL) == 0) {
            changed = !PanelTiltCheck.check(level, panel, shared, limit()).ok();
        }
        if (!changed) return;
        // The panel changed (a table or holder added or removed, panels joined): the whole panel takes the tilt it
        // had when that still fits, the new tables turning up from rest; otherwise it levels.
        var kept = kept(panel);
        if (PanelTiltCheck.check(level, panel, kept, limit()).ok()) apply(level, panel, kept);
        else levelOut(level, panel);
    }

    /** The tilt a changed panel keeps: the leader's when it is tilted, else the first tilted member's. */
    static PanelTilt kept(TablePanel panel) {
        var leader = panel.leader().tiltState().tilt();
        if (!leader.isZero()) return leader;
        for (var member : panel.members()) {
            var tilt = member.tiltState().tilt();
            if (!tilt.isZero()) return tilt;
        }
        return PanelTilt.ZERO;
    }

    /** Puts the panel's tables and holders in or out of the tilted state (block models off or on). */
    static void setTilted(ServerLevel level, TablePanel panel, boolean tilted) {
        var holders = new LinkedHashSet<BlockPos>(PanelTiltCheck.holders(level, panel));
        for (var member : panel.members()) {
            var state = member.getBlockState();
            if (state.getValue(ModularTableBaseBlock.TILTED) != tilted) {
                level.setBlock(member.getBlockPos(), state.setValue(ModularTableBaseBlock.TILTED, tilted), Block.UPDATE_ALL);
            }
            holders.addAll(member.tiltState().holders(member.getBlockPos()));
        }
        for (BlockPos holder : holders) {
            var state = level.getBlockState(holder);
            if (state.getBlock() instanceof TableHolderBlock && state.getValue(TableHolderBlock.TILTED) != tilted) {
                level.setBlock(holder, state.setValue(TableHolderBlock.TILTED, tilted), Block.UPDATE_ALL);
            }
        }
    }

    /** The holders a panel hangs on, for callers outside the package. */
    public static List<BlockPos> holders(ServerLevel level, TablePanel panel) {
        return PanelTiltCheck.holders(level, panel);
    }
}
