package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.panel.PanelTilt;

import static com.radaeli.aeronauticsflybyinstruments.client.ModuleVariantPickerLayout.Rect;

/**
 * Geometry of the tilt screen, pure so the tests pin it: the disc on the left, the 3D preview on the right, a status
 * line and the keys at the bottom; and the mapping between a point of the disc and a tilt.
 */
final class TableTiltLayout {
    private TableTiltLayout() {}

    static final int MAX_WIDTH = 330, MAX_HEIGHT = 214, MARGIN = 4, PAD = HudPanel.PAD, HEADER = 16;
    static final int KEY_HEIGHT = 14, STATUS_HEIGHT = 12, GAP = 4, DISC_COLUMN = 132;

    record Frame(Rect panel, Rect disc, Rect readout, Rect divider, Rect viewport, Rect status, Rect level, Rect apply,
                 Rect done) {
        /** The disc's centre and radius, in GUI pixels. */
        int centreX() { return (disc.x0() + disc.x1()) / 2; }
        int centreY() { return (disc.y0() + disc.y1()) / 2; }
        int radius() { return Math.max(1, Math.min(disc.width(), disc.height()) / 2 - 2); }
    }

    static Frame frame(int screenWidth, int screenHeight) {
        int width = Math.min(MAX_WIDTH, Math.max(0, screenWidth - 2 * MARGIN));
        int height = Math.min(MAX_HEIGHT, Math.max(0, screenHeight - 2 * MARGIN));
        int x0 = (screenWidth - width) / 2, y0 = (screenHeight - height) / 2;
        Rect panel = new Rect(x0, y0, x0 + width, y0 + height);
        int left = x0 + PAD, right = panel.x1() - PAD;
        int bodyTop = y0 + PAD + HEADER + 2;
        int keysTop = panel.y1() - 6 - KEY_HEIGHT;
        int statusTop = keysTop - GAP - STATUS_HEIGHT;
        int bodyBottom = statusTop - GAP;

        int discRight = Math.min(left + DISC_COLUMN, right - 60);
        Rect readout = new Rect(left, bodyBottom - 10, discRight, bodyBottom);
        Rect disc = new Rect(left, bodyTop, discRight, readout.y0() - 2);
        Rect divider = new Rect(discRight + 3, bodyTop, discRight + 4, bodyBottom);
        Rect viewport = new Rect(discRight + 8, bodyTop, right, bodyBottom);
        Rect status = new Rect(left, statusTop, right, statusTop + STATUS_HEIGHT);

        int keyWidth = (right - left - 2 * GAP) / 3;
        Rect level = new Rect(left, keysTop, left + keyWidth, keysTop + KEY_HEIGHT);
        Rect apply = new Rect(level.x1() + GAP, keysTop, level.x1() + GAP + keyWidth, keysTop + KEY_HEIGHT);
        Rect done = new Rect(apply.x1() + GAP, keysTop, right, keysTop + KEY_HEIGHT);
        return new Frame(panel, disc, readout, divider, viewport, status, level, apply, done);
    }

    /** The tilt a point of the disc stands for: the rim is {@code max} degrees, screen up is the disc's up. */
    static PanelTilt tiltAt(Frame frame, double mouseX, double mouseY, int max) {
        if (max <= 0) return PanelTilt.ZERO;
        double scale = (double) max / frame.radius();
        return PanelTilt.snap((mouseX - frame.centreX()) * scale, (frame.centreY() - mouseY) * scale, max);
    }

    /** Where a tilt sits on the disc, {x, y} in GUI pixels. */
    static double[] pointOf(Frame frame, double x, double y, int max) {
        double scale = max <= 0 ? 0 : frame.radius() / (double) max;
        return new double[]{frame.centreX() + x * scale, frame.centreY() - y * scale};
    }

    /** Whether a GUI point is on the disc (its rim included). */
    static boolean onDisc(Frame frame, double mouseX, double mouseY) {
        return Math.hypot(mouseX - frame.centreX(), mouseY - frame.centreY()) <= frame.radius() + 2;
    }
}
