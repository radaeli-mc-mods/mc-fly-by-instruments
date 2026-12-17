package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.client.NavDisplayState.Mode;
import com.radaeli.aeronauticsflybyinstruments.client.NavDisplayState.Status;
import com.radaeli.aeronauticsflybyinstruments.client.NavDisplayState.Waypoint;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class NavDisplayLayoutTest {
    private record Polygon(int color, float[] xy) {
        float cx() {
            float sum = 0;
            for (int i = 0; i < xy.length; i += 2) sum += xy[i];
            return sum / (xy.length / 2f);
        }

        float cy() {
            float sum = 0;
            for (int i = 1; i < xy.length; i += 2) sum += xy[i];
            return sum / (xy.length / 2f);
        }
    }

    private static List<Polygon> draw(NavDisplayState state, NavDisplayLayout.Frame frame, float night) {
        var out = new ArrayList<Polygon>();
        NavDisplayLayout.build((color, xy, count) -> out.add(new Polygon(color, java.util.Arrays.copyOf(xy, count * 2))),
                state, night, frame);
        return out;
    }

    private static List<Polygon> draw(NavDisplayState state) {
        return draw(state, NavDisplayLayout.Frame.SQUARE, 0);
    }

    private static NavDisplayState with(NavDisplayState s, double heading, double course, double crossTrack) {
        return new NavDisplayState(s.status(), s.mode(), s.northUp(), s.rangeBlocks(), heading, s.waypoints(), course,
                crossTrack, s.blocksPerDot(), s.groundSpeed(), s.etaSeconds());
    }

    private static NavDisplayState noFms() {
        return new NavDisplayState(Status.OK, Mode.ROSE, false, 1000, 90, List.of(), Double.NaN, Double.NaN, 25,
                Double.NaN, Double.NaN);
    }

    @Test
    void bothLensesUseTheSameDisplayPixel() {
        assertEquals(48, NavDisplayLayout.Frame.SQUARE.widthDp(), 1e-4);
        assertEquals(48, NavDisplayLayout.Frame.SQUARE.heightDp(), 1e-4);
        assertEquals(72, NavDisplayLayout.Frame.WIDE.widthDp(), 1e-4);
        assertEquals(60, NavDisplayLayout.Frame.WIDE.heightDp(), 1e-4);
        assertEquals(1.2f, NavDisplayLayout.Frame.WIDE.halfWidth() / NavDisplayLayout.Frame.WIDE.halfHeight(), 1e-6,
                "12 x 10 lens on the model");
    }

    @Test
    void everythingStaysInsideTheLensInEveryModeAndSize() {
        var states = List.of(NavDisplayMock.rose(), NavDisplayMock.sample(Mode.ARC, false, 250),
                NavDisplayMock.sample(Mode.ARC, false, 2000), NavDisplayMock.sample(Mode.ARC, true, 500),
                NavDisplayState.NO_DATA, noFms(),
                NavDisplayMock.withTerrain(NavDisplayMock.sample(Mode.ARC, false, 125), true),
                NavDisplayMock.withTerrain(NavDisplayMock.sample(Mode.ARC, true, 125), false));
        for (var frame : new NavDisplayLayout.Frame[]{NavDisplayLayout.Frame.SQUARE, NavDisplayLayout.Frame.WIDE}) {
            for (var state : states) {
                for (var polygon : draw(state, frame, 0.3f)) {
                    for (int i = 0; i < polygon.xy().length; i += 2) {
                        assertTrue(Math.abs(polygon.xy()[i]) <= frame.halfWidth() + 1e-4, "x " + polygon.xy()[i]);
                        assertTrue(Math.abs(polygon.xy()[i + 1]) <= frame.halfHeight() + 1e-4, "y " + polygon.xy()[i + 1]);
                    }
                }
            }
        }
    }

    @Test
    void theTerrainMapColoursTheRidgeAheadByClearance() {
        var plain = NavDisplayMock.sample(Mode.ARC, false, 125);
        var withTerrain = draw(NavDisplayMock.withTerrain(plain, false));
        var without = draw(plain);
        long red = withTerrain.stream().filter(p -> p.color() == NavDisplayLayout.RED).count();
        long amber = withTerrain.stream().filter(p -> p.color() == NavDisplayLayout.AMBER).count();
        long green = withTerrain.stream().filter(p -> p.color() == NavDisplayLayout.TERRAIN_GREEN).count();
        assertTrue(red > 0 && amber > 0 && green > 0, red + " red, " + amber + " amber, " + green + " green");
        assertEquals(0, without.stream().filter(p -> p.color() == NavDisplayLayout.TERRAIN_GREEN).count());
        // The ridge is ahead: its red dots sit above the aircraft on the arc map (heading up).
        assertTrue(withTerrain.stream().filter(p -> p.color() == NavDisplayLayout.RED)
                .allMatch(p -> p.cy() > -NavDisplayLayout.HALF + 3.5f * NavDisplayLayout.DP));
        // At night the green brightens.
        assertTrue(draw(NavDisplayMock.withTerrain(plain, false), NavDisplayLayout.Frame.SQUARE, 1).stream()
                .anyMatch(p -> p.color() == NavDisplayLayout.TERRAIN_GREEN_NIGHT));
    }

    @Test
    void theTerrainMapNeedsAHeadingAndStaysOffTheRose() {
        var noHeading = new NavDisplayState(Status.NO_DATA, Mode.ARC, false, 125, 0, List.of(), Double.NaN,
                Double.NaN, 25, Double.NaN, Double.NaN);
        assertEquals(0, draw(NavDisplayMock.withTerrain(noHeading, false)).stream()
                .filter(p -> p.color() == NavDisplayLayout.TERRAIN_GREEN).count());
        assertEquals(0, draw(NavDisplayMock.withTerrain(NavDisplayMock.rose(), false)).stream()
                .filter(p -> p.color() == NavDisplayLayout.TERRAIN_GREEN).count());
    }

    @Test
    void aTerrainAlertFlashesTheFrameRed() {
        var plain = NavDisplayMock.sample(Mode.ARC, false, 125);
        var on = NavDisplayMock.withTerrain(plain, true);
        var off = on.withTerrain(new NavTerrainView(on.terrain().grid(), NavDisplayMock.X, NavDisplayMock.Z,
                NavDisplayMock.ALTITUDE, true, false));
        long onRed = draw(on).stream().filter(p -> p.color() == NavDisplayLayout.RED).count();
        long offRed = draw(off).stream().filter(p -> p.color() == NavDisplayLayout.RED).count();
        assertEquals(4, onRed - offRed, "four sides of the frame");
        var popped = plain.poppedUp(125);
        assertEquals(Mode.ARC, NavDisplayMock.rose().poppedUp(125).mode());
        assertFalse(NavDisplayMock.sample(Mode.ARC, true, 1000).poppedUp(125).northUp());
        assertEquals(125, popped.rangeBlocks());
    }

    @Test
    void noHeadingShowsTheRedFlagAndNoBrass() {
        var flagged = draw(NavDisplayState.NO_DATA);
        assertTrue(flagged.stream().anyMatch(p -> p.color() == NavDisplayLayout.RED));
        assertTrue(flagged.stream().anyMatch(p -> p.color() == NavDisplayLayout.AMBER), "amber --- in the heading box");
        assertFalse(draw(NavDisplayMock.rose()).stream().anyMatch(p -> p.color() == NavDisplayLayout.RED));
    }

    @Test
    void withoutACourseThereIsNoPointerOrCdi() {
        long withCourse = draw(NavDisplayMock.rose()).stream().filter(p -> p.color() == NavDisplayLayout.BRASS).count();
        var state = NavDisplayMock.rose();
        long without = draw(with(state, state.heading(), Double.NaN, Double.NaN)).stream()
                .filter(p -> p.color() == NavDisplayLayout.BRASS).count();
        assertTrue(withCourse >= without + 4, withCourse + " vs " + without);
    }

    @Test
    void theDeviationBarSitsLeftWhenTheAircraftIsRightOfCourse() {
        // Course and heading north: the pointer is vertical, so the bar's centre x is the deviation.
        var base = NavDisplayMock.rose();
        assertTrue(barX(with(base, 0, 0, 50)) < -1, "right of course: bar left (fly left)");
        assertTrue(barX(with(base, 0, 0, -50)) > 1, "left of course: bar right");
        assertEquals(0, barX(with(base, 0, 0, 0)), 0.05);
        // Saturates at five dots.
        assertEquals(barX(with(base, 0, 0, 500)), barX(with(base, 0, 0, 5000)), 1e-4);
    }

    /** Centre x of the brass bar 10 DP tall that crosses the centre (the deviation bar). */
    private static float barX(NavDisplayState state) {
        float dp = NavDisplayLayout.DP;
        for (var p : draw(state)) {
            if (p.color() != NavDisplayLayout.BRASS || p.xy().length != 8) continue;
            float y0 = Float.MAX_VALUE, y1 = -Float.MAX_VALUE;
            for (int i = 1; i < 8; i += 2) { y0 = Math.min(y0, p.xy()[i]); y1 = Math.max(y1, p.xy()[i]); }
            if (Math.abs(y1 - y0 - 10 * dp) < 1e-3 && Math.abs(p.cy()) < 1e-3) return p.cx();
        }
        throw new AssertionError("no deviation bar");
    }

    @Test
    void arcProjectsTheActiveWaypointInScaleAndDirection() {
        // Active waypoint 500 blocks dead ahead on a 1000 range: halfway up the arc.
        var ahead = new NavDisplayState(Status.OK, Mode.ARC, false, 1000, 30,
                List.of(new Waypoint("A", 30, 500, true)), Double.NaN, Double.NaN, 25, 10, 50);
        var diamond = activeDiamond(ahead);
        float dp = NavDisplayLayout.DP, cy = -24 + 3.5f, r = 40;
        assertEquals(0, diamond.cx(), 1e-3);
        assertEquals((cy + r / 2) * dp, diamond.cy(), 1e-3);
        // 90 degrees right of the nose, closer: on the right.
        var right = new NavDisplayState(Status.OK, Mode.ARC, false, 1000, 30,
                List.of(new Waypoint("A", 120, 200, true)), Double.NaN, Double.NaN, 25, 10, 50);
        assertEquals(200.0 / 1000 * r * dp, activeDiamond(right).cx(), 1e-3);
        // North Up: a waypoint due east sits right of the centre whatever the heading.
        var northUp = new NavDisplayState(Status.OK, Mode.ARC, true, 1000, 200,
                List.of(new Waypoint("A", 90, 500, true)), Double.NaN, Double.NaN, 25, 10, 50);
        var east = activeDiamond(northUp);
        assertTrue(east.cx() > 0);
        assertEquals(0, east.cy(), 1e-3);
    }

    /** The brass diamond of the active waypoint: the four-point brass polygon that is not on the card's rim. */
    private static Polygon activeDiamond(NavDisplayState state) {
        for (var p : draw(state)) {
            if (p.color() != NavDisplayLayout.BRASS || p.xy().length != 8) continue;
            float[] xy = p.xy();
            // A diamond: its points share x or y in pairs (top/bottom, left/right).
            if (Math.abs(xy[0] - xy[4]) < 1e-4 && Math.abs(xy[3] - xy[7]) < 1e-4 && Math.abs(xy[1] - xy[5]) > 0.5f) {
                return p;
            }
        }
        throw new AssertionError("no active waypoint diamond");
    }

    @Test
    void readingsAreFormattedForTheCorners() {
        assertEquals("005", NavDisplayLayout.heading(5.4));
        assertEquals("000", NavDisplayLayout.heading(359.6));
        assertEquals("620", NavDisplayLayout.distance(620.2));
        assertEquals("1.2K", NavDisplayLayout.distance(1234));
        assertEquals("---", NavDisplayLayout.distance(Double.NaN));
        assertEquals("3:07", NavDisplayLayout.eta(187));
        assertEquals("--:--", NavDisplayLayout.eta(Double.NaN));
        assertEquals("--:--", NavDisplayLayout.eta(Double.POSITIVE_INFINITY));
        assertEquals(">99M", NavDisplayLayout.eta(6000));
        assertEquals("PISTA", NavDisplayLayout.name("Pista", 8));
        assertEquals("TORRE", NavDisplayLayout.name("torre_norte", 5));
        assertEquals("---", NavDisplayLayout.name("", 8));
        assertEquals("N", NavDisplayLayout.cardinal(360));
        assertEquals("12", NavDisplayLayout.cardinal(120));
    }

    @Test
    void everyCharacterOfTheReadingsHasAGlyph() {
        for (char ch : "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789:.->+/bs".toCharArray()) {
            assertNotNull(AttitudeDisplayLayout.Glyphs.rows(ch), "glyph " + ch);
        }
    }

    @Test
    void nightSwapsTheLensAndTheMarks() {
        var day = draw(NavDisplayMock.rose(), NavDisplayLayout.Frame.SQUARE, 0);
        var night = draw(NavDisplayMock.rose(), NavDisplayLayout.Frame.SQUARE, 1);
        assertEquals(NavDisplayLayout.LENS, day.get(0).color());
        assertEquals(NavDisplayLayout.LENS_NIGHT, night.get(0).color());
        assertTrue(day.stream().anyMatch(p -> p.color() == NavDisplayLayout.MARK));
        assertTrue(night.stream().anyMatch(p -> p.color() == NavDisplayLayout.MARK_NIGHT));
        // The lead outline of the brass and cream symbols stays at night; the card's own marks do not.
        long dayLead = day.stream().filter(p -> p.color() == NavDisplayLayout.MARK).count();
        long nightLead = night.stream().filter(p -> p.color() == NavDisplayLayout.MARK).count();
        assertTrue(nightLead < dayLead / 2, nightLead + " lead polygons at night vs " + dayLead + " by day");
    }

    /**
     * Review sheet for blockbench/navigation-display-module: set FBI_WRITE_ND_PREVIEW to the PNG path. Rows: 2x2 by
     * day (ROSE, ARC, ARC North Up, no data), 2x2 at night, 3x3 by day, 3x3 at night.
     */
    @Test
    void writesThePreviewWhenAsked() throws Exception {
        String target = System.getenv("FBI_WRITE_ND_PREVIEW");
        if (target == null) return;
        var states = new NavDisplayState[]{NavDisplayMock.rose(), NavDisplayMock.sample(Mode.ARC, false, 1000),
                NavDisplayMock.sample(Mode.ARC, true, 1000), NavDisplayState.NO_DATA};
        writePreview(target, states);
    }

    /** The terrain map: ARC at 125 and 250, North Up at 125, and the alert frame; same rows as the main preview. */
    @Test
    void writesTheTerrainPreviewWhenAsked() throws Exception {
        String target = System.getenv("FBI_WRITE_ND_TAWS_PREVIEW");
        if (target == null) return;
        var states = new NavDisplayState[]{
                NavDisplayMock.withTerrain(NavDisplayMock.sample(Mode.ARC, false, 125), false),
                NavDisplayMock.withTerrain(NavDisplayMock.sample(Mode.ARC, false, 250), false),
                NavDisplayMock.withTerrain(NavDisplayMock.sample(Mode.ARC, true, 125), false),
                NavDisplayMock.withTerrain(NavDisplayMock.sample(Mode.ARC, false, 125), true)};
        writePreview(target, states);
    }

    private static void writePreview(String target, NavDisplayState[] states) throws Exception {
        var frames = new NavDisplayLayout.Frame[]{NavDisplayLayout.Frame.SQUARE, NavDisplayLayout.Frame.SQUARE,
                NavDisplayLayout.Frame.WIDE, NavDisplayLayout.Frame.WIDE};
        float[] nights = {0, 1, 0, 1};
        int scale = 32, gap = 24, cellW = (int) (18 * scale), cellH = (int) (15 * scale);
        var image = new BufferedImage(gap + states.length * (cellW + gap), gap + frames.length * (cellH + gap),
                BufferedImage.TYPE_INT_RGB);
        var g = image.createGraphics();
        g.setColor(new Color(0x303030));
        g.fillRect(0, 0, image.getWidth(), image.getHeight());
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        for (int row = 0; row < frames.length; row++) {
            var frame = frames[row];
            for (int column = 0; column < states.length; column++) {
                int ox = gap + column * (cellW + gap) + cellW / 2, oy = gap + row * (cellH + gap) + cellH / 2;
                NavDisplayLayout.build((color, xy, count) -> {
                    int[] px = new int[count], py = new int[count];
                    for (int k = 0; k < count; k++) {
                        px[k] = ox + Math.round(xy[k * 2] * scale);
                        py[k] = oy - Math.round(xy[k * 2 + 1] * scale);
                    }
                    g.setColor(new Color(color));
                    g.fillPolygon(px, py, count);
                }, states[column], nights[row], frame);
            }
        }
        g.dispose();
        var out = new File(target);
        assertTrue(ImageIO.write(image, "png", out), out.getAbsolutePath());
    }
}
