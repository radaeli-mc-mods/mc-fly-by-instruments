package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.client.AttitudeDisplayLayout.Canvas;
import com.radaeli.aeronauticsflybyinstruments.client.AttitudeDisplayLayout.Clip;

import java.util.Locale;

/**
 * Geometry of the Navigation Display, pure and without game state, in the mould of {@link AttitudeDisplayLayout}
 * (same 5 x 7 font, primitives, bezel and day/night blend), so the same code draws the lens, the preview PNG and the
 * unit tests. Layout A2 "Corners" of {@code blockbench/navigation-display-module/proposals/studio-layouts.html}.
 *
 * <p>Drawn on a grid of display pixels ({@link #DP}) that is the same on both sizes: the 2x2 lens is 48 x 48 DP,
 * the 3x3 lens 72 x 60 DP (the room a bigger screen has goes into more DP, not bigger ones). Internally everything is
 * authored in DP, x right, y up, origin at the lens centre; {@link #build} scales it to layout units.
 *
 * <ul>
 *   <li><b>ROSE</b> (HSI): a compass card the size of the lens, turning with the heading, upright figures every 30
 *   degrees, the brass course pointer with the CDI bar (five dots a side), the bearing diamond on the rim, a fixed
 *   lubber triangle and the digital heading in a box under it, the aircraft in the middle.</li>
 *   <li><b>ARC</b> (map): the aircraft at the bottom, a 96 degree arc of the card with a dashed half-range ring,
 *   FMS waypoints drawn to scale (the active one in brass with its name) and the captured course line in brass.
 *   North Up centres the aircraft in a full card instead, turned to the heading.</li>
 *   <li><b>Terrain</b> (TAWS) under the map: dots coloured by how far below the aircraft the terrain is (green,
 *   amber, red at or above it), green ones sparser; with a terrain alert the bezel flashes red.</li>
 *   <li><b>Corners</b> on dark boxes so they read on the light day lens: 2x2 values only (GS top left, ETA top right,
 *   distance bottom left, range bottom right, the waypoint name under the aircraft on the rose); 3x3 a caption over
 *   each value (GS, WPT, DIST, ETA).</li>
 * </ul>
 * No heading: a red HDG flag, the heading box shows "---" and the card has no marks. No FMS: dashes in the corners.
 */
final class NavDisplayLayout {
    /** Layout units per display pixel (the {@link AttitudeDisplayLayout} grid). */
    static final float DP = AttitudeDisplayLayout.DP;
    /** Half the 2x2 lens in layout units, as {@link AttitudeDisplayLayout#HALF}. */
    static final float HALF = AttitudeDisplayLayout.HALF;

    /** Day lens (schematic blue) and its night slate; marks lead by day and cream at night. */
    static final int LENS = 0x9FB0E8, LENS_NIGHT = 0x3A3F50, MARK = 0x2B2D33, MARK_NIGHT = 0xF6EDD8,
            SUB = 0x4A5480, SUB_NIGHT = 0x8A90A6;
    static final int CREAM = AttitudeDisplayLayout.CREAM, BRASS = AttitudeDisplayLayout.BRASS,
            LEAD = AttitudeDisplayLayout.OUTLINE, MUTED = AttitudeDisplayLayout.MUTED, AMBER = AttitudeDisplayLayout.AMBER,
            RED = AttitudeDisplayLayout.RED, BEZEL = AttitudeDisplayLayout.BEZEL, FLAG_TEXT = 0xFFF2E6;
    /** How dark the corner boxes are over the lens (the study's 78% bezel). */
    static final float CORNER_SHADE = 0.78f;
    /** ARC: half the arc's span, degrees. */
    static final float ARC_HALF_DEGREES = 48;
    /** Terrain dots: green by day (darker, to read on the light lens) and at night; amber and red are shared. */
    static final int TERRAIN_GREEN = 0x2E7D32, TERRAIN_GREEN_NIGHT = 0x4CC764;

    /**
     * The lens in layout units, origin at its centre. {@code detailed}: the 3x3, with captions over the corner values
     * and the names of every waypoint on the map.
     */
    record Frame(float halfWidth, float halfHeight, boolean detailed) {
        /** 2x2 module: 48 x 48 DP on the 8 x 8 lens. */
        static final Frame SQUARE = new Frame(HALF, HALF, false);
        /** 3x3 module: 72 x 60 DP on the 12 x 10 lens (constant DP: 87% more room than the 2x2). */
        static final Frame WIDE = new Frame(36 * DP, 30 * DP, true);

        float widthDp() { return 2 * halfWidth / DP; }
        float heightDp() { return 2 * halfHeight / DP; }
    }

    private NavDisplayLayout() {}

    /** Daylight colours on the 2x2 lens. */
    static void build(Canvas out, NavDisplayState state) {
        build(out, state, 0, Frame.SQUARE);
    }

    /**
     * Draws on the lens {@code frame} describes; everything stays inside it.
     *
     * @param night 0 in full daylight, 1 at night: the lens blends, the marks switch halfway
     */
    static void build(Canvas out, NavDisplayState state, float night, Frame frame) {
        var c = new Clip(new Scaled(out), -frame.widthDp() / 2, -frame.heightDp() / 2, frame.widthDp() / 2,
                frame.heightDp() / 2);
        new Pass(c, state, night, frame).draw();
    }

    /** One build: the state, the colours of this light and the lens size in DP. */
    private static final class Pass {
        final Canvas c;
        final NavDisplayState s;
        final Frame frame;
        final boolean big, ok, arc;
        final float hw, hh;
        final int bg, mark, sub, green;

        Pass(Canvas c, NavDisplayState s, float night, Frame frame) {
            this.c = c;
            this.s = s;
            this.frame = frame;
            this.big = frame.detailed();
            this.ok = s.status() == NavDisplayState.Status.OK;
            this.arc = s.mode() == NavDisplayState.Mode.ARC;
            this.hw = frame.widthDp() / 2;
            this.hh = frame.heightDp() / 2;
            float t = Math.max(0, Math.min(1, night));
            this.bg = AttitudeDisplayLayout.mix(LENS, LENS_NIGHT, t);
            this.mark = t < 0.5f ? MARK : MARK_NIGHT;
            this.sub = t < 0.5f ? SUB : SUB_NIGHT;
            this.green = t < 0.5f ? TERRAIN_GREEN : TERRAIN_GREEN_NIGHT;
        }

        void draw() {
            rect(bg, -hw, -hh, hw, hh);
            if (arc && s.northUp()) northUpMap();
            else if (arc) arcMap();
            else rose();
            if (!ok) flag(0, -7);
            if (!(arc && s.northUp())) lubber(hh);
            headingBox(arc ? hh - 0.5f : hh - 4);
            corners();
            bezel();
        }

        // --- ROSE ---------------------------------------------------------------------------------------

        void rose() {
            float r = hh - 1.2f;
            card(0, 0, r, ok ? -s.heading() : 0, big ? 0.6f : 0.5f, 360);
            if (ok) {
                courseDeviation(0, 0, r - 1);
                bearingDiamond(0, 0, r - 1.5f);
            }
            aircraft(0, 0, 0);
            var active = s.active();
            if (!big && active != null) {
                String name = name(active.name(), 8);
                float w = textWidth(name, 0.5f) + 2, top = -r * 0.5f;
                rect(shade(), -w / 2, top - 4.6f, w / 2, top);
                text(name, 0, top - 0.6f - 1.75f, 0.5f, BRASS, 0);
            }
        }

        /**
         * A compass card: ticks every 5 degrees (every 10 on a small card), figures every 30 (N, E, S, W at the
         * cardinals), upright. {@code rotation} turns north from the top, clockwise; {@code span} below 360 keeps
         * only the part around the top. Without a heading only the ring is drawn.
         */
        void card(float cx, float cy, float r, double rotation, float labelPixel, float span) {
            if (!ok) {
                ring(sub, cx, cy, r, 0.7f, 0, 360, 0);
                return;
            }
            boolean fine = r >= 17;
            for (int d = 0; d < 360; d += 5) {
                double rel = wrap(d + rotation);
                if (span < 360 && Math.abs(rel) > span / 2) continue;
                if (!fine && d % 10 != 0) continue;
                float length = d % 30 == 0 ? 3 : d % 10 == 0 ? 2 : 1.2f;
                radial(mark, cx, cy, rel, r - length, r, d % 30 == 0 ? 1 : 0.6f);
            }
            for (int d = 0; d < 360; d += 30) {
                double rel = wrap(d + rotation);
                if (span < 360 && Math.abs(rel) > span / 2 - 6) continue;
                float rr = r - 4 - 3.5f * labelPixel;
                text(cardinal(d), cx + sin(rel) * rr, cy + cos(rel) * rr, labelPixel, mark, 0);
            }
        }

        /**
         * Course pointer (head, shaft and tail through the centre) turned to the captured course, the CDI dots across
         * it and the deviation bar between head and tail: right of course moves the bar left (fly toward it).
         */
        void courseDeviation(float cx, float cy, float r) {
            if (Double.isNaN(s.course()) || Double.isNaN(s.crossTrack())) return;
            double turn = Math.toRadians(s.course() - s.heading());
            int dots = r >= 17 ? 5 : 2;
            float spacing = r * 0.6f / dots;
            double perDot = s.blocksPerDot() > 0 ? s.blocksPerDot() : 25;
            float deviation = (float) Math.max(-5, Math.min(5, -s.crossTrack() / perDot));
            float offset = deviation / 5 * dots * spacing, length = r - 2;
            for (int i = 1; i <= dots; i++) for (int side = -1; side <= 1; side += 2) {
                float[] p = turn(side * i * spacing, 0, turn);
                ring(mark, cx + p[0], cy + p[1], 0.55f, 0.5f, 0, 360, 0);
            }
            for (int pass = 0; pass < 2; pass++) {
                int color = pass == 0 ? LEAD : BRASS;
                float g = pass == 0 ? 0.4f : 0;
                part(color, cx, cy, turn, -0.6f - g, 6 - g, 0.6f + g, length + g);              // shaft
                part(color, cx, cy, turn, -0.6f - g, -length - g, 0.6f + g, -6 + g);            // tail
                part(color, cx, cy, turn, offset - 0.6f - g, -5 - g, offset + 0.6f + g, 5 + g); // deviation bar
                float[] a = turn(0, length + 1.5f + g * 1.5f, turn), b = turn(2.1f + g, length - 1.6f - g, turn),
                        d = turn(-2.1f - g, length - 1.6f - g, turn);
                tri(color, cx + a[0], cy + a[1], cx + b[0], cy + b[1], cx + d[0], cy + d[1]);    // head
            }
        }

        /** An axis-aligned rectangle of the pointer's own frame, turned with it. */
        void part(int color, float cx, float cy, double turn, float x0, float y0, float x1, float y1) {
            float[] a = turn(x0, y0, turn), b = turn(x1, y0, turn), d = turn(x1, y1, turn), e = turn(x0, y1, turn);
            AttitudeDisplayLayout.quad(c, color, cx + a[0], cy + a[1], cx + b[0], cy + b[1], cx + d[0], cy + d[1],
                    cx + e[0], cy + e[1]);
        }

        /** Brass diamond on the rim at the bearing to the active waypoint. */
        void bearingDiamond(float cx, float cy, float r) {
            var active = s.active();
            if (active == null) return;
            double rel = wrap(active.bearing() - s.heading());
            float x = cx + sin(rel) * (r + 1.3f), y = cy + cos(rel) * (r + 1.3f);
            diamond(LEAD, x, y, 1.7f);
            diamond(BRASS, x, y, 1.2f);
        }

        // --- ARC ------------------------------------------------------------------------------------------

        void arcMap() {
            float cy = -hh + 3.5f, r = Math.min(2 * hh - 8, 2 * hw * 0.95f), half = ARC_HALF_DEGREES;
            terrain(0, cy, r, ok ? -s.heading() : 0, true);
            ring(mark, 0, cy, r, 0.8f, -half, half, 0);
            ring(mark, 0, cy, r / 2, 0.6f, -half, half, 2.5f);
            if (ok) {
                for (int d = (int) Math.ceil((s.heading() - half) / 5) * 5; d <= s.heading() + half; d += 5) {
                    double rel = d - s.heading();
                    int nd = Math.floorMod(d, 360);
                    float length = nd % 30 == 0 ? 3 : nd % 10 == 0 ? 2 : 1;
                    radial(mark, 0, cy, rel, r - length, r, 0.7f);
                    if (nd % 30 == 0 && Math.abs(rel) < half - 5) {
                        text(cardinal(nd), sin(rel) * (r - 6), cy + cos(rel) * (r - 6), 0.5f, mark, 0);
                    }
                }
                waypoints(0, cy, r, -s.heading());
            }
            rangeLabel(0, cy, r, half);
            aircraft(0, cy, 0);
        }

        /** North Up: the aircraft in the middle of a full card, turned to its heading; the map does not turn. */
        void northUpMap() {
            float r = hh - 1.2f;
            terrain(0, 0, r, 0, false);
            ring(mark, 0, 0, r / 2, 0.6f, 0, 360, 2.5f);
            card(0, 0, r, 0, big ? 0.6f : 0.5f, 360);
            if (ok) {
                waypoints(0, 0, r, 0);
                // Brass index on the card at the heading, where the lubber line would be on a heading-up display.
                float x = sin(s.heading()) * r, y = cos(s.heading()) * r;
                diamond(LEAD, x, y, 1.7f);
                diamond(BRASS, x, y, 1.2f);
            }
            rangeLabelBelow(0, 0, r);
            aircraft(0, 0, ok ? s.heading() : 0);
        }

        /**
         * The terrain map under the card: one dot per cell of the grid, at the cell's centre as seen from the
         * aircraft at ({@code cx}, {@code cy}), to the map's scale (range = radius {@code r}) and turned by
         * {@code rotation} degrees as the waypoints are. Red and amber dots fill every cell, green ones every other
         * cell (the dotted look of a real TAWS); terrain far below and unloaded terrain draw nothing. {@code ahead}
         * keeps only what is in front of the aircraft, as the arc shows. Needs a heading to turn the map.
         */
        void terrain(float cx, float cy, float r, double rotation, boolean ahead) {
            var view = s.terrain();
            if (!ok || view == null || view.grid() == null) return;
            var grid = view.grid();
            double scale = r / Math.max(1, s.rangeBlocks());
            double turn = Math.toRadians(rotation), cos = Math.cos(turn), sin = Math.sin(turn);
            float cell = (float) (grid.cellSize() * scale);
            float dot = Math.max(0.3f, Math.min(1.4f, cell * 0.55f));
            float limit = r * r;
            for (int j = 0; j < grid.size(); j++) {
                double north = -(grid.originZ() + (j + 0.5) * grid.cellSize() - view.aircraftZ());
                for (int i = 0; i < grid.size(); i++) {
                    var clearance = grid.clearance(i, j, view.referenceY());
                    int color = switch (clearance) {
                        case RED -> RED;
                        case AMBER -> AMBER;
                        case GREEN -> ((i + j) & 1) == 0 ? green : -1;
                        default -> -1;
                    };
                    if (color < 0) continue;
                    double east = grid.originX() + (i + 0.5) * grid.cellSize() - view.aircraftX();
                    // Bearing turned by the rotation: x = d sin(b + t), y = d cos(b + t).
                    float x = (float) ((east * cos + north * sin) * scale);
                    float y = (float) ((north * cos - east * sin) * scale);
                    if (x * x + y * y > limit || ahead && y < -dot) continue;
                    rect(color, cx + x - dot / 2, cy + y - dot / 2, cx + x + dot / 2, cy + y + dot / 2);
                }
            }
        }

        /**
         * FMS waypoints to scale (range = the outer ring), diamonds: brass and named for the active one, hollow
         * for the rest (named on the 3x3). The captured course is the brass line into the active waypoint.
         */
        void waypoints(float cx, float cy, float r, double rotation) {
            double scale = r / Math.max(1, s.rangeBlocks());
            var active = s.active();
            if (active != null && !Double.isNaN(s.course())) {
                float[] p = mapPoint(cx, cy, active, scale, rotation);
                double back = wrap(s.course() + 180 + rotation);
                float far = 3 * r;
                AttitudeDisplayLayout.line(c, BRASS, p[0], p[1], p[0] + sin(back) * far, p[1] + cos(back) * far, 1);
            }
            for (var waypoint : s.waypoints()) {
                if (waypoint.active()) continue;
                float[] p = mapPoint(cx, cy, waypoint, scale, rotation);
                if (Math.hypot(p[0] - cx, p[1] - cy) > r * 1.2f) continue;
                hollowDiamond(mark, p[0], p[1], 1.6f);
                if (big) text(name(waypoint.name(), 6), p[0] + 2.6f, p[1], 0.5f, sub, -1);
            }
            if (active != null) {
                float[] p = mapPoint(cx, cy, active, scale, rotation);
                if (Math.hypot(p[0] - cx, p[1] - cy) <= r * 1.2f) {
                    diamond(LEAD, p[0], p[1], 2.1f);
                    diamond(BRASS, p[0], p[1], 1.6f);
                    text(name(active.name(), 8), p[0] + 2.6f, p[1], 0.5f, BRASS, -1);
                }
            }
        }

        float[] mapPoint(float cx, float cy, NavDisplayState.Waypoint waypoint, double scale, double rotation) {
            double rel = wrap(waypoint.bearing() + rotation);
            float d = (float) (waypoint.distance() * scale);
            return new float[]{cx + sin(rel) * d, cy + cos(rel) * d};
        }

        /** Half the range, just above the left end of the dashed ring (heading up). */
        void rangeLabel(float cx, float cy, float r, float half) {
            float x = cx - sin(half) * r / 2 + 1.5f, y = cy + cos(half) * r / 2 + 3.5f;
            text(distance(s.rangeBlocks() / 2.0), x, y, 0.5f, sub, -1);
        }

        /** North Up: half the range inside the dashed ring, under the aircraft, clear of the card's figures. */
        void rangeLabelBelow(float cx, float cy, float r) {
            text(distance(s.rangeBlocks() / 2.0), cx, cy - r / 2 + 2.5f, 0.5f, sub, 0);
        }

        // --- Fixed marks and readings -------------------------------------------------------------------------

        void lubber(float top) {
            tri(LEAD, 0, top - 3.9f, -2.1f, top + 0.3f, 2.1f, top + 0.3f);
            tri(BRASS, 0, top - 3.4f, -1.6f, top, 1.6f, top);
        }

        /** The digital heading in a brass-ruled box whose top is at {@code top}; "---" in amber without one. */
        void headingBox(float top) {
            String value = ok ? heading(s.heading()) : "---";
            float p = 0.75f, w = textWidth(value, p) + 3, h = 7 * p + 2.2f;
            rect(BRASS, -w / 2 - 0.5f, top - h - 0.5f, w / 2 + 0.5f, top + 0.5f);
            rect(BEZEL, -w / 2, top - h, w / 2, top);
            text(value, 0, top - h / 2, p, ok ? CREAM : AMBER, 0);
        }

        void flag(float x, float y) {
            float w = textWidth("HDG", 0.75f) + 3;
            rect(RED, x - w / 2, y - 3.3f, x + w / 2, y + 3.3f);
            text("HDG", x, y, 0.75f, FLAG_TEXT, 0);
        }

        void corners() {
            var active = s.active();
            String gs = Double.isNaN(s.groundSpeed()) ? "--" : Long.toString(Math.round(Math.max(0, s.groundSpeed())));
            String dist = active == null ? "---" : distance(active.distance());
            String eta = active == null ? "--:--" : eta(s.etaSeconds());
            float pad = 0.8f, inset = 1.5f;
            if (big) {
                String wpt = active == null ? "---" : name(active.name(), 6);
                float bottom = -hh + inset + 4.5f + 7 * 0.75f;
                labelled(-hw + pad, hh - inset, -1, "GS", gs, CREAM);
                labelled(hw - pad, hh - inset, 1, "WPT", wpt, BRASS);
                labelled(-hw + pad, bottom, -1, "DIST", dist, CREAM);
                labelled(hw - pad, bottom, 1, "ETA", eta, CREAM);
            } else {
                float top = hh - inset, bottom = -hh + inset + 3.5f;
                value(-hw + pad + 0.5f, top, -1, gs, "b/s", CREAM);
                value(hw - pad - 0.5f, top, 1, eta, null, BRASS);
                value(-hw + pad + 0.5f, bottom, -1, dist, active == null ? null : "b", CREAM);
                value(hw - pad - 0.5f, bottom, 1, distance(s.rangeBlocks()), null, MUTED);
            }
        }

        /** A 2x2 corner: the value (and a unit, bottoms aligned) at 0.5 DP on its dark box; {@code top} is its top. */
        void value(float x, float top, int anchor, String figures, String unit, int color) {
            float p = 0.5f, gap = unit == null ? 0 : p, w = textWidth(figures, p) + gap + (unit == null ? 0 : textWidth(unit, p));
            float x0 = anchor < 0 ? x : x - w, centre = top - 3.5f * p;
            box(x0, top, w, 7 * p);
            text(figures, x0, centre, p, color, -1);
            if (unit != null) {
                float bottom = centre - 3.5f * p;
                text(unit, x0 + textWidth(figures, p) + gap, bottom + 2.5f * p, p, MUTED, -1);
            }
        }

        /** A 3x3 corner: caption at 0.5 DP over the value at 0.75 (0.6 when it would not fit), on its dark box. */
        void labelled(float x, float top, int anchor, String caption, String figures, int color) {
            float p = textWidth(figures, 0.75f) > 19 ? 0.6f : 0.75f;
            float w = Math.max(textWidth(caption, 0.5f), textWidth(figures, p)), h = 4.5f + 7 * p;
            box(anchor < 0 ? x : x - w, top, w, h);
            text(caption, x, top - 1.75f, 0.5f, MUTED, anchor);
            text(figures, x, top - 4.5f - 3.5f * p, p, color, anchor);
        }

        /** The shaded box behind a corner reading, reaching the lens edge it sits on. */
        void box(float x0, float top, float w, float h) {
            float pad = 0.8f;
            float left = x0 < 0 ? -hw : x0 - pad, right = x0 < 0 ? x0 + w + pad : hw;
            float upper = top > 0 ? hh : top + pad, lower = top > 0 ? top - h - pad : -hh;
            rect(shade(), left, lower, right, upper);
        }

        int shade() {
            return AttitudeDisplayLayout.mix(bg, BEZEL, CORNER_SHADE);
        }

        /**
         * One display pixel of recess around the lens, as on the Attitude Indicator; it flashes red with a terrain
         * alert, so the warning frames the map without covering a reading.
         */
        void bezel() {
            var view = s.terrain();
            int color = view != null && view.alert() && view.flash() ? RED : BEZEL;
            rect(color, -hw, hh - 1, hw, hh);
            rect(color, -hw, -hh, hw, -hh + 1);
            rect(color, -hw, -hh + 1, -hw + 1, hh - 1);
            rect(color, hw - 1, -hh + 1, hw, hh - 1);
        }

        /** Cream aircraft outlined in lead, nose up, turned clockwise by {@code rotation} degrees. */
        void aircraft(float x, float y, double rotation) {
            float scale = big ? 1.8f : 1.5f;
            double turn = Math.toRadians(rotation);
            for (float[] part : AIRCRAFT) shape(LEAD, x, y, part, scale, turn, 0.45f);
            for (float[] part : AIRCRAFT) shape(CREAM, x, y, part, scale, turn, 0);
        }

        /** A convex part, grown by {@code grow} from its centre (the outline pass). */
        void shape(int color, float x, float y, float[] part, float scale, double turn, float grow) {
            int n = part.length / 2;
            float mx = 0, my = 0;
            for (int i = 0; i < n; i++) { mx += part[i * 2]; my += part[i * 2 + 1]; }
            mx /= n; my /= n;
            float[] xy = new float[n * 2];
            for (int i = 0; i < n; i++) {
                float px = part[i * 2] * scale, py = part[i * 2 + 1] * scale;
                float dx = px - mx * scale, dy = py - my * scale, length = (float) Math.hypot(dx, dy);
                if (length > 1e-4f) { px += dx / length * grow; py += dy / length * grow; }
                float[] p = turn(px, py, turn);
                xy[i * 2] = x + p[0];
                xy[i * 2 + 1] = y + p[1];
            }
            c.polygon(color, xy, n);
        }

        // --- Primitives in DP ------------------------------------------------------------------------------

        void rect(int color, float x0, float y0, float x1, float y1) {
            AttitudeDisplayLayout.rect(c, color, x0, y0, x1, y1);
        }

        void tri(int color, float x0, float y0, float x1, float y1, float x2, float y2) {
            AttitudeDisplayLayout.tri(c, color, x0, y0, x1, y1, x2, y2);
        }

        void diamond(int color, float x, float y, float r) {
            AttitudeDisplayLayout.quad(c, color, x, y + r, x + r, y, x, y - r, x - r, y);
        }

        void hollowDiamond(int color, float x, float y, float r) {
            float w = 0.6f;
            AttitudeDisplayLayout.line(c, color, x, y + r, x + r, y, w);
            AttitudeDisplayLayout.line(c, color, x + r, y, x, y - r, w);
            AttitudeDisplayLayout.line(c, color, x, y - r, x - r, y, w);
            AttitudeDisplayLayout.line(c, color, x - r, y, x, y + r, w);
        }

        /** A stroke along the radius at {@code degrees} clockwise from the top, from r0 to r1. */
        void radial(int color, float cx, float cy, double degrees, float r0, float r1, float width) {
            float sx = sin(degrees), cy0 = cos(degrees);
            AttitudeDisplayLayout.line(c, color, cx + sx * r0, cy + cy0 * r0, cx + sx * r1, cy + cy0 * r1, width);
        }

        /**
         * An arc stroked in short chords, {@code from}..{@code to} degrees clockwise from the top; {@code dash} > 0
         * leaves gaps of the same length between dashes of that length (DP).
         */
        void ring(int color, float cx, float cy, float r, float width, float from, float to, float dash) {
            double step = Math.toDegrees((dash > 0 ? dash : Math.max(0.8, r * 0.13)) / r);
            boolean on = true;
            for (double a = from; a < to - 1e-6; a += step) {
                double b = Math.min(to, a + step);
                if (on || dash <= 0) {
                    float x0 = cx + sin(a) * r, y0 = cy + cos(a) * r, x1 = cx + sin(b) * r, y1 = cy + cos(b) * r;
                    // Chords overlap a little so a solid ring has no seams.
                    float ex = (x1 - x0) * 0.08f, ey = (y1 - y0) * 0.08f;
                    AttitudeDisplayLayout.line(c, color, x0 - ex, y0 - ey, x1 + ex, y1 + ey, width);
                }
                if (dash > 0) on = !on;
            }
        }

        void text(String value, float x, float y, float pixel, int color, int anchor) {
            AttitudeDisplayLayout.text(c, value, x, y, pixel, color, 0, anchor, 0);
        }
    }

    // --- Shared helpers (package-private for the tests) ----------------------------------------------------

    /**
     * The aircraft symbol as convex parts (fuselage, wings, tail halves) in symbol units, nose up (+y). Same outline
     * as the study's: span 3.4, length 3.3.
     */
    private static final float[][] AIRCRAFT = {
            {0, 1.6f, -0.35f, 0.6f, -0.25f, -1, 0.25f, -1, 0.35f, 0.6f},
            {-1.7f, -0.1f, -1.7f, -0.55f, -0.35f, -0.25f, -0.35f, 0.6f},
            {1.7f, -0.1f, 0.35f, 0.6f, 0.35f, -0.25f, 1.7f, -0.55f},
            {-0.25f, -1, -0.8f, -1.4f, -0.8f, -1.7f, 0, -1.5f, 0, -1},
            {0.25f, -1, 0, -1, 0, -1.5f, 0.8f, -1.7f, 0.8f, -1.4f},
    };

    /** Turns (x, y) clockwise by {@code radians} (y up). */
    static float[] turn(float x, float y, double radians) {
        float cos = (float) Math.cos(radians), sin = (float) Math.sin(radians);
        return new float[]{x * cos + y * sin, -x * sin + y * cos};
    }

    static float sin(double degrees) { return (float) Math.sin(Math.toRadians(degrees)); }

    static float cos(double degrees) { return (float) Math.cos(Math.toRadians(degrees)); }

    /** Degrees into -180..180. */
    static double wrap(double degrees) {
        double d = ((degrees % 360) + 360) % 360;
        return d > 180 ? d - 360 : d;
    }

    /** N, E, S, W at the cardinals; the tens of degrees elsewhere (3, 6, 12...). */
    static String cardinal(int degrees) {
        return switch (Math.floorMod(degrees, 360)) {
            case 0 -> "N";
            case 90 -> "E";
            case 180 -> "S";
            case 270 -> "W";
            default -> Integer.toString(Math.floorMod(degrees, 360) / 10);
        };
    }

    /** Three digits, 000..359. */
    static String heading(double degrees) {
        long value = Math.floorMod(Math.round(degrees), 360L);
        return String.format(Locale.ROOT, "%03d", value);
    }

    /** Whole blocks below 1000, then thousands with one decimal ("1.2K"); dashes without a value. */
    static String distance(double blocks) {
        if (Double.isNaN(blocks) || blocks < 0) return "---";
        if (blocks < 999.5) return Long.toString(Math.round(blocks));
        double thousands = Math.round(blocks / 100) / 10.0;
        return thousands >= 99.95 ? ">99K" : String.format(Locale.ROOT, "%.1fK", thousands);
    }

    /** Minutes and seconds ("3:07"); "&gt;99M" past 99 minutes; dashes when unknown. */
    static String eta(double seconds) {
        if (Double.isNaN(seconds) || Double.isInfinite(seconds) || seconds < 0) return "--:--";
        long total = Math.round(seconds), minutes = total / 60;
        if (minutes > 99) return ">99M";
        return minutes + ":" + String.format(Locale.ROOT, "%02d", total % 60);
    }

    /** Upper case, characters the font lacks dropped, at most {@code max} characters; dashes when empty. */
    static String name(String raw, int max) {
        var out = new StringBuilder();
        if (raw != null) {
            for (char ch : raw.toUpperCase(Locale.ROOT).toCharArray()) {
                if (out.length() == max) break;
                if (ch == ' ' || AttitudeDisplayLayout.Glyphs.rows(ch) != null) out.append(ch);
            }
        }
        String name = out.toString().strip();
        return name.isEmpty() ? "---" : name;
    }

    static float textWidth(String text, float pixel) {
        return AttitudeDisplayLayout.textWidth(text, pixel);
    }

    /** Scales DP to layout units on the way out. */
    private static final class Scaled implements Canvas {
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
