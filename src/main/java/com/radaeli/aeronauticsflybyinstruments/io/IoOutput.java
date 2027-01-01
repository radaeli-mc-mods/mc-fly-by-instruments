package com.radaeli.aeronauticsflybyinstruments.io;

/**
 * What an I/O Port drives into its host, 0 to 15. Off until the player enables it. A program that claims the output
 * takes over from the value set on screen; when its computer goes away the port holds the safe value until someone
 * commands it again.
 */
public final class IoOutput {
    public enum Source { MANUAL, PROGRAM, SAFE }

    public static final int MAX = 15;
    public static final int MAX_PULSE_TICKS = 1200;

    private boolean enabled;
    private int manual;
    private int safe;
    private Source source = Source.MANUAL;
    private int program;
    private int pulseValue;
    private int pulseTicks;
    /** A level between two steps, reached on average by alternating them; not finite for a plain level. */
    private double average = Double.NaN;
    private double owed;

    public int value() {
        if (!enabled) return 0;
        if (pulseTicks > 0) return pulseValue;
        return switch (source) {
            case MANUAL -> manual;
            case PROGRAM -> program;
            case SAFE -> safe;
        };
    }

    public boolean enabled() { return enabled; }
    public int manual() { return manual; }
    public int safe() { return safe; }
    public Source source() { return source; }

    /** Switching the output off also drops whatever a program or a pulse was doing. */
    public void setEnabled(boolean on) {
        enabled = on;
        if (!on) {
            source = Source.MANUAL;
            pulseTicks = 0;
        }
    }

    public void setManual(int value) {
        manual = clamp(value);
        source = Source.MANUAL;
        pulseTicks = 0;
    }

    /** Changes the screen value without taking the output from who has it. */
    public void storeManual(int value) {
        manual = clamp(value);
    }

    public void setSafe(int value) {
        safe = clamp(value);
    }

    /** A program takes the output; false while the player keeps the output off. */
    public boolean claim(int value) {
        if (!enabled) return false;
        average = Double.NaN;
        program = clamp(value);
        source = Source.PROGRAM;
        pulseTicks = 0;
        return true;
    }

    /**
     * As {@link #claim}, for a level with a fraction: 7.25 is 8 one tick in four and 7 the rest, so a block that
     * reacts slowly sees the average. Redstone alone has sixteen steps, too coarse for an autopilot.
     */
    public boolean claimAverage(double value) {
        if (!enabled || !Double.isFinite(value)) return false;
        double wanted = Math.clamp(value, 0, MAX);
        if (wanted == average && source == Source.PROGRAM) return true;
        if (source != Source.PROGRAM || !Double.isFinite(average) || pulseTicks > 0) {
            claim((int) Math.floor(wanted));
            owed = 0;
        }
        average = wanted;
        return true;
    }

    public boolean pulsing() {
        return pulseTicks > 0;
    }

    /** Full power for {@code ticks}, then back to what was there; false while the output is off. */
    public boolean pulse(int value, int ticks) {
        if (!enabled || ticks <= 0) return false;
        pulseValue = clamp(value);
        pulseTicks = Math.min(ticks, MAX_PULSE_TICKS);
        return true;
    }

    /** The program gives the output back to the screen value. */
    public void release() {
        source = Source.MANUAL;
        pulseTicks = 0;
    }

    /** The computer is gone: a claimed output falls to the safe value instead of the screen value. */
    public void detach() {
        if (source == Source.PROGRAM) source = Source.SAFE;
        pulseTicks = 0;
    }

    /** Counts one game tick of a running pulse, and picks the next step of an average level. */
    public void tick() {
        if (pulseTicks > 0) pulseTicks--;
        if (source != Source.PROGRAM || !Double.isFinite(average)) return;
        owed += average;
        program = clamp((int) Math.floor(owed + 1e-9));
        owed -= program;
    }

    /** Restores saved settings; a program claim does not survive a reload and comes back as the safe value. */
    public void restore(boolean on, int manualValue, int safeValue, Source saved) {
        enabled = on;
        manual = clamp(manualValue);
        safe = clamp(safeValue);
        source = saved == Source.MANUAL ? Source.MANUAL : Source.SAFE;
        pulseTicks = 0;
    }

    private static int clamp(int value) {
        return Math.clamp(value, 0, MAX);
    }
}
