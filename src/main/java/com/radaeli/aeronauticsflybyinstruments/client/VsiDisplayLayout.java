package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.client.AltimeterDisplayLayout.Dial;
import com.radaeli.aeronauticsflybyinstruments.client.AltimeterDisplayLayout.Scaled;
import com.radaeli.aeronauticsflybyinstruments.client.AttitudeDisplayLayout.Canvas;
import com.radaeli.aeronauticsflybyinstruments.client.AttitudeDisplayLayout.Clip;

/**
 * Screen of the Vertical Speed Indicator 1x1, on the Altimeter Module's dial ({@link AltimeterDisplayLayout.Dial}):
 * proposal A "Vidro do Attitude" of {@code blockbench/altimeter-module-1x1/proposals/studio.html}.
 *
 * <p>The classic VSI face: zero at nine o'clock, climb clockwise over the top, descent counter-clockwise under it, on
 * a non-linear scale that opens up near zero (0, 1, 2, 5, 10 and 20 blocks per second; 165 degrees at full scale
 * each way, pegged beyond). Figures at the majors in the chosen unit: 2 5 10 20 in b/s, 1.2 3 6 12 with "x100" in
 * b/min (blocks per minute, hundreds). UP and DN inside the scale, the unit beside the hub, a single full-scale
 * figure between the pegs; the brass needle from the centre.
 * No data: a red INOP flag and no needle.
 *
 * <p>{@link AltimeterDisplayLayout.Frame#DETAILED} (the 2x2 module) adds one thing only: the vertical speed as a signed
 * number in the lower right of the dial, in the unit of the scale figures (b/s, or hundreds of b/min under the same
 * "x100"). Drawn over the needle, like the altimeter's drum; hidden under the INOP flag without data.
 */
final class VsiDisplayLayout {
    /** Blocks per second -> degrees from the zero mark, the scale of the study (pegs at 20 b/s). */
    static final float[][] SCALE = {{0, 0}, {1, 22}, {2, 40}, {5, 80}, {10, 120}, {20, 165}};
    /** Major marks (with figures, except zero which has its own) and the minor ones between them. */
    static final float[] MAJORS = {2, 5, 10, 20}, MINORS = {1, 3, 4, 15};
    static final float FULL_SCALE = 20;

    /** Digital readout of the detailed frame: box centre, figures at 0.5 DP. */
    static final float READOUT_X = 7.5f, READOUT_Y = -6.5f, READOUT_PIXEL = 0.5f;

    private VsiDisplayLayout() {}

    /** Daylight. */
    static void build(Canvas out, AltitudeDisplayState state) {
        build(out, state, 0);
    }

    /** @param night 0 in full daylight, 1 at night: the lens blends, the marks switch halfway */
    static void build(Canvas out, AltitudeDisplayState state, float night) {
        build(out, state, night, AltimeterDisplayLayout.Frame.COMPACT);
    }

    static void build(Canvas out, AltitudeDisplayState state, float night, AltimeterDisplayLayout.Frame frame) {
        boolean detailed = frame == AltimeterDisplayLayout.Frame.DETAILED;
        var c = new Dial(new Clip(new Scaled(out), -24, -24, 24, 24), night);
        boolean ok = state.status() == AltitudeDisplayState.Status.OK && Double.isFinite(state.verticalSpeed());
        boolean perMinute = state.unit() == AltitudeDisplayState.Unit.BLOCKS_PER_MINUTE;
        c.frame();
        c.tick(angle(0), true);
        for (int sign = -1; sign <= 1; sign += 2) {
            for (float v : MAJORS) c.tick(angle(sign * v), true);
            for (float v : MINORS) c.tick(angle(sign * v), false);
            for (float v : MAJORS) {
                if (v < FULL_SCALE) c.figure(label(v, perMinute), angle(sign * v), 15.5f);
            }
        }
        // Full scale both ways: one figure between the two pegs at three o'clock.
        c.figure(label(FULL_SCALE, perMinute), 90, 16.5f);
        c.figure("0", angle(0), 16);
        c.text("UP", -5.5f, 6.5f, 0.5f, c.sub);
        c.text("DN", -5.5f, -6.5f, 0.5f, c.sub);
        // One unit label for the scale figures and the readout: b/s, or x100 (hundreds of blocks per minute).
        if (ok) c.text(perMinute ? "x100" : "b/s", 6, 0, 0.5f, c.sub);
        else c.flag("INOP", 0, -7.25f, AltimeterDisplayLayout.RED, AltimeterDisplayLayout.CREAM);
        if (ok) c.needle(angle(state.verticalSpeed()));
        // Without data the INOP flag takes its place: no frozen value.
        if (detailed && ok) readout(c, readout(state.verticalSpeed(), perMinute));
        c.hub(ok);
        c.bezel();
    }

    /** The readout box under the hub's right (between the "20" and the descent "10"): cream figures on a band box. */
    static void readout(Dial c, String text) {
        float w = AttitudeDisplayLayout.textWidth("+0.0", READOUT_PIXEL) + 2, h = 9 * READOUT_PIXEL;
        c.rect(AltimeterDisplayLayout.BEZEL, READOUT_X - w / 2 - 0.5f, READOUT_Y - h / 2 - 0.5f,
                READOUT_X + w / 2 + 0.5f, READOUT_Y + h / 2 + 0.5f);
        c.rect(AltimeterDisplayLayout.BAND, READOUT_X - w / 2, READOUT_Y - h / 2, READOUT_X + w / 2, READOUT_Y + h / 2);
        c.text(text, READOUT_X, READOUT_Y, READOUT_PIXEL, AltimeterDisplayLayout.CREAM);
    }

    /**
     * The readout's figures in the unit of the scale figures, so the one unit label serves both: blocks per second, or
     * hundreds of blocks per minute ("-4.2" is -420 b/min). One decimal under 10, clamped to 99; "0" at rest.
     */
    static String readout(double blocksPerSecond, boolean perMinute) {
        double v = Math.max(-99, Math.min(99, perMinute ? blocksPerSecond * 60 / 100 : blocksPerSecond));
        if (Math.abs(v) < 0.05) return "0";
        String text = Math.abs(v) < 9.95 ? String.format(java.util.Locale.ROOT, "%.1f", v)
                : Long.toString(Math.round(v));
        return v > 0 ? "+" + text : text;
    }

    /** Degrees clockwise from the top for a vertical speed in blocks per second: -90 at zero, climb clockwise. */
    static double angle(double blocksPerSecond) {
        if (Double.isNaN(blocksPerSecond)) return -90;
        double v = Math.min(Math.abs(blocksPerSecond), SCALE[SCALE.length - 1][0]);
        double deflection = SCALE[SCALE.length - 1][1];
        for (int i = 1; i < SCALE.length; i++) {
            if (v <= SCALE[i][0]) {
                float[] a = SCALE[i - 1], b = SCALE[i];
                deflection = a[1] + (b[1] - a[1]) * (v - a[0]) / (b[0] - a[0]);
                break;
            }
        }
        return -90 + Math.signum(blocksPerSecond) * deflection;
    }

    /** Figure of a major mark: blocks per second, or hundreds of blocks per minute ("1.2" for 2 b/s). */
    static String label(float blocksPerSecond, boolean perMinute) {
        if (!perMinute) return Integer.toString(Math.round(blocksPerSecond));
        float hundreds = blocksPerSecond * 60 / 100;
        return hundreds == Math.rint(hundreds) ? Integer.toString(Math.round(hundreds))
                : String.format(java.util.Locale.ROOT, "%.1f", hundreds);
    }
}
