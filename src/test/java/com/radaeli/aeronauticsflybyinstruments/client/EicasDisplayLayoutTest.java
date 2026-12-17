package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasWidgetType;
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

/** The EICAS display (docs/eicas-plan.md §6.3): primitives inside the lens, INOP, NO COMPUTER, day and night. */
class EicasDisplayLayoutTest {
    private record Polygon(int color, float[] xy) {}

    private static List<Polygon> draw(EicasDisplayLayout.Frame frame, EicasView view, int slotsW, int slotsH,
                                      float night, boolean blink) {
        var out = new ArrayList<Polygon>();
        EicasDisplayLayout.build((color, xy, count) -> out.add(new Polygon(color, Arrays.copyOf(xy, count * 2))),
                frame, view.content(slotsW, slotsH), night, blink);
        return out;
    }

    private static final EicasDisplayLayout.Frame TILE = EicasDisplayLayout.Frame.ofUnits(4, 4),
            WIDE = EicasDisplayLayout.Frame.ofUnits(12, 8), SQUARE = EicasDisplayLayout.Frame.ofUnits(8, 8),
            BIG = EicasDisplayLayout.Frame.ofUnits(28, 18);

    @Test
    void everyPrimitiveStaysOnTheLens() {
        for (var c : List.of(new Object[]{TILE, EicasDisplayMock.tile1x1(), 2, 2},
                new Object[]{WIDE, EicasDisplayMock.engines3x2(), 6, 4},
                new Object[]{SQUARE, EicasDisplayMock.noComputer2x2(), 4, 4},
                new Object[]{BIG, EicasDisplayMock.engines6x4(), 12, 8})) {
            var frame = (EicasDisplayLayout.Frame) c[0];
            for (var p : draw(frame, (EicasView) c[1], (int) c[2], (int) c[3], 0, true)) {
                for (int i = 0; i < p.xy().length; i += 2) {
                    assertTrue(Math.abs(p.xy()[i]) <= frame.width() / 2 + 1e-3, "x inside");
                    assertTrue(Math.abs(p.xy()[i + 1]) <= frame.height() / 2 + 1e-3, "y inside");
                }
            }
        }
    }

    @Test
    void lensFollowsTheNightButPanelsStay() {
        var day = draw(TILE, EicasDisplayMock.tile1x1(), 2, 2, 0, false);
        var night = draw(TILE, EicasDisplayMock.tile1x1(), 2, 2, 1, false);
        assertTrue(day.stream().anyMatch(p -> p.color() == EicasDisplayLayout.LENS));
        assertTrue(night.stream().anyMatch(p -> p.color() == EicasDisplayLayout.LENS_NIGHT));
        assertTrue(night.stream().anyMatch(p -> p.color() == EicasDisplayLayout.PANEL));
    }

    @Test
    void missingDataShowsARedFlagAndNoComputerReplacesTheList() {
        assertTrue(draw(TILE, EicasDisplayMock.tile1x1(), 2, 2, 0, false).stream()
                .anyMatch(p -> p.color() == EicasDisplayLayout.RED), "INOP flag");
        var none = draw(SQUARE, EicasDisplayMock.noComputer2x2(), 4, 4, 0, false);
        assertTrue(none.stream().anyMatch(p -> p.color() == EicasDisplayLayout.RED), "NO COMPUTER flag");
    }

    @Test
    void tabsShowOnTallScreensAndAnswerClicks() {
        var view = EicasDisplayMock.engines3x2();
        var header = view.content(6, 4).header();
        assertTrue(EicasDisplayLayout.showsTabs(WIDE, header));
        assertFalse(EicasDisplayLayout.showsTabs(TILE, EicasDisplayMock.tile1x1().content(2, 2).header()));
        float[] second = EicasDisplayLayout.tab(WIDE, header, 1);
        assertEquals(1, EicasDisplayLayout.tabAt(WIDE, header, (second[0] + second[2]) / 2, 4));
        assertEquals(-1, EicasDisplayLayout.tabAt(WIDE, header, 10, 50));
        assertArrayEquals(new int[]{0, 0}, EicasDisplayLayout.slotAt(WIDE, header, 6, 4, 3, 12));
    }

    @Test
    void figuresStayShort() {
        assertEquals("16000", EicasFormat.figures(16000, 0));
        assertEquals("123K", EicasFormat.figures(123456, 0));
        assertEquals("1.5M", EicasFormat.figures(1_500_000, 0));
        assertEquals("8.50", EicasFormat.figures(8.5, 2));
        assertEquals("----", EicasFormat.print(EicasDisplayMock.NO_DATA, "auto", 0).figures());
        var p = EicasFormat.print(EicasDisplayMock.fluid("F", 0.5f, 0), EicasFormat.BUCKETS, 1);
        assertEquals("8.0", p.figures());
        assertEquals("B", p.unit());
        // kFE does not apply to a fluid: back to the source unit.
        assertEquals("MB", EicasFormat.print(EicasDisplayMock.fluid("F", 0.5f, 0), EicasFormat.KILO_FE, 0).unit());
    }

    @Test
    void everyPaletteThumbnailDraws() {
        for (var type : EicasWidgetType.values()) {
            var frame = EicasDisplayLayout.Frame.ofUnits(type.defaultW() * 2, type.defaultH() * 2);
            assertFalse(draw(frame, EicasDisplayMock.thumbnail(type), type.defaultW(), type.defaultH(), 0, true)
                    .isEmpty(), type.id());
        }
    }

    /**
     * Review sheet for blockbench/eicas-screen-tile: set FBI_WRITE_EICAS_PREVIEW to the PNG path. Rows day and night;
     * columns the lone 1x1 tile, a 3 x 2 engines page, a 2 x 2 screen without computer, then the 6 x 4 screen and the
     * palette thumbnails.
     */
    @Test
    void writesThePreviewWhenAsked() throws Exception {
        String target = System.getenv("FBI_WRITE_EICAS_PREVIEW");
        if (target == null) return;
        int scale = 4, gap = 24;
        int width = gap + (int) (BIG.width() * scale) + gap;
        int smallRow = (int) (WIDE.height() * scale);
        int height = gap + 2 * (smallRow + gap) + 4 * ((int) (BIG.height() * scale) + gap) + 2 * (100 + gap);
        var image = new BufferedImage(width * 2, height, BufferedImage.TYPE_INT_RGB);
        var g = image.createGraphics();
        g.setColor(new Color(0x303030));
        g.fillRect(0, 0, image.getWidth(), image.getHeight());
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        for (int n = 0; n < 2; n++) {
            float night = n;
            int x0 = n * width, y = gap;
            int x = x0 + gap;
            for (var c : List.of(new Object[]{TILE, EicasDisplayMock.tile1x1(), 2, 2},
                    new Object[]{WIDE, EicasDisplayMock.engines3x2(), 6, 4},
                    new Object[]{SQUARE, EicasDisplayMock.noComputer2x2(), 4, 4})) {
                var frame = (EicasDisplayLayout.Frame) c[0];
                paint(g, x, y, scale, frame, (EicasView) c[1], (int) c[2], (int) c[3], night);
                x += (int) (frame.width() * scale) + gap;
            }
            y += smallRow + gap;
            paint(g, x0 + gap, y, scale, BIG, EicasDisplayMock.engines6x4(), 12, 8, night);
            y += (int) (BIG.height() * scale) + gap;
            paint(g, x0 + gap, y, scale, BIG, EicasDisplayMock.scaling6x4(), 12, 8, night);
            y += (int) (BIG.height() * scale) + gap;
            x = x0 + gap;
            for (var type : EicasWidgetType.values()) {
                var frame = EicasDisplayLayout.Frame.ofUnits(type.defaultW() * 2, type.defaultH() * 2);
                paint(g, x, y, 2, frame, EicasDisplayMock.thumbnail(type), type.defaultW(), type.defaultH(), night);
                x += (int) (frame.width() * 2) + gap;
            }
        }
        g.dispose();
        var out = new File(target);
        assertTrue(ImageIO.write(image, "png", out), out.getAbsolutePath());
    }

    private static void paint(java.awt.Graphics2D g, int left, int top, int scale, EicasDisplayLayout.Frame frame,
                              EicasView view, int slotsW, int slotsH, float night) {
        int ox = left + (int) (frame.width() * scale / 2), oy = top + (int) (frame.height() * scale / 2);
        EicasDisplayLayout.build((color, xy, count) -> {
            int[] px = new int[count], py = new int[count];
            for (int k = 0; k < count; k++) {
                px[k] = ox + Math.round(xy[k * 2] * scale);
                py[k] = oy - Math.round(xy[k * 2 + 1] * scale);
            }
            g.setColor(new Color(color));
            g.fillPolygon(px, py, count);
        }, frame, view.content(slotsW, slotsH), night, true);
    }
}
