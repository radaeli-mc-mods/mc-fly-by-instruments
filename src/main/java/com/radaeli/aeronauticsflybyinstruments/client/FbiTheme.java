package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.ruilib.ui.Insets;
import com.radaeli.ruilib.ui.UiMotion;
import com.radaeli.ruilib.ui.UiPalette;
import com.radaeli.ruilib.ui.UiRadii;
import com.radaeli.ruilib.ui.UiTheme;
import com.radaeli.ruilib.ui.UiTokens;
import com.radaeli.ruilib.ui.UiTypography;

/**
 * The mod's own R-UI Lib theme (visual guide §12): a dark-metal instrument plate in a brass frame, the colours of
 * the material ramps of guide §5. Text is parchment cream, labels canvas grey, section titles brass. Corners are
 * square, like every other edge in the Create style. Status colours keep their function only: brass light for
 * "ok" on the status socket, amber caution, redstone warning, and a muted green for a source that answers.
 *
 * <p>Built on the public {@link UiTheme} record of R-UI Lib, so the lib itself needs no change: every
 * component that takes a theme (panel, button, stepper, divider, text field, info box) draws in these colours.
 */
public final class FbiTheme {
    private FbiTheme() {}

    // --- Material ramps (guide §5) ---------------------------------------------------------------
    /** Brass, dark to light. */
    public static final int BRASS_DARK = 0xFF724731, BRASS_SHADE = 0xFF9E6947, BRASS = 0xFFCEA05A,
            BRASS_LIGHT = 0xFFE4B763, BRASS_BRIGHT = 0xFFF7CB6C;
    /** Dark metal and insulated wire, dark to light. */
    public static final int METAL_DEEP = 0xFF1B1B1E, METAL_DARK = 0xFF232326, METAL = 0xFF2B2B2B,
            METAL_MID = 0xFF353535, METAL_LIGHT = 0xFF3B3B3C, METAL_EDGE = 0xFF464647;
    /** Industrial iron, used for controls. */
    public static final int IRON = 0xFF494848, IRON_LIGHT = 0xFF595858, IRON_PALE = 0xFF676161;
    /** Parchment and canvas for text. */
    public static final int PARCHMENT = 0xFFF6EDD8, CANVAS = 0xFFB6AEA1, CANVAS_DARK = 0xFF868480;
    /** Redstone, lit, brightened for small UI text on dark metal. */
    public static final int REDSTONE = 0xFFE5534B;
    /** "Answers": a muted green that sits beside brass without looking like a web page. */
    public static final int GREEN = 0xFF8DB86B;

    public static final UiPalette PALETTE = new UiPalette(
            0xE6141416,             // screen
            0xF2262628,             // panel: dark metal, almost opaque
            METAL_MID,              // card
            BRASS_SHADE,            // border: the brass frame
            METAL_EDGE,             // divider
            PARCHMENT,              // text
            CANVAS,                 // muted text
            BRASS,                  // accent
            METAL_LIGHT,            // button
            IRON_LIGHT,             // button hover
            METAL,                  // button pressed
            IRON_PALE,              // disabled
            BRASS_BRIGHT,           // focus
            0x99000000,             // overlay
            GREEN,                  // success
            BRASS_BRIGHT,           // warning (caution amber is the light brass, guide §9.4)
            REDSTONE);              // error

    public static final UiTheme THEME = new UiTheme(PALETTE,
            new UiTokens(Insets.all(8), Insets.all(6), 4, 8, 16, Insets.symmetric(10, 5), 64, 20,
                    UiTypography.DEFAULT, new UiRadii(0, 0, 0, 0), UiMotion.DEFAULT));

    /**
     * Status socket colour for an accent (guide §6, "miolo de socket aceso"): the accent itself, except that the
     * plain brass accent and the green "ok" both light the socket brass, as on the blocks.
     */
    public static int socket(int accent) {
        return accent == PALETTE.accent() || accent == PALETTE.success() ? BRASS_LIGHT : accent;
    }
}
