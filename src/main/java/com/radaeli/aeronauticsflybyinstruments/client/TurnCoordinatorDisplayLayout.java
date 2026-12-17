package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.client.AltimeterDisplayLayout.Dial;
import com.radaeli.aeronauticsflybyinstruments.client.AltimeterDisplayLayout.Scaled;
import com.radaeli.aeronauticsflybyinstruments.client.AttitudeDisplayLayout.Canvas;
import com.radaeli.aeronauticsflybyinstruments.client.AttitudeDisplayLayout.Clip;
import com.radaeli.aeronauticsflybyinstruments.panel.TurnCoordinatorMath;

/**
 * Screen of the Turn Coordinator, pure and without game state, on the dial of the Altimeter Module
 * ({@link AltimeterDisplayLayout.Dial}: same 48 DP grid, bezel, day/night lens and flags), so the three round
 * instruments of the table read as one family.
 *
 * <p>Authored in DP, x right, y up, origin at the lens centre, angles clockwise from the top:
 * <ul>
 *   <li>fixed marks: level at 9 and 3 o'clock, standard rate {@link TurnCoordinatorMath#STANDARD_MARK_DEGREES} under
 *   them (wider), with L and R beside the standard-rate marks;</li>
 *   <li>the miniature aircraft seen from behind (wings, round fuselage, fin and tailplane) in brass outlined in lead,
 *   banked by {@link TurnCoordinatorDisplayState#wingAngle()}: its wing tip meets the standard-rate mark at the
 *   standard rate;</li>
 *   <li>the inclinometer under it: a curved glass tube with two reference wires and the ball, moved along the arc by
 *   {@link TurnCoordinatorDisplayState#ball()}.</li>
 * </ul>
 * No data: the red INOP flag, no aircraft and no ball. Degraded (nose near the vertical, the unit has no turn rate):
 * the amber ATT flag and the ball, no aircraft: never a frozen or invented value.
 *
 * <p>{@link Frame#DETAILED} (the 2x2, same grid on an 8 x 8 lens) adds one thing only: the turn rate in degrees per
 * second ({@code R2.5}, {@code L1.0}, {@code 0}) in a box over the aircraft, hidden without a turn rate.
 */
final class TurnCoordinatorDisplayLayout {
    /** Lens size: the 1x1 draws the essentials, the 2x2 adds the digital turn rate. */
    enum Frame { COMPACT, DETAILED }

    static final int CREAM = AltimeterDisplayLayout.CREAM, BRASS = AltimeterDisplayLayout.BRASS,
            LEAD = AltimeterDisplayLayout.LEAD, AMBER = AltimeterDisplayLayout.AMBER, RED = AltimeterDisplayLayout.RED,
            BEZEL = AltimeterDisplayLayout.BEZEL, BAND = AltimeterDisplayLayout.BAND;
    /** Glass of the inclinometer tube, by day and at night (blended with the lens); the ball switches halfway. */
    static final int TUBE = 0xD3DAF4, TUBE_NIGHT = 0x2B2F3D, BALL = 0x0C0E12, BALL_NIGHT = CREAM;

    /** Wing tips of the miniature aircraft, DP from the centre; the marks start just outside them. */
    static final float WING_SPAN = 15;
    /** Marks: from this radius to the rim. */
    static final float MARK_INNER = 17;
    /** Inclinometer arc: centre (0, TUBE_CENTRE_Y), radius TUBE_RADIUS, the tube spans ±TUBE_SPAN degrees. */
    static final float TUBE_CENTRE_Y = 8, TUBE_RADIUS = 21, TUBE_SPAN = 25, TUBE_WIDTH = 4.4f;
    static final float BALL_RADIUS = 1.8f;
    /** Ball travel along the arc at full deflection (ball = ±1), degrees: it then touches the end of the tube. */
    static final float BALL_TRAVEL = 19;
    /** Flag and readout centre (they never show together). */
    static final float FLAG_Y = 10.5f, READOUT_PIXEL = 0.5f;

    private TurnCoordinatorDisplayLayout() {}

    /** Daylight, compact. */
    static void build(Canvas out, TurnCoordinatorDisplayState state) {
        build(out, state, 0, Frame.COMPACT);
    }

    /** @param night 0 in full daylight, 1 at night: the lens and the tube blend, marks and ball switch halfway */
    static void build(Canvas out, TurnCoordinatorDisplayState state, float night, Frame frame) {
        var c = new Dial(new Clip(new Scaled(out), -24, -24, 24, 24), night);
        float t = Math.max(0, Math.min(1, night));
        c.frame();
        marks(c);
        tube(c, AttitudeDisplayLayout.mix(TUBE, TUBE_NIGHT, t));
        wires(c);
        if (state.showsBall()) ball(c, state.ball(), t < 0.5f ? BALL : BALL_NIGHT);
        switch (state.status()) {
            case NO_DATA -> c.flag("INOP", 0, FLAG_Y, RED, CREAM);
            case DEGRADED -> c.flag("ATT", 0, FLAG_Y, AMBER, LEAD);
            case OK -> {
                if (frame == Frame.DETAILED && Double.isFinite(state.turnRate())) readout(c, readout(state.turnRate()));
            }
        }
        if (state.showsAircraft()) aircraft(c, state.wingAngle());
        c.bezel();
    }

    /** Level marks at 9 and 3, the wider standard-rate marks under them, and L / R. */
    static void marks(Dial c) {
        double standard = TurnCoordinatorMath.STANDARD_MARK_DEGREES;
        for (int sign = -1; sign <= 1; sign += 2) {
            c.radial(c.mark, sign * 90, MARK_INNER, AltimeterDisplayLayout.DIAL, 1);
            c.radial(c.mark, sign * (90 + standard), MARK_INNER, AltimeterDisplayLayout.DIAL, 1.6f);
        }
        // Under the standard-rate marks, near the rim: clear of the wing tip even at the stop (twice standard).
        float r = 19.2f;
        double at = 90 + standard + 17;
        c.text("L", -Dial.sin(at) * r, Dial.cos(at) * r, 0.75f, c.mark);
        c.text("R", Dial.sin(at) * r, Dial.cos(at) * r, 0.75f, c.mark);
    }

    /** The curved glass tube: a lead outline, then the glass, stroked in short chords along the arc. */
    static void tube(Dial c, int glass) {
        arc(c, LEAD, TUBE_WIDTH + 1, TUBE_SPAN + 1.5f);
        arc(c, glass, TUBE_WIDTH, TUBE_SPAN);
    }

    /** The two reference wires either side of the centred ball (drawn under the ball, which rolls over them). */
    static void wires(Dial c) {
        double half = Math.toDegrees((BALL_RADIUS + 0.5) / TUBE_RADIUS);
        for (int sign = -1; sign <= 1; sign += 2) {
            float[] inner = onArc(sign * half, TUBE_RADIUS - TUBE_WIDTH / 2);
            float[] outer = onArc(sign * half, TUBE_RADIUS + TUBE_WIDTH / 2);
            AttitudeDisplayLayout.line(c.out, LEAD, inner[0], inner[1], outer[0], outer[1], 0.6f);
        }
    }

    static void ball(Dial c, double offset, int color) {
        float[] centre = ballCentre(offset);
        c.disc(color, centre[0], centre[1], BALL_RADIUS);
    }

    /** Centre of the ball for an offset of -1 (left stop) to 1 (right stop). */
    static float[] ballCentre(double offset) {
        double clamped = Math.max(-1, Math.min(1, offset));
        return onArc(clamped * BALL_TRAVEL, TUBE_RADIUS);
    }

    /** A point of the tube's circle, {@code degrees} from its bottom (positive to the right). */
    static float[] onArc(double degrees, float radius) {
        return new float[]{Dial.sin(degrees) * radius, TUBE_CENTRE_Y - Dial.cos(degrees) * radius};
    }

    private static void arc(Dial c, int color, float width, float span) {
        double step = 5;
        for (double a = -span; a < span - 1e-6; a += step) {
            double b = Math.min(span, a + step * 1.1);
            float[] p = onArc(a, TUBE_RADIUS), q = onArc(b, TUBE_RADIUS);
            AttitudeDisplayLayout.line(c.out, color, p[0], p[1], q[0], q[1], width);
        }
    }

    /**
     * The miniature aircraft, banked clockwise by {@code wingAngle} (right wing down): every piece is authored level
     * and turned about the centre, each brass shape over a lead one 0.4 DP larger.
     */
    static void aircraft(Dial c, double wingAngle) {
        float o = 0.4f;
        // Wings: tapered toward the tips, a little dihedral is not drawn (it would read as bank at rest).
        float[] wingLead = {-WING_SPAN - o, -1 - o, WING_SPAN + o, -1 - o, WING_SPAN + o, 0.6f + o, -WING_SPAN - o, 0.6f + o};
        float[] wing = {-WING_SPAN, -1, WING_SPAN, -1, WING_SPAN, 0.6f, -WING_SPAN, 0.6f};
        // Tailplane and fin above the fuselage, as seen from behind.
        float[] tailLead = {-4.5f - o, 2.6f - o, 4.5f + o, 2.6f - o, 4.5f + o, 3.4f + o, -4.5f - o, 3.4f + o};
        float[] tail = {-4.5f, 2.6f, 4.5f, 2.6f, 4.5f, 3.4f, -4.5f, 3.4f};
        float[] finLead = {-0.8f - o, 1 , 0.8f + o, 1, 0.5f + o, 6 + o, -0.5f - o, 6 + o};
        float[] fin = {-0.8f, 1, 0.8f, 1, 0.5f, 6, -0.5f, 6};
        c.polygon(LEAD, finLead, wingAngle);
        c.polygon(LEAD, tailLead, wingAngle);
        c.polygon(LEAD, wingLead, wingAngle);
        c.disc(LEAD, 0, 0, 2.6f + o);
        c.polygon(BRASS, fin, wingAngle);
        c.polygon(BRASS, tail, wingAngle);
        c.polygon(BRASS, wing, wingAngle);
        c.disc(BRASS, 0, 0, 2.6f);
        c.disc(LEAD, 0, 0, 0.8f);
    }

    /** Cream figures on a band box over the aircraft. */
    static void readout(Dial c, String text) {
        float w = AttitudeDisplayLayout.textWidth("R0.0", READOUT_PIXEL) + 2, h = 9 * READOUT_PIXEL;
        c.rect(BEZEL, -w / 2 - 0.5f, FLAG_Y - h / 2 - 0.5f, w / 2 + 0.5f, FLAG_Y + h / 2 + 0.5f);
        c.rect(BAND, -w / 2, FLAG_Y - h / 2, w / 2, FLAG_Y + h / 2);
        c.text(text, 0, FLAG_Y, READOUT_PIXEL, CREAM);
    }

    /** The turn rate as the readout shows it: L or R, one decimal under 10, whole above, clamped to 99; "0" at rest. */
    static String readout(double degreesPerSecond) {
        double v = Math.max(-99, Math.min(99, degreesPerSecond));
        if (Math.abs(v) < 0.05) return "0";
        double a = Math.abs(v);
        String figures = a < 9.95 ? String.format(java.util.Locale.ROOT, "%.1f", a) : Long.toString(Math.round(a));
        return (v > 0 ? "R" : "L") + figures;
    }
}
