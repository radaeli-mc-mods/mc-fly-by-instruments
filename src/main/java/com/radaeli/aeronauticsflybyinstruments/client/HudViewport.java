package com.radaeli.aeronauticsflybyinstruments.client;

/**
 * Where a {@link HudScreen} puts its panel: centred at full size when it fits the screen, shrunk when
 * it is taller, and, once shrinking further would hurt the text, held at {@link #MIN_SCALE} and
 * scrolled. {@code x}/{@code y} are the panel's top left corner on screen, {@code height} its height
 * there; {@code scroll} is already clamped to {@code 0..maxScroll}.
 *
 * <p>A screen with a plate beside the panel (the player's inventory) reserves {@code side} pixels to
 * its left: the panel stays centred while the plate fits, moves right only as far as the plate needs,
 * and both shrink together when the screen is too narrow for the two.
 */
record HudViewport(float scale, int x, int y, int width, int height, int scroll, int maxScroll) {
    /** Air kept above and below a panel that had to shrink or scroll. */
    static final int MARGIN = 2;
    /** Smallest scale the panel text is drawn at; a panel still too tall scrolls. */
    static final float MIN_SCALE = 0.85f;

    static HudViewport fit(int screenWidth, int screenHeight, int panelWidth, int panelHeight, int scroll) {
        return fit(screenWidth, screenHeight, panelWidth, panelHeight, scroll, 0);
    }

    static HudViewport fit(int screenWidth, int screenHeight, int panelWidth, int panelHeight, int scroll,
                           int side) {
        float scale = panelHeight <= screenHeight ? 1
                : Math.max(MIN_SCALE, (screenHeight - 2 * MARGIN) / (float) panelHeight);
        // Width has no scrollbar to fall back on, so it may shrink past the minimum.
        if (side > 0) scale = Math.min(scale, (screenWidth - 2 * MARGIN) / (float) (side + panelWidth));
        int width = Math.round(panelWidth * scale), height = Math.round(panelHeight * scale);
        int x = (screenWidth - width) / 2;
        if (side > 0) x = Math.max(x, MARGIN + Math.round(side * scale));
        if (height <= screenHeight) {
            return new HudViewport(scale, x, (screenHeight - height) / 2, width, height, 0, 0);
        }
        int maxScroll = height + 2 * MARGIN - screenHeight;
        int clamped = Math.clamp(scroll, 0, maxScroll);
        return new HudViewport(scale, x, MARGIN - clamped, width, height, clamped, maxScroll);
    }

    /**
     * A screen pixel in the canvas the components are laid out on: the screen divided by the scale,
     * so that at full size a component's bounds are its real place on screen (JEI reads them raw).
     */
    double canvas(double screen) { return screen / scale; }

    /** The panel's left edge on the canvas. */
    int originX() { return Math.round(x / scale); }

    /** The panel's top edge on the canvas. */
    int originY() { return Math.round(y / scale); }
}
