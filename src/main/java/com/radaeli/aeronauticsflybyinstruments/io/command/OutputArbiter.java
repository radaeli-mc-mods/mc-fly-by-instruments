package com.radaeli.aeronauticsflybyinstruments.io.command;

import javax.annotation.Nullable;

/**
 * Who has one output, and until when. A flow or an autopilot renews its command every tick and loses the output
 * {@link #LEASE_TICKS} after it stops: a broken manager, a cut cable and an unloaded chunk all end the same way. Pure.
 */
public final class OutputArbiter {
    public static final long LEASE_TICKS = 10;

    /** A refused request this recent takes over when the output is let go, without passing through the safe value. */
    private static final long WAITING_TICKS = 2;

    /** A command someone else kept giving while the output was taken. */
    public record Waiting(CommandOwner owner, Object value, long at) {
    }

    @Nullable private CommandOwner owner;
    private long renewedAt;
    @Nullable private Waiting waiting;

    @Nullable
    public CommandOwner owner() {
        return owner;
    }

    /** Takes or renews the output; false when its owner does not give way. */
    public boolean claim(CommandOwner who, Object value, long now) {
        if (owner != null && !who.takesFrom(owner)) {
            if (who.kind().leased()) waiting = new Waiting(who, value, now);
            return false;
        }
        owner = who;
        renewedAt = now;
        if (waiting != null && waiting.owner().same(who)) waiting = null;
        return true;
    }

    /** Lets the output go if {@code who} has it. */
    public boolean release(CommandOwner who) {
        if (waiting != null && waiting.owner().same(who)) waiting = null;
        if (owner == null || !owner.same(who)) return false;
        owner = null;
        return true;
    }

    /** True once, when the lease of the owner has run out. */
    public boolean expire(long now) {
        if (owner == null || !owner.kind().leased() || now - renewedAt < LEASE_TICKS) return false;
        owner = null;
        return true;
    }

    /** The command that was waiting for the output just let go, if it is still being given. */
    @Nullable
    public Waiting next(long now) {
        Waiting next = waiting;
        waiting = null;
        return owner == null && next != null && now - next.at() <= WAITING_TICKS ? next : null;
    }

    public void clear() {
        owner = null;
        waiting = null;
    }
}
