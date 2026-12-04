package com.radaeli.aeronauticsflybyinstruments.client;

/**
 * Where a {@link HudScreen} puts its panel: centred at full size when it fits the screen, shrunk when
 * it is taller, and, once shrinking further would hurt the text, held at {@link #MIN_SCALE} and
 * scrolled. {@code x}/{@code y} are the panel's top left corner on screen, {@code height} its height
 * there; {@code scroll} is already clamped to {@code 0..maxScroll}.
 */
record HudViewport(float scale, int x, int y, int width, int height, int scroll, int maxScroll) {
    /** Air kept above and below a panel that had to shrink or scroll. */
    static final int MARGIN = 2;
    /** Smallest scale the panel text is drawn at; a panel still too tall scrolls. */
    static final float MIN_SCALE = 0.85f;

    static HudViewport fit(int screenWidth, int screenHeight, int panelWidth, int panelHeight, int scroll) {
        float scale = panelHeight <= screenHeight ? 1
                : Math.max(MIN_SCALE, (screenHeight - 2 * MARGIN) / (float) panelHeight);
        int width = Math.round(panelWidth * scale), height = Math.round(panelHeight * scale);
        int x = (screenWidth - width) / 2;
        if (height <= screenHeight) {
            return new HudViewport(scale, x, (screenHeight - height) / 2, width, height, 0, 0);
        }
        int maxScroll = height + 2 * MARGIN - screenHeight;
        int clamped = Math.clamp(scroll, 0, maxScroll);
        return new HudViewport(scale, x, MARGIN - clamped, width, height, clamped, maxScroll);
    }

    /** Screen x in the panel's own unscaled coordinates, where it draws and reports its targets. */
    double localX(double screenX) { return (screenX - x) / scale; }

    double localY(double screenY) { return (screenY - y) / scale; }
}
