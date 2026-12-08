package com.radaeli.aeronauticsflybyinstruments.client;

/**
 * The picker's turntable: it turns slowly by itself, a drag in the viewport takes over (and the turntable waits a
 * moment before it resumes). Yaw wraps around; pitch is kept within a comfortable range so the model is never seen
 * from underneath or from straight above. Clock-free: the caller passes the seconds since the last frame.
 */
final class ModuleVariantCamera {
    static final float MIN_PITCH = 8, MAX_PITCH = 80, DEFAULT_PITCH = 32, DEFAULT_YAW = 28;
    /** Degrees per second of the automatic turntable, and how long after a drag it stays still. */
    static final float TURNTABLE_SPEED = 14, IDLE_SECONDS = 2.5f;
    /** Degrees of rotation per pixel dragged. */
    static final float DRAG_DEGREES_PER_PIXEL = 0.8f;

    private float yaw = DEFAULT_YAW;
    private float pitch = DEFAULT_PITCH;
    private float sinceDrag = IDLE_SECONDS;

    float yaw() { return yaw; }
    float pitch() { return pitch; }

    /** Moves the turntable on, unless the player dragged less than {@link #IDLE_SECONDS} ago. */
    void advance(float seconds) {
        if (seconds <= 0) return;
        sinceDrag = Math.min(IDLE_SECONDS, sinceDrag + seconds);
        if (sinceDrag >= IDLE_SECONDS) yaw = wrap(yaw + TURNTABLE_SPEED * seconds);
    }

    /** A drag of the mouse by {@code dx}, {@code dy} pixels: right turns the model right, down tips its top forward. */
    void drag(double dx, double dy) {
        yaw = wrap(yaw + (float) dx * DRAG_DEGREES_PER_PIXEL);
        pitch = clampPitch(pitch + (float) dy * DRAG_DEGREES_PER_PIXEL);
        sinceDrag = 0;
    }

    /** Back to the opening angle, with the turntable running. */
    void reset() {
        yaw = DEFAULT_YAW;
        pitch = DEFAULT_PITCH;
        sinceDrag = IDLE_SECONDS;
    }

    boolean turning() { return sinceDrag >= IDLE_SECONDS; }

    static float clampPitch(float pitch) { return Math.clamp(pitch, MIN_PITCH, MAX_PITCH); }

    /** Degrees in [0, 360). */
    static float wrap(float degrees) {
        float wrapped = degrees % 360;
        return wrapped < 0 ? wrapped + 360 : wrapped;
    }
}
