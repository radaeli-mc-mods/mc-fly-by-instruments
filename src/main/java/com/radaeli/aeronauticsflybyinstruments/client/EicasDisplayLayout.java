package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.client.AttitudeDisplayLayout.Canvas;
import com.radaeli.aeronauticsflybyinstruments.client.AttitudeDisplayLayout.Clip;
import com.radaeli.aeronauticsflybyinstruments.systems.EicasReading;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemSource;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasRanges;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData.Widget;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasWidgetType;

import java.util.List;
import java.util.Locale;

/**
 * Screen of the modular EICAS, pure and without game state, in the mould of {@link AltimeterDisplayLayout} (same 5 x 7
 * font, primitives, bezel and day/night lens), so the same code draws the lens in game, the editor's canvas and
 * palette, the review sheet and the unit tests (docs/eicas-plan.md §6.3).
 *
 * <p>Authored in display pixels ({@code DP}): 12 DP per model unit, the density of the 1x1 altimeter, so a 1x1 tile
 * (lens 4 x 4) is 48 x 48 DP and every screen size has slots of 24 to 28 DP; text is fixed at 0.5 / 0.75 / 1 DP per
 * font pixel and reads the same on every size. Output in DP, x right, y up, origin at the lens centre.
 *
 * <p>Look (study in blockbench/eicas-screen-tile, guide §9.4): the lens of the Attitude family (schematic blue by
 * day, slate at night) shows only as a 1 DP gap between the widgets, which sit on dark panels ({@code #20232A}) inside
 * a 1 DP bezel. Figures and marks in cream, captions muted, brass only for the arc pointer and the active page tab,
 * amber and red only for caution and warning. No data: a red {@code INOP} flag, never a frozen value.
 */
final class EicasDisplayLayout {
    /** Display pixels per model unit. */
    static final float DP_PER_UNIT = 12;
    static final int LENS = 0x9FB0E8, LENS_NIGHT = 0x464C5F;
    static final int CREAM = AttitudeDisplayLayout.CREAM, BRASS = AttitudeDisplayLayout.BRASS,
            LEAD = AttitudeDisplayLayout.OUTLINE, MUTED = AttitudeDisplayLayout.MUTED, AMBER = AttitudeDisplayLayout.AMBER,
            RED = AttitudeDisplayLayout.RED, BEZEL = AttitudeDisplayLayout.BEZEL, PANEL = AttitudeDisplayLayout.BAND,
            RULE = AttitudeDisplayLayout.RULE, TRACK = AttitudeDisplayLayout.PANEL;
    /** Font pixel sizes, DP. */
    static final float SMALL = 0.5f, MEDIUM = 0.75f, LARGE = 1;
    /** Page tabs strip, DP; drawn with 2+ pages on screens at least {@link #TABS_MIN_HEIGHT} tall. */
    static final float TABS_HEIGHT = 8, TABS_MIN_HEIGHT = 90;
    /** Arc sweep: from 8 o'clock round to 3 o'clock, clockwise from the top. */
    static final float ARC_START = -120, ARC_SWEEP = 210;

    /** The lens in DP. */
    record Frame(float width, float height) {
        /** Lens of a carcass-local lens rectangle in model units. */
        static Frame ofUnits(float width, float height) { return new Frame(width * DP_PER_UNIT, height * DP_PER_UNIT); }
    }

    /** A widget with the readings of its sources, in source order (missing ones as {@link EicasReading#NO_SOURCE}). */
    record Placed(Widget widget, List<EicasReading> readings) {
        EicasReading first() { return readings.isEmpty() ? EicasReading.NO_SOURCE : readings.get(0); }
    }

    /** One CAS message; {@code acknowledged} false shows it in inverse video, blinking. */
    record CasLine(String text, int severity, boolean acknowledged) {}

    /** What the CAS lists show: {@code computer} false draws the NO COMPUTER flag (plan §5.3). */
    record Cas(boolean computer, List<CasLine> lines, List<CasLine> gpws) {
        static final Cas NO_COMPUTER = new Cas(false, List.of(), List.of());
        static final Cas CLEAR = new Cas(true, List.of(), List.of());
    }

    /** The page header: names, the active page and the auto-page flag. */
    record Header(List<String> pages, int active, boolean autoPage) {
        static final Header SINGLE = new Header(List.of(""), 0, false);
    }

    /** Everything the screen draws. {@code slotsW x slotsH} is the slot grid after the screen's rotation. */
    record Content(int slotsW, int slotsH, Header header, List<Placed> widgets, Cas cas) {}

    private EicasDisplayLayout() {}

    /**
     * @param night 0 in full daylight, 1 at night: the lens blends, the panels stay
     * @param blink the blink phase of new CAS messages at this instant (the caller times it)
     */
    static void build(Canvas out, Frame frame, Content content, float night, boolean blink) {
        float hw = frame.width() / 2, hh = frame.height() / 2;
        var c = new Pen(new Clip(out, -hw, -hh, hw, hh), frame);
        int lens = AttitudeDisplayLayout.mix(LENS, LENS_NIGHT, Math.max(0, Math.min(1, night)));
        c.rect(BEZEL, 0, 0, frame.width(), frame.height());
        c.rect(lens, 1, 1, frame.width() - 1, frame.height() - 1);
        float top = header(c, frame, content.header());
        Grid grid = grid(frame, content.header(), content.slotsW(), content.slotsH());
        for (Placed placed : content.widgets()) {
            Widget w = placed.widget();
            float x0 = grid.x(w.x()), y0 = grid.y(w.y()), x1 = grid.x(w.x() + w.w()), y1 = grid.y(w.y() + w.h());
            widget(c.within(x0 + 0.5f, y0 + 0.5f, x1 - 0.5f, y1 - 0.5f), placed, content.cas(), blink);
        }
        if (top == 0) pageIndicator(c, frame, content.header());
    }

    // --- Grid and header -----------------------------------------------------------------------------------------

    /** Slot grid inside the lens (top-left origin, y down, DP): the 1 DP bezel and the tabs strip taken off. */
    record Grid(float left, float top, float slotW, float slotH) {
        float x(int slot) { return left + slot * slotW; }

        float y(int slot) { return top + slot * slotH; }
    }

    static boolean showsTabs(Frame frame, Header header) {
        return header.pages().size() >= 2 && frame.height() >= TABS_MIN_HEIGHT;
    }

    static Grid grid(Frame frame, Header header, int slotsW, int slotsH) {
        float top = 1 + (showsTabs(frame, header) ? TABS_HEIGHT : 0);
        return new Grid(1, top, (frame.width() - 2) / Math.max(1, slotsW),
                (frame.height() - 1 - top) / Math.max(1, slotsH));
    }

    /** The slot under a lens point (top-left origin, DP), or null outside the grid. */
    static int[] slotAt(Frame frame, Header header, int slotsW, int slotsH, float x, float y) {
        Grid g = grid(frame, header, slotsW, slotsH);
        int sx = (int) Math.floor((x - g.left()) / g.slotW()), sy = (int) Math.floor((y - g.top()) / g.slotH());
        return sx < 0 || sy < 0 || sx >= slotsW || sy >= slotsH ? null : new int[]{sx, sy};
    }

    /** Tab rectangle {x0, y0, x1, y1} of page {@code i} (top-left origin, DP). */
    static float[] tab(Frame frame, Header header, int i) {
        int n = header.pages().size();
        float left = 1, right = frame.width() - 1 - (header.autoPage() ? 14 : 0), w = (right - left) / n;
        return new float[]{left + i * w, 1, left + (i + 1) * w, 1 + TABS_HEIGHT};
    }

    /** The page tab under a lens point (top-left origin, DP), -1 elsewhere. */
    static int tabAt(Frame frame, Header header, float x, float y) {
        if (!showsTabs(frame, header)) return -1;
        for (int i = 0; i < header.pages().size(); i++) {
            float[] r = tab(frame, header, i);
            if (x >= r[0] && x < r[2] && y >= r[1] && y < r[3]) return i;
        }
        return -1;
    }

    /** Draws the tabs strip when it shows; returns its height. */
    private static float header(Pen c, Frame frame, Header header) {
        if (!showsTabs(frame, header)) return 0;
        c.rect(BEZEL, 1, 1, frame.width() - 1, 1 + TABS_HEIGHT);
        for (int i = 0; i < header.pages().size(); i++) {
            float[] r = tab(frame, header, i);
            boolean active = i == header.active();
            c.rect(active ? BRASS : PANEL, r[0] + 0.5f, r[1] + 0.5f, r[2] - 0.5f, r[3] - 0.5f);
            String name = name(header.pages().get(i), i);
            float pixel = AttitudeDisplayLayout.textWidth(name, MEDIUM) <= r[2] - r[0] - 3 ? MEDIUM : SMALL;
            c.text(fit(name, r[2] - r[0] - 2, pixel), (r[0] + r[2]) / 2, (r[1] + r[3]) / 2, pixel,
                    active ? LEAD : MUTED, 0);
        }
        if (header.autoPage()) {
            float x0 = frame.width() - 14.5f;
            c.rect(PANEL, x0, 1.5f, frame.width() - 1.5f, TABS_HEIGHT + 0.5f);
            c.text("AUTO", (x0 + frame.width() - 1.5f) / 2, 1 + TABS_HEIGHT / 2, SMALL, CREAM, 0);
        }
        return TABS_HEIGHT;
    }

    /** Low screens with 2+ pages: "2/3" in a small box at the top right corner, over the widgets. */
    private static void pageIndicator(Pen c, Frame frame, Header header) {
        if (header.pages().size() < 2) return;
        String text = (header.active() + 1) + "/" + header.pages().size();
        float w = AttitudeDisplayLayout.textWidth(text, SMALL) + 2, x1 = frame.width() - 1.5f;
        c.rect(BEZEL, x1 - w - 0.5f, 1, x1 + 0.5f, 6.5f);
        c.rect(header.autoPage() ? BRASS : PANEL, x1 - w, 1.5f, x1, 6);
        c.text(text, x1 - w / 2, 3.75f, SMALL, header.autoPage() ? LEAD : CREAM, 0);
    }

    static String name(String page, int index) {
        return page == null || page.isBlank() ? "P" + (index + 1) : page.toUpperCase(Locale.ROOT);
    }

    // --- Widgets -------------------------------------------------------------------------------------------------

    private static void widget(Pen c, Placed placed, Cas cas, boolean blink) {
        Widget w = placed.widget();
        EicasWidgetType type = w.kind();
        if (type == null || w.hidden()) return;
        c.rect(PANEL, 0, 0, c.w, c.h);
        float s = scale(w);
        switch (type) {
            case READOUT -> readout(c, w, placed.first(), s);
            case BAR -> bar(c, w, placed.first(), s);
            case ARC -> arc(c, w, placed.first(), s);
            case BAR_GROUP -> barGroup(c, w, placed.readings(), s);
            case CAS -> cas(c, w, cas, blink, s);
            case LABEL -> label(c, w, s);
        }
    }

    /** Most an auto-sized widget grows its text and marks over its design size. */
    static final float MAX_AUTO = 2.5f;

    /**
     * Size factor of a widget's text and marks over its design size (the type's default size): the widget's own
     * percent when set, otherwise how much larger than the default it is on its smaller side, from 1 to
     * {@link #MAX_AUTO}. The CAS list grows by rows instead, so it stays at 1 unless set.
     */
    static float scale(Widget w) {
        if (w.scale() > 0) return w.scale() / 100f;
        EicasWidgetType type = w.kind();
        if (type == null || type == EicasWidgetType.CAS) return 1;
        float grow = Math.min((float) w.w() / type.defaultW(), (float) w.h() / type.defaultH());
        return Math.max(1, Math.min(MAX_AUTO, grow));
    }

    static int severityColor(int severity, int normal) {
        return severity >= 3 ? RED : severity >= 2 ? AMBER : normal;
    }

    /** Caption at the top left in small muted capitals; returns the height it takes. */
    private static float caption(Pen c, String text, float s) {
        if (text.isEmpty()) return 1;
        c.text(fit(text, c.w - 3, SMALL * s), 1.5f, 3.25f * s, SMALL * s, MUTED, -1);
        return 5.5f * s;
    }

    private static void inop(Pen c, float cx, float cy, float s) {
        float pixel = Math.min(SMALL * s, (c.w - 2) / (AttitudeDisplayLayout.textWidth("INOP", 1) + 2));
        c.flag("INOP", cx, cy, RED, CREAM, Math.max(0.35f, pixel));
    }

    /**
     * The value fills the room left under the caption: auto keeps a margin around it and stops at 3 DP pixels; a set
     * size asks for that many times the design's 1 DP pixel and still shrinks to fit.
     */
    private static void readout(Pen c, Widget w, EicasReading r, float s) {
        float top = caption(c, EicasFormat.caption(w.label(), r), s);
        float cy = top + (c.h - top) / 2;
        if (!r.ok()) { inop(c, c.w / 2, cy, s); return; }
        var p = EicasFormat.print(r, w.unit(), w.decimals());
        int color = severityColor(w.ranges().severity(r), CREAM);
        float room = c.w - 3;
        float fitW = room / Math.max(1, AttitudeDisplayLayout.textWidth(p.figures(), 1));
        // The unit follows the value (two fifths of it, never under the caption size); first guess at caption size.
        float unitPixel = SMALL * s, pixel = 0;
        for (int pass = 0; pass < 2; pass++) {
            float unitH = p.unit().isEmpty() ? 0 : 7 * unitPixel + 1;
            float fitH = (c.h - top - unitH - 1) / 7;
            pixel = w.scale() > 0 ? Math.min(LARGE * s, Math.min(fitW, fitH)) : Math.min(3, Math.min(fitW, fitH * 0.75f));
            pixel = Math.max(SMALL, (float) Math.floor(pixel * 4) / 4);
            unitPixel = Math.max(SMALL * s, (float) Math.floor(pixel * 0.4f * 4) / 4);
        }
        float unitH = p.unit().isEmpty() ? 0 : 7 * unitPixel + 1;
        float valueY = cy - unitH / 2;
        if (color != CREAM) {
            float tw = AttitudeDisplayLayout.textWidth(p.figures(), pixel);
            c.rect(BEZEL, c.w - 1.5f - tw - 1, valueY - 3.5f * pixel - 1, c.w - 0.5f, valueY + 3.5f * pixel + 1);
        }
        c.text(fit(p.figures(), room, pixel), c.w - 1.5f, valueY, pixel, color, 1);
        if (!p.unit().isEmpty()) {
            c.text(fit(p.unit(), room, unitPixel), c.w - 1.5f, valueY + 3.5f * pixel + 1 + 3.5f * unitPixel, unitPixel,
                    MUTED, 1);
        }
    }

    private static void bar(Pen c, Widget w, EicasReading r, float s) {
        float top = caption(c, EicasFormat.caption(w.label(), r), s);
        boolean ok = r.ok();
        int severity = ok ? w.ranges().severity(r) : 0;
        var p = EicasFormat.print(r, w.unit(), w.decimals());
        float text = SMALL * s;
        if (w.vertical()) {
            boolean value = c.h - top >= 10.5f + 5.5f * s;
            float bottom = c.h - (value ? 5.5f * s : 1.5f), bw = Math.min(6 * s, c.w * 0.4f), x0 = (c.w - bw) / 2;
            track(c, x0, top + 0.5f, x0 + bw, bottom, true, r, w.ranges(), severity);
            if (!ok) inop(c, c.w / 2, (top + bottom) / 2, s);
            if (value && ok) c.text(fit(p.figures(), c.w - 2, text), c.w / 2, c.h - 3.25f * s, text,
                    severityColor(severity, CREAM), 0);
        } else {
            float valueW = AttitudeDisplayLayout.textWidth("0000", text) + 1.5f;
            boolean value = c.w >= 8 + valueW;
            if (!value) valueW = 0;
            float right = c.w - 1.5f, y0 = top + 0.5f, y1 = Math.min(c.h - 1.5f, y0 + 6 * s);
            track(c, 1.5f, y0, right - valueW, y1, false, r, w.ranges(), severity);
            if (!ok) inop(c, c.w / 2, (y0 + y1) / 2, s);
            if (value && ok) c.text(fit(p.figures(), valueW, text), right, (y0 + y1) / 2, text,
                    severityColor(severity, CREAM), 1);
        }
    }

    /** A bar track with its fill and the custom range marks; stress above 1 caps the end in red. */
    private static void track(Pen c, float x0, float y0, float x1, float y1, boolean vertical, EicasReading r,
                              EicasRanges ranges, int severity) {
        c.rect(BEZEL, x0 - 0.5f, y0 - 0.5f, x1 + 0.5f, y1 + 0.5f);
        c.rect(TRACK, x0, y0, x1, y1);
        if (r.ok()) {
            float f = Math.min(1, r.ratio());
            int color = severityColor(severity, CREAM);
            if (vertical) c.rect(color, x0, y1 - (y1 - y0) * f, x1, y1);
            else c.rect(color, x0, y0, x0 + (x1 - x0) * f, y1);
            if (r.ratio() > 1) {
                if (vertical) c.rect(RED, x0 - 0.5f, y0 - 0.5f, x1 + 0.5f, y0 + 1);
                else c.rect(RED, x1 - 1, y0 - 0.5f, x1 + 0.5f, y1 + 0.5f);
            }
        }
        if (ranges.mode() == EicasRanges.Mode.CUSTOM) {
            mark(c, x0, y0, x1, y1, vertical, ranges.cautionPercent() / 100f, AMBER);
            mark(c, x0, y0, x1, y1, vertical, ranges.warningPercent() / 100f, RED);
        }
    }

    private static void mark(Pen c, float x0, float y0, float x1, float y1, boolean vertical, float at, int color) {
        if (vertical) {
            float y = y1 - (y1 - y0) * at;
            c.rect(color, x0 - 1.5f, y - 0.5f, x0 - 0.5f, y + 0.5f);
            c.rect(color, x1 + 0.5f, y - 0.5f, x1 + 1.5f, y + 0.5f);
        } else {
            float x = x0 + (x1 - x0) * at;
            c.rect(color, x - 0.5f, y0 - 1.5f, x + 0.5f, y0 - 0.5f);
            c.rect(color, x - 0.5f, y1 + 0.5f, x + 0.5f, y1 + 1.5f);
        }
    }

    /** N1-style dial: 210 degree track, filled sector up to the value, brass pointer, digital box under the hub. */
    private static void arc(Pen c, Widget w, EicasReading r, float s) {
        float top = caption(c, EicasFormat.caption(w.label(), r), s);
        boolean stress = SystemSource.STRESS.equals(r.kind());
        float full = stress ? 1.25f : 1;
        float text = MEDIUM * s, box = 8.5f * s;
        float radius = Math.max(4, Math.min(c.w - 4, (c.h - top - box) * 1.25f) / 2 - 1);
        float cx = c.w / 2, cy = top + radius + 1;
        int severity = r.ok() ? w.ranges().severity(r) : 0;
        int color = severityColor(severity, CREAM);
        float value = r.ok() ? Math.min(full, r.ratio()) / full : 0;
        float line = Math.min(s, 2);
        if (r.ok() && value > 0) c.sector(TRACK, cx, cy, radius - 0.75f * line, ARC_START, ARC_START + ARC_SWEEP * value);
        c.ring(BEZEL, cx, cy, radius, 1.25f * line, ARC_START, ARC_START + ARC_SWEEP);
        c.ring(CREAM, cx, cy, radius, 0.75f * line, ARC_START, ARC_START + ARC_SWEEP);
        // Ranges on the outside of the track: custom thresholds, or the 1.0 redline of a stress scale.
        if (w.ranges().mode() == EicasRanges.Mode.CUSTOM) {
            EicasRanges g = w.ranges();
            float caution = g.cautionPercent() / 100f / full, warning = g.warningPercent() / 100f / full;
            float band = radius + line;
            if (g.inverted()) {
                c.ring(AMBER, cx, cy, band, line, angle(caution), angle(warning));
                c.ring(RED, cx, cy, band, line, angle(warning), ARC_START + ARC_SWEEP);
            } else {
                c.ring(RED, cx, cy, band, line, ARC_START, angle(warning));
                c.ring(AMBER, cx, cy, band, line, angle(warning), angle(caution));
            }
        } else if (stress) {
            c.radial(RED, cx, cy, angle(1 / full), radius - 2 * line, radius + 1.5f * line, line);
        }
        if (r.ok()) {
            c.radial(LEAD, cx, cy, angle(value), 0, radius - 0.25f, 1.6f * line);
            c.radial(BRASS, cx, cy, angle(value), 0, radius - 0.75f * line, line);
            c.disc(LEAD, cx, cy, 1.2f * line);
        }
        // Digital box: right of the hub, under the 3 o'clock end, like the EICAS N1 readout.
        float by = Math.min(c.h - box / 2 - 1, cy + radius * 0.45f + box / 2);
        if (!r.ok()) { inop(c, cx, by, s); return; }
        var p = EicasFormat.print(r, w.unit(), w.decimals());
        float bw = Math.min(c.w - 3, AttitudeDisplayLayout.textWidth("00000", text) + 2);
        float bx1 = Math.min(c.w - 1.5f, cx + radius), bx0 = bx1 - bw;
        c.rect(color == CREAM ? BEZEL : color, bx0 - 0.5f, by - box / 2, bx1 + 0.5f, by + box / 2);
        c.rect(PANEL, bx0, by - box / 2 + 0.5f, bx1, by + box / 2 - 0.5f);
        c.text(fit(p.figures(), bw - 1, text), bx1 - 1, by, text, color, 1);
    }

    /** Clockwise-from-top angle of a 0..1 fraction of the sweep. */
    static float angle(float fraction) {
        return ARC_START + ARC_SWEEP * Math.max(0, Math.min(1, fraction));
    }

    private static void barGroup(Pen c, Widget w, List<EicasReading> readings, float s) {
        float top = caption(c, w.label().toUpperCase(Locale.ROOT), s);
        int n = Math.max(1, readings.size());
        List<String> subs = w.subLabels();
        float text = SMALL * s;
        boolean labels = c.h - top >= 12.5f + 5.5f * s;
        if (w.vertical()) {
            float cell = (c.w - 2) / n, bottom = c.h - (labels ? 5.5f * s : 1.5f);
            for (int i = 0; i < readings.size(); i++) {
                EicasReading r = readings.get(i);
                float bw = Math.max(1.5f, Math.min(6 * s, cell * 0.5f)), x0 = 1 + i * cell + (cell - bw) / 2;
                int severity = r.ok() ? w.ranges().severity(r) : 0;
                track(c, x0, top + 0.5f, x0 + bw, bottom, true, r, w.ranges(), severity);
                if (!r.ok()) c.text("X", x0 + bw / 2, (top + bottom) / 2, text, RED, 0);
                if (labels) {
                    String sub = i < subs.size() && !subs.get(i).isBlank() ? subs.get(i)
                            : EicasFormat.caption("", r);
                    c.text(fit(sub.toUpperCase(Locale.ROOT), cell - 0.5f, text), 1 + (i + 0.5f) * cell,
                            c.h - 3.25f * s, text, severityColor(severity, MUTED), 0);
                }
            }
        } else {
            float labelW = labels ? AttitudeDisplayLayout.textWidth("0000", text) + 2 : 0;
            float row = (c.h - top - 1) / n;
            for (int i = 0; i < readings.size(); i++) {
                EicasReading r = readings.get(i);
                float bh = Math.max(1.5f, Math.min(5 * s, row * 0.55f)), y0 = top + i * row + (row - bh) / 2;
                int severity = r.ok() ? w.ranges().severity(r) : 0;
                track(c, 1.5f + labelW, y0, c.w - 1.5f, y0 + bh, false, r, w.ranges(), severity);
                if (labels) {
                    String sub = i < subs.size() && !subs.get(i).isBlank() ? subs.get(i) : EicasFormat.caption("", r);
                    c.text(fit(sub.toUpperCase(Locale.ROOT), labelW - 1, text), 1.5f, y0 + bh / 2, text,
                            severityColor(severity, MUTED), -1);
                }
            }
        }
    }

    /** The CAS list: GPWS on top (red) when included, then the systems messages; "+N" when they overflow. */
    private static void cas(Pen c, Widget w, Cas cas, boolean blink, float s) {
        if (!cas.computer()) {
            float pixel = Math.min(SMALL * s, (c.w - 3) / AttitudeDisplayLayout.textWidth("NO COMPUTER", 1));
            c.flag("NO COMPUTER", c.w / 2, c.h / 2, RED, CREAM, Math.max(0.35f, pixel));
            return;
        }
        var lines = new java.util.ArrayList<CasLine>();
        if (w.includeGpws()) lines.addAll(cas.gpws());
        lines.addAll(cas.lines());
        float pixel = c.w - 3 >= AttitudeDisplayLayout.textWidth("MMMMMMMMMMMM", MEDIUM * s) ? MEDIUM * s : SMALL * s;
        float lineH = 7 * pixel + 2.5f * Math.min(s, 2);
        int rows = Math.max(1, (int) ((c.h - 2) / lineH));
        boolean overflow = lines.size() > rows;
        int shown = overflow ? rows - 1 : lines.size();
        for (int i = 0; i < shown; i++) {
            CasLine line = lines.get(i);
            float y = 1 + i * lineH + lineH / 2;
            int color = severityColor(line.severity(), CREAM);
            String text = fit(line.text().toUpperCase(Locale.ROOT), c.w - 4, pixel);
            if (!line.acknowledged() && blink) {
                float tw = AttitudeDisplayLayout.textWidth(text, pixel);
                c.rect(color, 1, y - lineH / 2 + 0.5f, 1.5f + tw + 1.5f, y + lineH / 2 - 0.5f);
                c.text(text, 2, y, pixel, PANEL, -1);
            } else {
                c.text(text, 2, y, pixel, color, -1);
            }
        }
        if (overflow) {
            c.text("+" + (lines.size() - shown), 2, 1 + shown * lineH + lineH / 2, pixel, CREAM, -1);
        }
    }

    private static void label(Pen c, Widget w, float s) {
        String text = w.text().toUpperCase(Locale.ROOT);
        if (text.isBlank()) {
            float t = 0.25f * Math.min(s, 2);
            c.rect(MUTED, 1.5f, c.h / 2 - t, c.w - 1.5f, c.h / 2 + t);
            return;
        }
        // As large as asked, shrinking to the room (width and height) rather than cutting letters.
        float fitW = (c.w - 3) / Math.max(1, AttitudeDisplayLayout.textWidth(text, 1)), fitH = (c.h - 2) / 7;
        float pixel = Math.max(SMALL, Math.min(MEDIUM * s, Math.min(fitW, fitH)));
        c.text(fit(text, c.w - 2, pixel), c.w / 2, c.h / 2, pixel, CREAM, 0);
    }

    /** Cuts text to fit a width at a pixel size. */
    static String fit(String text, float width, float pixel) {
        String t = text;
        while (t.length() > 1 && AttitudeDisplayLayout.textWidth(t, pixel) > width) t = t.substring(0, t.length() - 1);
        return t;
    }

    // --- Pen: top-left origin, y down, DP, inside a rectangle of the lens; writes centred, y-up DP ----------------

    static final class Pen {
        final Canvas out;
        /** Lens half size, to flip into the centred y-up frame. */
        final float hw, hh;
        /** Origin of this pen in lens top-left coordinates, and its size. */
        final float ox, oy, w, h;

        Pen(Canvas out, Frame frame) {
            this(out, frame.width() / 2, frame.height() / 2, 0, 0, frame.width(), frame.height());
        }

        private Pen(Canvas out, float hw, float hh, float ox, float oy, float w, float h) {
            this.out = out;
            this.hw = hw;
            this.hh = hh;
            this.ox = ox;
            this.oy = oy;
            this.w = w;
            this.h = h;
        }

        /** A pen for a sub-rectangle (local coordinates), clipped to it. */
        Pen within(float x0, float y0, float x1, float y1) {
            float ax0 = ox + x0, ay0 = oy + y0, ax1 = ox + x1, ay1 = oy + y1;
            var clip = new Clip(out, ax0 - hw, hh - ay1, ax1 - hw, hh - ay0);
            return new Pen(clip, hw, hh, ax0, ay0, x1 - x0, y1 - y0);
        }

        float X(float x) { return ox + x - hw; }

        float Y(float y) { return hh - (oy + y); }

        void rect(int color, float x0, float y0, float x1, float y1) {
            AttitudeDisplayLayout.rect(out, color, X(x0), Y(y1), X(x1), Y(y0));
        }

        /** anchor -1 starts at x, 0 centres, 1 ends at x; glyphs centred on y. */
        void text(String text, float x, float y, float pixel, int color, int anchor) {
            AttitudeDisplayLayout.text(out, text, X(x), Y(y), pixel, color, 0, anchor, 0);
        }

        void flag(String label, float cx, float cy, int background, int foreground) {
            flag(label, cx, cy, background, foreground, SMALL);
        }

        void flag(String label, float cx, float cy, int background, int foreground, float pixel) {
            float fw = AttitudeDisplayLayout.textWidth(label, pixel) + 2 * pixel + 1, fh = 9 * pixel;
            rect(background, cx - fw / 2, cy - fh / 2, cx + fw / 2, cy + fh / 2);
            text(label, cx, cy, pixel, foreground, 0);
        }

        /** Point at {@code r} from (cx, cy), {@code degrees} clockwise from the top (local, y down). */
        private float px(float cx, double degrees, float r) { return cx + (float) Math.sin(Math.toRadians(degrees)) * r; }

        private float py(float cy, double degrees, float r) { return cy - (float) Math.cos(Math.toRadians(degrees)) * r; }

        void ring(int color, float cx, float cy, float r, float width, float from, float to) {
            double step = 6;
            for (double a = from; a < to - 1e-6; a += step) {
                double b = Math.min(to, a + step * 1.1);
                AttitudeDisplayLayout.line(out, color, X(px(cx, a, r)), Y(py(cy, a, r)), X(px(cx, b, r)),
                        Y(py(cy, b, r)), width);
            }
        }

        void sector(int color, float cx, float cy, float r, float from, float to) {
            double step = 6;
            for (double a = from; a < to - 1e-6; a += step) {
                double b = Math.min(to, a + step * 1.05);
                AttitudeDisplayLayout.tri(out, color, X(cx), Y(cy), X(px(cx, a, r)), Y(py(cy, a, r)),
                        X(px(cx, b, r)), Y(py(cy, b, r)));
            }
        }

        void radial(int color, float cx, float cy, float degrees, float r0, float r1, float width) {
            AttitudeDisplayLayout.line(out, color, X(px(cx, degrees, r0)), Y(py(cy, degrees, r0)),
                    X(px(cx, degrees, r1)), Y(py(cy, degrees, r1)), width);
        }

        void disc(int color, float cx, float cy, float r) {
            sector(color, cx, cy, r, 0, 360);
        }
    }
}
