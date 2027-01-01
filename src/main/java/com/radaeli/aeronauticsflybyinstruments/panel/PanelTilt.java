package com.radaeli.aeronauticsflybyinstruments.panel;

/**
 * The tilt a panel on Table Holders is set to: a vector on the tilt disc, in degrees, the way the face of the panel
 * turns for someone facing it. {@code x} leans the face to the right, {@code y} upwards (towards the sky on a wall,
 * north on a floor or ceiling panel); the length is the tilt angle. Set values
 * are whole multiples of {@link #STEP}; the animated value in between is not, so the geometry takes doubles.
 */
public record PanelTilt(int x, int y) {
    public static final PanelTilt ZERO = new PanelTilt(0, 0);
    /** Degrees between two settings of the disc. */
    public static final int STEP = 5;
    /** The hard ceiling of {@code tableTiltMaxDegrees}. */
    public static final int CEILING = 75;

    public boolean isZero() { return x == 0 && y == 0; }

    public double angle() { return Math.hypot(x, y); }

    /** On the step grid and within {@code max} degrees. */
    public boolean valid(int max) {
        return x % STEP == 0 && y % STEP == 0 && angle() <= max + 1e-9;
    }

    /** The configured limit, floored to the step grid and kept within 0..{@link #CEILING}. */
    public static int limit(int configured) {
        return Math.clamp(configured, 0, CEILING) / STEP * STEP;
    }

    /**
     * The setting nearest to a free point of the disc: rounded to the step grid, then pulled in along the grid while it
     * lies outside {@code max}.
     */
    public static PanelTilt snap(double x, double y, int max) {
        double length = Math.hypot(x, y);
        if (length > max && length > 0) {
            x *= max / length;
            y *= max / length;
        }
        int sx = (int) Math.round(x / STEP) * STEP, sy = (int) Math.round(y / STEP) * STEP;
        while (Math.hypot(sx, sy) > max + 1e-9) {
            if (Math.abs(sx) >= Math.abs(sy)) sx -= Integer.signum(sx) * STEP;
            else sy -= Integer.signum(sy) * STEP;
        }
        return new PanelTilt(sx, sy);
    }

    /** Ticks a change of tilt takes to play out. */
    public static final int ANIMATION_TICKS = 10;
    /**
     * Ticks a panel levelled out stays in the tilted state, drawn by its renderer: enough for every client to play the
     * change to its end, also one that got it late or draws few frames.
     */
    public static final int SETTLE_TICKS = 30;
}
