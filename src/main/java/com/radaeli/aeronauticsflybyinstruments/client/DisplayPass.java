package com.radaeli.aeronauticsflybyinstruments.client;

import java.util.Locale;
import java.util.Optional;

/**
 * Which pass the instrument displays draw in ({@link DisplayRenderTypes}), and how bright the unlit ones are. Pure
 * state and arithmetic, so the rules are testable without a game.
 *
 * <p>Under a shader pack the flat {@code position_color} pass goes to the pack's {@code gbuffers_basic}, which lights
 * it like terrain: the sun washes it out by day and coloured block light (Complementary's ACT) tints it. The beacon
 * pass is unlit in every tested pack and keeps the contrast, since the pack's own glow curve turns the layout colour
 * into a linear one; so {@link Mode#AUTO} uses it under a pack and flat without one. Calibrated in Complementary with
 * ACT: brightness 0.75 by day reads without bloom on the light marks, 0.6 suits dusk and night; the brightness
 * follows the sky light between the two ({@link #daylight(float)}). The lightning
 * pass, plain colour in Complementary, stays for mapping other packs: it washes out, and no gamma brings the
 * contrast back without darkening the display.
 *
 * <p>The mode, brightness and gamma are set by the calibration screen ({@link DisplayCalibrationScreen}) and the
 * {@code /fbi_display} debug commands; they are not saved.
 */
final class DisplayPass {
    /** A pass the displays can draw in. */
    enum Pass { FLAT, LIGHTNING, BEACON }

    enum Mode {
        /** Beacon under a shader pack, flat otherwise. */
        AUTO,
        FLAT,
        LIGHTNING,
        BEACON;

        String id() { return name().toLowerCase(Locale.ROOT); }

        static Optional<Mode> byId(String id) {
            for (Mode mode : values()) if (mode.id().equals(id)) return Optional.of(mode);
            return Optional.empty();
        }
    }

    static final float MIN_BRIGHTNESS = 0.05f, MAX_BRIGHTNESS = 2.0f;
    static final float DEFAULT_DAY_BRIGHTNESS = 0.75f, DEFAULT_NIGHT_BRIGHTNESS = 0.6f;
    /**
     * Exponent on each 0..1 channel before the brightness. Packs read gbuffer colour as linear and tonemap it, which
     * lifts the mid tones of a colour sent as is; about 2.2 turns the layout's (sRGB) colours into linear ones.
     */
    static final float MIN_GAMMA = 0.5f, MAX_GAMMA = 3.0f, DEFAULT_GAMMA = 1.0f;
    /** Brightness step the curve is rebuilt at as the sky light changes. */
    private static final float CURVE_STEP = 0.005f;

    private static Mode mode = Mode.AUTO;
    private static float dayBrightness = DEFAULT_DAY_BRIGHTNESS;
    private static float nightBrightness = DEFAULT_NIGHT_BRIGHTNESS;
    private static float gamma = DEFAULT_GAMMA;
    /** The last curve built, with the brightness and gamma it was built for. */
    private static int[] curve;
    private static float curveBrightness = Float.NaN, curveGamma = Float.NaN;

    private DisplayPass() {}

    static Mode mode() { return mode; }

    static void setMode(Mode value) { mode = value == null ? Mode.AUTO : value; }

    static float dayBrightness() { return dayBrightness; }

    static float nightBrightness() { return nightBrightness; }

    /** Sets the full daylight brightness of the unlit passes, clamped to its range; returns the value kept. */
    static float setDayBrightness(float value) {
        dayBrightness = clampBrightness(value, DEFAULT_DAY_BRIGHTNESS);
        return dayBrightness;
    }

    /** Sets the night brightness of the unlit passes, clamped to its range; returns the value kept. */
    static float setNightBrightness(float value) {
        nightBrightness = clampBrightness(value, DEFAULT_NIGHT_BRIGHTNESS);
        return nightBrightness;
    }

    static float gamma() { return gamma; }

    /** Sets the gamma of the unlit passes, clamped to its range; returns the value kept. */
    static float setGamma(float value) {
        gamma = Float.isNaN(value) ? DEFAULT_GAMMA : Math.max(MIN_GAMMA, Math.min(MAX_GAMMA, value));
        return gamma;
    }

    /** Back to the calibrated defaults. */
    static void reset() {
        mode = Mode.AUTO;
        dayBrightness = DEFAULT_DAY_BRIGHTNESS;
        nightBrightness = DEFAULT_NIGHT_BRIGHTNESS;
        gamma = DEFAULT_GAMMA;
    }

    static float clampBrightness(float value, float fallback) {
        if (Float.isNaN(value)) return fallback;
        return Math.max(MIN_BRIGHTNESS, Math.min(MAX_BRIGHTNESS, value));
    }

    /**
     * Daylight 0 (night) to 1 (day) from the client sky darkness ({@code ClientLevel.getSkyDarken}), which runs
     * from 0.2 at night to 1 at noon, and drops with rain and thunder. Dimensions with a fixed time keep theirs.
     */
    static float daylight(float skyDarken) {
        if (Float.isNaN(skyDarken)) return 1;
        return Math.max(0, Math.min(1, (skyDarken - 0.2f) / 0.8f));
    }

    /** The brightness between night and day for a daylight 0..1. */
    static float brightnessAt(float day, float night, float daylight) {
        float t = Math.max(0, Math.min(1, daylight));
        return night + (day - night) * t;
    }

    /** The brightness now, for a daylight 0..1. */
    static float brightness(float daylight) {
        return brightnessAt(dayBrightness, nightBrightness, daylight);
    }

    /**
     * The channel curve of the unlit passes for a daylight 0..1, or null when it leaves colours as they are. Rebuilt
     * only when the brightness moves a step or the gamma changes.
     */
    static int[] curve(float daylight) {
        float brightness = Math.round(brightness(daylight) / CURVE_STEP) * CURVE_STEP;
        if (brightness == 1 && gamma == 1) return null;
        if (brightness != curveBrightness || gamma != curveGamma) {
            curve = curve(brightness, gamma);
            curveBrightness = brightness;
            curveGamma = gamma;
        }
        return curve;
    }

    /** The pass for a mode, whether a shader pack is in use and whether the player is in the End (kept for mapping). */
    static Pass resolve(Mode mode, boolean packInUse, boolean end) {
        return switch (mode == null ? Mode.AUTO : mode) {
            case AUTO -> packInUse ? Pass.BEACON : Pass.FLAT;
            case FLAT -> Pass.FLAT;
            case LIGHTNING -> Pass.LIGHTNING;
            case BEACON -> Pass.BEACON;
        };
    }

    /** One 0..255 colour channel scaled by a brightness, rounded and clamped. */
    static int scale(int channel, float brightness) {
        return scale(channel, brightness, 1);
    }

    /** One 0..255 colour channel raised to a gamma, then scaled by a brightness, rounded and clamped. */
    static int scale(int channel, float brightness, float gamma) {
        double value = Math.pow(Math.max(0, Math.min(255, channel)) / 255.0, gamma) * 255 * brightness;
        return (int) Math.max(0, Math.min(255, Math.round(value)));
    }

    /** {@link #scale(int, float, float)} for every channel value, as a lookup table. */
    static int[] curve(float brightness, float gamma) {
        int[] table = new int[256];
        for (int i = 0; i < 256; i++) table[i] = scale(i, brightness, gamma);
        return table;
    }
}
