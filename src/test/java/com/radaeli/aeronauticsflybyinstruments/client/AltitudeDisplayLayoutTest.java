package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.client.AltitudeDisplayState.Alert;
import com.radaeli.aeronauticsflybyinstruments.client.AltitudeDisplayState.Reference;
import com.radaeli.aeronauticsflybyinstruments.client.AltitudeDisplayState.Status;
import com.radaeli.aeronauticsflybyinstruments.client.AltitudeDisplayState.Unit;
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

/** Screens of the Altimeter Module and the Vertical Speed Indicator (proposal A, 48 x 48 DP on the 4 x 4 lens). */
class AltitudeDisplayLayoutTest {
    private record Polygon(int color, float[] xy) {}

    private static AltitudeDisplayState state(double altitude, double vs, int selected, Alert alert, Unit unit) {
        return new AltitudeDisplayState(Status.OK, altitude, vs, Reference.SEA, selected, alert, unit);
    }

    private static List<Polygon> altimeter(AltitudeDisplayState state, float night, boolean alertLit) {
        var out = new ArrayList<Polygon>();
        AltimeterDisplayLayout.build((color, xy, count) -> out.add(new Polygon(color, Arrays.copyOf(xy, count * 2))),
                state, night, alertLit);
        return out;
    }

    private static List<Polygon> vsi(AltitudeDisplayState state, float night) {
        var out = new ArrayList<Polygon>();
        VsiDisplayLayout.build((color, xy, count) -> out.add(new Polygon(color, Arrays.copyOf(xy, count * 2))),
                state, night);
        return out;
    }

    private static List<Polygon> altimeter2x2(AltitudeDisplayState state, boolean alertLit) {
        var out = new ArrayList<Polygon>();
        AltimeterDisplayLayout.build((color, xy, count) -> out.add(new Polygon(color, Arrays.copyOf(xy, count * 2))),
                state, 0, alertLit, AltimeterDisplayLayout.Frame.DETAILED);
        return out;
    }

    private static List<Polygon> vsi2x2(AltitudeDisplayState state) {
        var out = new ArrayList<Polygon>();
        VsiDisplayLayout.build((color, xy, count) -> out.add(new Polygon(color, Arrays.copyOf(xy, count * 2))),
                state, 0, AltimeterDisplayLayout.Frame.DETAILED);
        return out;
    }

    private static long count(List<Polygon> polygons, int color) {
        return polygons.stream().filter(p -> p.color() == color).count();
    }

    @Test
    void everythingStaysOnTheLens() {
        float half = AttitudeDisplayLayout.HALF + 1e-4f;
        var all = new ArrayList<Polygon>();
        all.addAll(altimeter(state(9999, 30, 50, Alert.DEVIATION, Unit.BLOCKS_PER_SECOND), 1, true));
        all.addAll(altimeter(AltitudeDisplayState.NO_DATA, 0, false));
        all.addAll(vsi(state(0, -40, 0, Alert.OFF, Unit.BLOCKS_PER_MINUTE), 0));
        all.addAll(altimeter2x2(state(-999, 0, -9999, Alert.DEVIATION, Unit.BLOCKS_PER_SECOND), true));
        all.addAll(vsi2x2(state(0, -40, 0, Alert.OFF, Unit.BLOCKS_PER_MINUTE)));
        for (var p : all) {
            for (float v : p.xy()) assertTrue(Math.abs(v) <= half, "inside the 12 x 12 layout frame: " + v);
        }
    }

    @Test
    void needleTurnsOncePerHundredBlocks() {
        assertEquals(0, AltimeterDisplayLayout.floorMod(300, 100), 1e-9);
        assertEquals(25, AltimeterDisplayLayout.floorMod(125, 100), 1e-9);
        assertEquals(75, AltimeterDisplayLayout.floorMod(-25, 100), 1e-9, "below zero the needle keeps turning back");
    }

    @Test
    void drumShowsFourDigitsAndRollsTheLastOne() {
        var steady = AltimeterDisplayLayout.drumDigits(142.3);
        assertEquals("0142", steady.text());
        assertEquals(0, steady.roll(), 1e-6);
        var rolling = AltimeterDisplayLayout.drumDigits(142.85);
        assertEquals('3', rolling.next());
        assertEquals(0.5f, rolling.roll(), 1e-3);
        assertEquals("-012", AltimeterDisplayLayout.drumDigits(-12.2).text());
        assertEquals("9999", AltimeterDisplayLayout.drumDigits(25000).text(), "clamped, never wraps");
        assertEquals("-999", AltimeterDisplayLayout.drumDigits(-5000).text());
    }

    @Test
    void noDataShowsTheRedFlagAndNoNeedle() {
        var off = altimeter(AltitudeDisplayState.NO_DATA, 0, false);
        assertTrue(count(off, AltimeterDisplayLayout.RED) > 0, "INOP flag");
        assertEquals(0, count(off, AltimeterDisplayLayout.BRASS), "no needle or bug without data");
        var on = altimeter(state(142, 0, 200, Alert.OFF, Unit.BLOCKS_PER_SECOND), 0, false);
        assertEquals(0, count(on, AltimeterDisplayLayout.RED));
        assertEquals(2, count(on, AltimeterDisplayLayout.BRASS), "needle and bug, each brass over lead");
        var vsiOff = vsi(AltitudeDisplayState.NO_DATA, 0);
        assertTrue(count(vsiOff, AltimeterDisplayLayout.RED) > 0);
        assertEquals(0, count(vsiOff, AltimeterDisplayLayout.BRASS));
    }

    @Test
    void groundOutOfRangeShowsDashesWithoutTheRedFlag() {
        var far = new AltitudeDisplayState(Status.OK, Double.NaN, Double.NaN, Reference.AGL, 0, Alert.OFF, Unit.BLOCKS_PER_SECOND);
        var drawn = altimeter(far, 0, false);
        assertEquals(0, count(drawn, AltimeterDisplayLayout.RED));
        assertEquals(0, count(drawn, AltimeterDisplayLayout.BRASS), "no needle or bug");
    }

    @Test
    void alertLightsTheRingAndTheFlagOnlyWhenLit() {
        var calm = altimeter(state(142, 0, 150, Alert.APPROACHING, Unit.BLOCKS_PER_SECOND), 0, false);
        var lit = altimeter(state(142, 0, 150, Alert.APPROACHING, Unit.BLOCKS_PER_SECOND), 0, true);
        assertEquals(0, count(calm, AltimeterDisplayLayout.AMBER));
        assertTrue(count(lit, AltimeterDisplayLayout.AMBER) > 50, "amber ring and ALT flag");
    }

    @Test
    void alertBlinksApproachingAndHoldsOnDeviation() {
        var approaching = state(142, 0, 150, Alert.APPROACHING, Unit.BLOCKS_PER_SECOND);
        assertTrue(approaching.alertLit(0));
        assertFalse(approaching.alertLit(250));
        var deviation = state(142, 0, 150, Alert.DEVIATION, Unit.BLOCKS_PER_SECOND);
        assertTrue(deviation.alertLit(0) && deviation.alertLit(250));
        assertFalse(AltitudeDisplayState.NO_DATA.alertLit(0));
    }

    @Test
    void nightSwitchesTheLensAndTheMarks() {
        var day = altimeter(state(142, 0, 150, Alert.OFF, Unit.BLOCKS_PER_SECOND), 0, false);
        var night = altimeter(state(142, 0, 150, Alert.OFF, Unit.BLOCKS_PER_SECOND), 1, false);
        assertTrue(count(day, AltimeterDisplayLayout.LENS) > 0);
        assertTrue(count(night, AltimeterDisplayLayout.LENS_NIGHT) > 0);
        assertTrue(count(day, AltimeterDisplayLayout.MARK) > count(night, AltimeterDisplayLayout.MARK));
    }

    @Test
    void vsiScaleOpensNearZeroAndPegsAtTwenty() {
        assertEquals(-90, VsiDisplayLayout.angle(0), 1e-9, "zero at nine o'clock");
        assertEquals(-50, VsiDisplayLayout.angle(2), 1e-9, "climb turns clockwise");
        assertEquals(-130, VsiDisplayLayout.angle(-2), 1e-9);
        assertEquals(75, VsiDisplayLayout.angle(20), 1e-9);
        assertEquals(75, VsiDisplayLayout.angle(80), 1e-9, "pegged");
        assertEquals(-255, VsiDisplayLayout.angle(-80), 1e-9);
        assertTrue(VsiDisplayLayout.angle(1) - VsiDisplayLayout.angle(0) > VsiDisplayLayout.angle(20) - VsiDisplayLayout.angle(19));
        assertEquals("1.2", VsiDisplayLayout.label(2, true));
        assertEquals("12", VsiDisplayLayout.label(20, true));
        assertEquals("5", VsiDisplayLayout.label(5, false));
    }

    @Test
    void detailedFrameAddsOnlyTheSelectedAltitudeAndTheVsiReadout() {
        var compact = altimeter(state(142, 0, 200, Alert.OFF, Unit.BLOCKS_PER_SECOND), 0, false);
        var detailed = altimeter2x2(state(142, 0, 200, Alert.OFF, Unit.BLOCKS_PER_SECOND), false);
        assertTrue(count(detailed, AltimeterDisplayLayout.BRASS) > count(compact, AltimeterDisplayLayout.BRASS),
                "brass selected-altitude figures");
        var inop = altimeter2x2(AltitudeDisplayState.NO_DATA, false);
        assertTrue(count(inop, AltimeterDisplayLayout.BRASS) > 0, "the selected altitude is a setting: still shown");
        var vsiCompact = vsi(state(0, 2.5, 0, Alert.OFF, Unit.BLOCKS_PER_SECOND), 0);
        var vsiDetailed = vsi2x2(state(0, 2.5, 0, Alert.OFF, Unit.BLOCKS_PER_SECOND));
        assertTrue(count(vsiDetailed, AltimeterDisplayLayout.CREAM) > count(vsiCompact, AltimeterDisplayLayout.CREAM));
        assertEquals(count(vsi(AltitudeDisplayState.NO_DATA, 0), AltimeterDisplayLayout.CREAM),
                count(vsi2x2(AltitudeDisplayState.NO_DATA), AltimeterDisplayLayout.CREAM), "no readout without data");
    }

    @Test
    void vsiReadoutFormatsBothUnits() {
        assertEquals("+2.5", VsiDisplayLayout.readout(2.5, false));
        assertEquals("-12", VsiDisplayLayout.readout(-12.4, false));
        assertEquals("0", VsiDisplayLayout.readout(0.02, false));
        assertEquals("+99", VsiDisplayLayout.readout(400, false));
        assertEquals("+1.5", VsiDisplayLayout.readout(2.5, true), "hundreds of blocks per minute, as the scale");
        assertEquals("-12", VsiDisplayLayout.readout(-20, true));
        assertEquals("0", VsiDisplayLayout.readout(0.01, true));
    }

    /**
     * Review sheet for blockbench/altimeter-module-1x1: set FBI_WRITE_ALT_PREVIEW to the PNG path. Columns: altimeter,
     * altimeter with the alert lit, altimeter without data, VSI in b/s, VSI in b/min; rows: day and night of the 1x1
     * (compact), then day and night of the 2x2 (detailed).
     */
    @Test
    void writesThePreviewWhenAsked() throws Exception {
        String target = System.getenv("FBI_WRITE_ALT_PREVIEW");
        if (target == null) return;
        int scale = 32, gap = 24, cell = 12 * scale, columns = 5;
        var image = new BufferedImage(gap + columns * (cell + gap), gap + 4 * (cell + gap), BufferedImage.TYPE_INT_RGB);
        var g = image.createGraphics();
        g.setColor(new Color(0x303030));
        g.fillRect(0, 0, image.getWidth(), image.getHeight());
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        for (int row = 0; row < 4; row++) {
            float night = row % 2;
            var frame = row < 2 ? AltimeterDisplayLayout.Frame.COMPACT : AltimeterDisplayLayout.Frame.DETAILED;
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
                switch (column) {
                    case 0 -> AltimeterDisplayLayout.build(canvas, state(142.4, 1.5, 300, Alert.OFF,
                            Unit.BLOCKS_PER_SECOND), night, false, frame);
                    case 1 -> AltimeterDisplayLayout.build(canvas, state(287.86, 3, 300, Alert.APPROACHING,
                            Unit.BLOCKS_PER_SECOND), night, true, frame);
                    case 2 -> AltimeterDisplayLayout.build(canvas, AltitudeDisplayState.NO_DATA, night, false, frame);
                    case 3 -> VsiDisplayLayout.build(canvas, state(0, 3.2, 0, Alert.OFF, Unit.BLOCKS_PER_SECOND), night, frame);
                    default -> VsiDisplayLayout.build(canvas, state(0, -7, 0, Alert.OFF, Unit.BLOCKS_PER_MINUTE), night, frame);
                }
            }
        }
        g.dispose();
        var out = new File(target);
        assertTrue(ImageIO.write(image, "png", out), out.getAbsolutePath());
    }
}
