package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.client.TurnCoordinatorDisplayState.Status;
import com.radaeli.aeronauticsflybyinstruments.panel.TurnCoordinatorMath;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Screen of the Turn Coordinator (48 x 48 DP, the dial of the Altimeter Module). */
class TurnCoordinatorDisplayLayoutTest {
    private record Polygon(int color, float[] xy) {}

    private static final float DP = AttitudeDisplayLayout.DP;

    private static TurnCoordinatorDisplayState ok(double turnRate, double slip) {
        return new TurnCoordinatorDisplayState(Status.OK,
                TurnCoordinatorMath.wingAngle(turnRate, TurnCoordinatorMath.DEFAULT_STANDARD_RATE),
                TurnCoordinatorMath.ballOffset(slip), turnRate);
    }

    private static List<Polygon> draw(TurnCoordinatorDisplayState state, float night,
                                      TurnCoordinatorDisplayLayout.Frame frame) {
        var out = new ArrayList<Polygon>();
        TurnCoordinatorDisplayLayout.build((color, xy, count) -> out.add(new Polygon(color, Arrays.copyOf(xy, count * 2))),
                state, night, frame);
        return out;
    }

    private static List<Polygon> draw(TurnCoordinatorDisplayState state) {
        return draw(state, 0, TurnCoordinatorDisplayLayout.Frame.COMPACT);
    }

    private static long count(List<Polygon> polygons, int color) {
        return polygons.stream().filter(p -> p.color() == color).count();
    }

    /** Lowest and highest y (DP) of every polygon of this colour. */
    private static float[] yRange(List<Polygon> polygons, int color) {
        float lo = Float.MAX_VALUE, hi = -Float.MAX_VALUE;
        for (var p : polygons) {
            if (p.color() != color) continue;
            for (int i = 1; i < p.xy().length; i += 2) {
                lo = Math.min(lo, p.xy()[i] / DP);
                hi = Math.max(hi, p.xy()[i] / DP);
            }
        }
        return new float[]{lo, hi};
    }

    private static float meanX(List<Polygon> polygons, int color) {
        double sum = 0;
        int n = 0;
        for (var p : polygons) {
            if (p.color() != color) continue;
            for (int i = 0; i < p.xy().length; i += 2) {
                sum += p.xy()[i] / DP;
                n++;
            }
        }
        return (float) (sum / n);
    }

    @Test
    void staysInsideTheLens() {
        for (var state : List.of(ok(0, 0), ok(9, 20), ok(-9, -20), TurnCoordinatorDisplayState.NO_DATA)) {
            for (var frame : TurnCoordinatorDisplayLayout.Frame.values()) {
                for (var p : draw(state, 1, frame)) {
                    for (float v : p.xy()) assertTrue(Math.abs(v) <= 24 * DP + 1e-4, "outside the lens: " + v);
                }
            }
        }
    }

    @Test
    void levelFlightDrawsALevelAircraftAndACentredBall() {
        var polygons = draw(ok(0, 0));
        assertTrue(count(polygons, TurnCoordinatorDisplayLayout.BRASS) > 0, "aircraft");
        assertEquals(0, meanX(polygons, TurnCoordinatorDisplayLayout.BALL), 0.05, "ball centred");
        // Level wings: the brass wing spans no more height than its own thickness plus fuselage and fin.
        float[] y = yRange(polygons, TurnCoordinatorDisplayLayout.BRASS);
        assertTrue(y[0] > -3 && y[1] < 7, Arrays.toString(y));
    }

    @Test
    void theWingTipMeetsTheStandardRateMarkAtTheStandardRate() {
        double angle = TurnCoordinatorMath.wingAngle(TurnCoordinatorMath.DEFAULT_STANDARD_RATE,
                TurnCoordinatorMath.DEFAULT_STANDARD_RATE);
        assertEquals(TurnCoordinatorMath.STANDARD_MARK_DEGREES, angle, 1e-9);
        // Turning right: the right tip goes down to the mark at 90 + 20 degrees clockwise from the top.
        float[] y = yRange(draw(ok(3, 0)), TurnCoordinatorDisplayLayout.BRASS);
        double bank = Math.toRadians(TurnCoordinatorMath.STANDARD_MARK_DEGREES);
        // Lowest point: the bottom corner of the right tip (the wing's underside is 1 DP under its axis).
        double tipY = -Math.sin(bank) * TurnCoordinatorDisplayLayout.WING_SPAN - Math.cos(bank);
        assertEquals(tipY, y[0], 0.05);
    }

    @Test
    void positiveSlipMovesTheBallLeftAndTheBallStopsAtTheEnds() {
        assertTrue(meanX(draw(ok(0, 5)), TurnCoordinatorDisplayLayout.BALL) < -1);
        assertTrue(meanX(draw(ok(0, -5)), TurnCoordinatorDisplayLayout.BALL) > 1);
        float[] stop = TurnCoordinatorDisplayLayout.ballCentre(1), past = TurnCoordinatorDisplayLayout.ballCentre(3);
        assertArrayEquals(stop, past, 1e-6f);
        // At the stop the ball still sits inside the tube.
        double ballDegrees = Math.toDegrees(TurnCoordinatorDisplayLayout.BALL_RADIUS / TurnCoordinatorDisplayLayout.TUBE_RADIUS);
        assertTrue(TurnCoordinatorDisplayLayout.BALL_TRAVEL + ballDegrees <= TurnCoordinatorDisplayLayout.TUBE_SPAN);
    }

    @Test
    void noDataShowsOnlyTheInopFlag() {
        var polygons = draw(TurnCoordinatorDisplayState.NO_DATA);
        assertTrue(count(polygons, TurnCoordinatorDisplayLayout.RED) > 0, "INOP");
        assertEquals(0, count(polygons, TurnCoordinatorDisplayLayout.BRASS), "no aircraft");
        assertEquals(0, count(polygons, TurnCoordinatorDisplayLayout.BALL), "no ball");
    }

    @Test
    void degradedHidesTheAircraftButKeepsTheBall() {
        var state = new TurnCoordinatorDisplayState(Status.DEGRADED, Double.NaN, TurnCoordinatorMath.ballOffset(4), Double.NaN);
        var polygons = draw(state);
        assertTrue(count(polygons, TurnCoordinatorDisplayLayout.AMBER) > 0, "ATT flag");
        assertEquals(0, count(polygons, TurnCoordinatorDisplayLayout.BRASS), "no aircraft");
        assertTrue(count(polygons, TurnCoordinatorDisplayLayout.BALL) > 0, "ball");
    }

    @Test
    void theDetailedFrameAddsTheTurnRateReadout() {
        var compact = draw(ok(2.5, 0), 0, TurnCoordinatorDisplayLayout.Frame.COMPACT);
        var detailed = draw(ok(2.5, 0), 0, TurnCoordinatorDisplayLayout.Frame.DETAILED);
        assertTrue(count(detailed, TurnCoordinatorDisplayLayout.CREAM) > count(compact, TurnCoordinatorDisplayLayout.CREAM));
        var noData = draw(TurnCoordinatorDisplayState.NO_DATA, 0, TurnCoordinatorDisplayLayout.Frame.DETAILED);
        assertEquals(0, count(noData, TurnCoordinatorDisplayLayout.BAND)
                - count(draw(TurnCoordinatorDisplayState.NO_DATA), TurnCoordinatorDisplayLayout.BAND), "no readout box");
    }

    @Test
    void readoutFormatsTheTurnRate() {
        assertEquals("0", TurnCoordinatorDisplayLayout.readout(0.01));
        assertEquals("R2.5", TurnCoordinatorDisplayLayout.readout(2.5));
        assertEquals("L1.0", TurnCoordinatorDisplayLayout.readout(-1));
        assertEquals("R12", TurnCoordinatorDisplayLayout.readout(12.2));
        assertEquals("L99", TurnCoordinatorDisplayLayout.readout(-400));
    }

    @Test
    void nightSwitchesTheBallToCream() {
        var polygons = draw(ok(0, 0), 1, TurnCoordinatorDisplayLayout.Frame.COMPACT);
        assertEquals(0, count(polygons, TurnCoordinatorDisplayLayout.BALL));
        assertTrue(count(polygons, TurnCoordinatorDisplayLayout.BALL_NIGHT) > 0);
    }

    @Test
    void writesThePreviewWhenAsked() throws Exception {
        String target = System.getenv("FBI_WRITE_TURN_PREVIEW");
        if (target == null) return;
        int scale = 32, gap = 24, cell = 12 * scale, columns = 5;
        var image = new BufferedImage(gap + columns * (cell + gap), gap + 4 * (cell + gap), BufferedImage.TYPE_INT_RGB);
        var g = image.createGraphics();
        g.setColor(new Color(0x303030));
        g.fillRect(0, 0, image.getWidth(), image.getHeight());
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        var states = List.of(ok(0, 0), ok(3, -4), ok(-7, 9),
                new TurnCoordinatorDisplayState(Status.DEGRADED, Double.NaN, 0.3, Double.NaN),
                TurnCoordinatorDisplayState.NO_DATA);
        for (int row = 0; row < 4; row++) {
            float night = row % 2;
            var frame = row < 2 ? TurnCoordinatorDisplayLayout.Frame.COMPACT : TurnCoordinatorDisplayLayout.Frame.DETAILED;
            for (int column = 0; column < columns; column++) {
                int ox = gap + column * (cell + gap) + cell / 2, oy = gap + row * (cell + gap) + cell / 2;
                AttitudeDisplayLayout.Canvas canvas = (color, xy, count) -> {
                    int[] px = new int[count], py = new int[count];
                    for (int k = 0; k < count; k++) {
                        px[k] = ox + Math.round(xy[k * 2] * scale);
                        py[k] = oy - Math.round(xy[k * 2 + 1] * scale);
                    }
                    g.setColor(new Color(color));
                    g.fillPolygon(px, py, count);
                };
                TurnCoordinatorDisplayLayout.build(canvas, states.get(column), night, frame);
            }
        }
        g.dispose();
        var out = new File(target);
        assertTrue(ImageIO.write(image, "png", out), out.getAbsolutePath());
    }
}
