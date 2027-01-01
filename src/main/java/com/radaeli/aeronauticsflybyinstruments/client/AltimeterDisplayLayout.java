package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.client.AttitudeDisplayLayout.Canvas;
import com.radaeli.aeronauticsflybyinstruments.client.AttitudeDisplayLayout.Clip;

/**
 * Screen of the Altimeter Module 1x1, pure and without game state, in the mould of {@link NavDisplayLayout} (same
 * 5 x 7 font, primitives, bezel and day/night lens), so the same code draws the lens, the preview and the unit tests.
 * Proposal A "Vidro do Attitude" of {@code blockbench/altimeter-module-1x1/proposals/studio.html}.
 *
 * <p>48 x 48 display pixels ({@link #DP}, the Attitude Indicator grid) on the 4 x 4 lens; authored in DP, x right,
 * y up, origin at the lens centre:
 * <ul>
 *   <li>a round dial of 100 blocks per turn: ticks every 5 blocks, figures 0 2 4 6 8 (tens of blocks) at 0.75 DP;</li>
 *   <li>the brass needle (hundreds-of-blocks hand of a real altimeter: one turn per 100 blocks);</li>
 *   <li>the four-digit drum under the hub at 1 DP, the last digit rolling to the next one;</li>
 *   <li>the brass selected-altitude bug on the rim;</li>
 *   <li>over the hub, the reference (SEA / FLD / RAW / AGL) in small figures, replaced by an amber ALT flag while the
 *   altitude alert is lit; the rim ring turns amber with it.</li>
 * </ul>
 * No data: a red INOP flag, dashes in the drum, no needle or bug: never a frozen value. In AGL with no ground in range
 * the sensor is fine: the same dashes, without the flag.
 *
 * <p>{@link Frame#DETAILED} (the 2x2 module, same grid on an 8 x 8 lens, so 0.5 DP text reads there) adds one thing
 * only: the selected altitude in brass figures in a box under the drum (the bug's colour), shown even without data
 * because it is a setting, not a reading. Not a 3x3: nothing else.
 */
final class AltimeterDisplayLayout {
    /** Layout units per display pixel and half the lens in layout units: the 48 x 48 DP grid of the 2x2 displays. */
    static final float DP = AttitudeDisplayLayout.DP, HALF = AttitudeDisplayLayout.HALF;
    /** Lens radius of the dial, DP. */
    static final float DIAL = 22.5f;
    /** Day lens (schematic blue) and its night slate (guide §9.4); marks lead by day and cream at night. */
    static final int LENS = 0x9FB0E8, LENS_NIGHT = 0x464C5F, MARK = 0x2B2D33, MARK_NIGHT = 0xF6EDD8,
            SUB = 0x4A5480, SUB_NIGHT = 0x8A90A6;
    static final int CREAM = AttitudeDisplayLayout.CREAM, BRASS = AttitudeDisplayLayout.BRASS,
            LEAD = AttitudeDisplayLayout.OUTLINE, MUTED = AttitudeDisplayLayout.MUTED, AMBER = AttitudeDisplayLayout.AMBER,
            RED = AttitudeDisplayLayout.RED, BEZEL = AttitudeDisplayLayout.BEZEL, BAND = AttitudeDisplayLayout.BAND;
    /** Drum: four digits of 1 DP in cells of 6 DP, on a band box under the hub. */
    static final int DRUM_DIGITS = 4;
    static final float DRUM_PIXEL = 1, DRUM_CELL = 6 * DRUM_PIXEL, DRUM_CENTRE_Y = -6.5f;

    /** Lens size: the 1x1 draws the essentials, the 2x2 adds the selected-altitude readout. */
    enum Frame { COMPACT, DETAILED }

    /** Selected-altitude box of the detailed frame: figures at 0.5 DP centred on this height, under the drum. */
    static final float SELECTED_Y = -15.5f, SELECTED_PIXEL = 0.5f;

    private AltimeterDisplayLayout() {}

    /** Daylight, alert off. */
    static void build(Canvas out, AltitudeDisplayState state) {
        build(out, state, 0, false);
    }

    /**
     * @param night     0 in full daylight, 1 at night: the lens blends, the marks switch halfway
     * @param alertLit  the alert phase at this instant ({@link AltitudeDisplayState#alertLit}): the caller blinks it
     */
    static void build(Canvas out, AltitudeDisplayState state, float night, boolean alertLit) {
        build(out, state, night, alertLit, Frame.COMPACT);
    }

    static void build(Canvas out, AltitudeDisplayState state, float night, boolean alertLit, Frame frame) {
        var c = new Dial(new Clip(new Scaled(out), -24, -24, 24, 24), night);
        boolean ok = state.valid();
        c.frame();
        for (int i = 0; i < 20; i++) c.tick(i * 18, i % 2 == 0);
        for (int n = 0; n <= 8; n += 2) c.figure(Integer.toString(n), n * 36, 16);
        if (ok) c.bug(Math.floorMod(state.selectedAltitude(), 100) * 3.6);
        if (ok && alertLit) c.ring(AMBER, DIAL - 0.5f, 1, 0, 360);
        if (state.status() != AltitudeDisplayState.Status.OK) c.flag("INOP", 0, 9.75f, RED, CREAM);
        else if (alertLit) c.flag("ALT", 0, 9.75f, AMBER, LEAD);
        else c.text(state.reference().label, 0, 9.75f, 0.5f, c.sub);
        if (ok) c.needle(floorMod(state.altitude(), 100) * 3.6);
        // The drum window sits over the needle, as on a real drum-pointer altimeter: the figures stay readable.
        drum(c, ok ? state.altitude() : Double.NaN);
        if (frame == Frame.DETAILED) selected(c, state.selectedAltitude());
        c.hub(ok);
        c.bezel();
    }

    /** The drum box and its figures; dashes without an altitude. */
    static void drum(Dial c, double altitude) {
        float w = DRUM_DIGITS * DRUM_CELL, top = -2, bottom = -11;
        c.rect(BEZEL, -w / 2 - 0.5f, bottom, w / 2 + 0.5f, top);
        c.rect(BAND, -w / 2, bottom + 0.5f, w / 2, top - 0.5f);
        if (Double.isNaN(altitude)) {
            c.text("----", 0, DRUM_CENTRE_Y, DRUM_PIXEL, MUTED);
            return;
        }
        var digits = drumDigits(altitude);
        float x0 = -w / 2 + 0.5f;
        for (int i = 0; i < DRUM_DIGITS; i++) {
            float cell = x0 + i * DRUM_CELL;
            if (i < DRUM_DIGITS - 1 || digits.roll() == 0) {
                c.glyph(digits.text().charAt(i), cell, DRUM_CENTRE_Y);
                continue;
            }
            // The last digit rolls up to the next one over the last 30% of each block, inside its window.
            var window = new Dial(new Clip(c.out, cell - 0.5f, bottom + 0.5f, cell + DRUM_CELL - 0.5f, top - 0.5f), c);
            float travel = digits.roll() * 9 * DRUM_PIXEL;
            window.glyph(digits.text().charAt(i), cell, DRUM_CENTRE_Y + travel);
            window.glyph(digits.next(), cell, DRUM_CENTRE_Y + travel - 9 * DRUM_PIXEL);
        }
    }

    /** The selected altitude in brass figures on a band box, between the 4 and 6 figures at the bottom of the dial. */
    static void selected(Dial c, int altitude) {
        String text = Integer.toString(Math.max(-9999, Math.min(9999, altitude)));
        float w = AttitudeDisplayLayout.textWidth(text, SELECTED_PIXEL) + 2, h = 9 * SELECTED_PIXEL;
        c.rect(BEZEL, -w / 2 - 0.5f, SELECTED_Y - h / 2 - 0.5f, w / 2 + 0.5f, SELECTED_Y + h / 2 + 0.5f);
        c.rect(BAND, -w / 2, SELECTED_Y - h / 2, w / 2, SELECTED_Y + h / 2);
        c.text(text, 0, SELECTED_Y, SELECTED_PIXEL, BRASS);
    }

    /**
     * What the drum shows: four characters (a minus sign replaces the first digit below zero, clamped to 9999 and
     * -999), the digit the last one rolls to, and how far it has rolled (0..1).
     */
    record DrumDigits(String text, char next, float roll) {}

    static DrumDigits drumDigits(double altitude) {
        boolean negative = altitude < 0;
        double magnitude = Math.min(Math.abs(altitude), negative ? 999.999 : 9999.999);
        long whole = (long) Math.floor(magnitude);
        double fraction = magnitude - whole;
        String text = String.format(java.util.Locale.ROOT, "%04d", whole);
        if (negative) text = "-" + text.substring(1);
        int last = text.charAt(DRUM_DIGITS - 1) - '0';
        // Below zero the magnitude grows downwards: the next digit is still last + 1 of the magnitude.
        char next = (char) ('0' + (last + 1) % 10);
        float roll = fraction > 0.7 ? (float) ((fraction - 0.7) / 0.3) : 0;
        return new DrumDigits(text, next, Math.min(1, roll));
    }

    static double floorMod(double value, double modulus) {
        double m = value % modulus;
        return m < 0 ? m + modulus : m;
    }

    /**
     * The dial both instruments share: frame, ticks, figures, needle, hub and flags, in DP with angles clockwise from
     * the top. Package-private for {@link VsiDisplayLayout}.
     */
    static final class Dial {
        final Canvas out;
        final int bg, mark, sub;

        Dial(Canvas out, float night) {
            this.out = out;
            float t = Math.max(0, Math.min(1, night));
            this.bg = AttitudeDisplayLayout.mix(LENS, LENS_NIGHT, t);
            this.mark = t < 0.5f ? MARK : MARK_NIGHT;
            this.sub = t < 0.5f ? SUB : SUB_NIGHT;
        }

        /** Same colours, another canvas (a clipped window). */
        Dial(Canvas out, Dial colours) {
            this.out = out;
            this.bg = colours.bg;
            this.mark = colours.mark;
            this.sub = colours.sub;
        }

        /** Bezel corners, the band ring and the round lens. */
        void frame() {
            rect(BEZEL, -24, -24, 24, 24);
            rect(BAND, -23, -23, 23, 23);
            disc(bg, 0, 0, DIAL);
        }

        /** One display pixel of recess around the lens, as on the Attitude Indicator. */
        void bezel() {
            rect(BEZEL, -24, 23, 24, 24);
            rect(BEZEL, -24, -24, 24, -23);
            rect(BEZEL, -24, -23, -23, 23);
            rect(BEZEL, 23, -23, 24, 23);
        }

        void tick(double degrees, boolean major) {
            radial(mark, degrees, DIAL, major ? 19.5f : 21, major ? 1 : 0.6f);
        }

        void figure(String value, double degrees, float r) {
            text(value, sin(degrees) * r, cos(degrees) * r, 0.75f, mark);
        }

        /** The brass selected-altitude bug: a notch pointing at the centre, outlined in lead. */
        void bug(double degrees) {
            float[] lead = {0, 18.4f, 2.8f, DIAL + 0.3f, -2.8f, DIAL + 0.3f};
            float[] brass = {0, 19, 2.2f, DIAL, -2.2f, DIAL};
            polygon(LEAD, lead, degrees);
            polygon(BRASS, brass, degrees);
        }

        /** The brass needle from the hub, a short tail behind it, outlined in lead. */
        void needle(double degrees) {
            float[] lead = {-1.6f, -5.3f, -0.75f, 18.9f, 0, 20.6f, 0.75f, 18.9f, 1.6f, -5.3f};
            float[] brass = {-1.3f, -5, -0.45f, 18.8f, 0, 20, 0.45f, 18.8f, 1.3f, -5};
            polygon(LEAD, lead, degrees);
            polygon(BRASS, brass, degrees);
        }

        void hub(boolean ok) {
            disc(ok ? LEAD : BAND, 0, 0, 1.6f);
        }

        /** A flag box centred on (x, y): text at 0.5 DP on {@code background}. */
        void flag(String label, float x, float y, int background, int foreground) {
            float p = 0.5f, w = AttitudeDisplayLayout.textWidth(label, p) + 2 * p + 1, h = 9 * p;
            rect(background, x - w / 2, y - h / 2, x + w / 2, y + h / 2);
            text(label, x, y, p, foreground);
        }

        /** One drum digit, left edge at {@code x}, centred on y. */
        void glyph(char digit, float x, float y) {
            AttitudeDisplayLayout.text(out, String.valueOf(digit), x, y, DRUM_PIXEL, CREAM, 0, -1, 0);
        }

        void text(String value, float x, float y, float pixel, int color) {
            AttitudeDisplayLayout.text(out, value, x, y, pixel, color, 0, 0, 0);
        }

        void rect(int color, float x0, float y0, float x1, float y1) {
            AttitudeDisplayLayout.rect(out, color, x0, y0, x1, y1);
        }

        void radial(int color, double degrees, float r0, float r1, float width) {
            float s = sin(degrees), co = cos(degrees);
            AttitudeDisplayLayout.line(out, color, s * r0, co * r0, s * r1, co * r1, width);
        }

        /** A filled disc as a fan of thin wedges (the clip takes polygons of up to 16 corners). */
        void disc(int color, float cx, float cy, float r) {
            int steps = 48;
            for (int i = 0; i < steps; i++) {
                double a = 360.0 * i / steps, b = 360.0 * (i + 1.08) / steps;
                AttitudeDisplayLayout.tri(out, color, cx, cy, cx + sin(a) * r, cy + cos(a) * r,
                        cx + sin(b) * r, cy + cos(b) * r);
            }
        }

        /** An arc stroked in short overlapping chords, {@code from}..{@code to} degrees clockwise from the top. */
        void ring(int color, float r, float width, float from, float to) {
            double step = 6;
            for (double a = from; a < to - 1e-6; a += step) {
                double b = Math.min(to, a + step * 1.1);
                AttitudeDisplayLayout.line(out, color, sin(a) * r, cos(a) * r, sin(b) * r, cos(b) * r, width);
            }
        }

        /** A convex polygon authored pointing up, turned clockwise about the centre. */
        void polygon(int color, float[] xy, double degrees) {
            double radians = Math.toRadians(degrees);
            float[] turned = new float[xy.length];
            for (int i = 0; i < xy.length; i += 2) {
                float[] p = NavDisplayLayout.turn(xy[i], xy[i + 1], radians);
                turned[i] = p[0];
                turned[i + 1] = p[1];
            }
            out.polygon(color, turned, xy.length / 2);
        }

        static float sin(double degrees) { return (float) Math.sin(Math.toRadians(degrees)); }

        static float cos(double degrees) { return (float) Math.cos(Math.toRadians(degrees)); }
    }

    /** Scales DP to layout units on the way out. */
    static final class Scaled implements Canvas {
        private final Canvas target;
        private float[] buffer = new float[64];

        Scaled(Canvas target) { this.target = target; }

        @Override
        public void polygon(int color, float[] xy, int count) {
            if (buffer.length < count * 2) buffer = new float[count * 2];
            for (int i = 0; i < count * 2; i++) buffer[i] = xy[i] * DP;
            target.polygon(color, buffer, count);
        }
    }
}
