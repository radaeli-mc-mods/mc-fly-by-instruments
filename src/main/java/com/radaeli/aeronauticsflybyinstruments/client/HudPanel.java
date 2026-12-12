package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.ruilib.ui.UiPalette;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * Description of one panel in the mod's screen language (visual guide §12): muted labels on the left,
 * values right-aligned and ellipsized, short uppercase section titles. Screens and the in-world label
 * build it from their current state; {@link HudView} turns it into R-UI Lib components inside the
 * lib's {@code Panel}.
 */
public final class HudPanel {
    public static final int PAD = 6;
    public static final int ROW = 11;
    /** Item slot: a 16 px icon with one pixel of frame on each side. */
    public static final int SLOT = 18;
    /** Text field line: a 13 px box and one pixel of air below it. */
    static final int FIELD = 15;
    /** Free space above and below a section's rule: the mod-wide divider spacing (visual guide §12). */
    static final int DIVIDER_SPACING = 4;
    /** The 1 px rule and its spacing: from the end of the previous line to the section title. */
    static final int SECTION_LEAD = DIVIDER_SPACING + 1 + DIVIDER_SPACING;
    /** Extra air between a section title and the section's first line. */
    static final int SECTION_TITLE_PAD = 2;
    /** Gap between stacked slot grids, like the inventory and the hotbar. */
    static final int GRID_GAP = 3;
    /** Footer button and the air above and below it. */
    static final int BUTTON = 14, BUTTON_ABOVE = 4, BUTTON_BELOW = 2;
    private static final long HIGHLIGHT_MILLIS = 2000;
    /** Header line: the title plate, its brass rule and two pixels of air under it. */
    static final int HEADER = 16;
    /** Status socket before the title: a dark ring around a 5 px lit core. */
    static final int SOCKET = 7;

    public static UiPalette palette() { return FbiTheme.PALETTE; }

    sealed interface Line permits Header, Highlight, Section, Row, Choice, Stepper, Buttons, Note, Items, Field, Scrolled {}
    record Header(String title, String meta) implements Line {}
    record Highlight(String text, int color) implements Line {}
    record Section(String title, String info) implements Line {}
    record Row(String label, String value, int color, Runnable action) implements Line {}
    record Choice(String label, String note, boolean selected, boolean enabled, Runnable action,
                  Runnable secondary) implements Line {}
    record Stepper(String label, String value, Runnable minus, Runnable plus) implements Line {}
    record Buttons(List<String> labels, List<Runnable> actions) implements Line {}
    record Note(String text) implements Line {}
    /** Text input: the screen owns the text and which field has the focus; {@code edit} reports typing. */
    record Field(String label, String value, String placeholder, boolean focused, boolean invalid,
                 Runnable focus, Consumer<String> edit) implements Line {}
    /** One-row lines of {@code content} shown {@code visible} at a time from {@code offset}. */
    record Scrolled(HudPanel content, int visible, int offset, IntConsumer scrollTo) implements Line {
        int rows() { return content.lines.size(); }
        int shown() { return Math.min(visible, rows()); }
        int first() { return Math.clamp(offset, 0, Math.max(0, rows() - visible)); }
    }
    /** {@code columns} 0: one row when labelled, otherwise as many as fit. */
    record Items(String label, List<Slot> slots, String note, int noteColor, int columns) implements Line {}

    /**
     * One item slot. {@code background} 0 draws the plain button colour; {@code clear} answers a
     * right click; {@code tooltip} replaces the item name when the slot is empty; {@code drop}, when
     * set, makes the slot accept an item dragged from another slot of the same panel.
     */
    public record Slot(ItemStack stack, int background, boolean selected, Runnable action, Runnable clear,
                       String tooltip, Consumer<ItemStack> drop) {
        public Slot(ItemStack stack, int background, boolean selected, Runnable action, Runnable clear,
                    String tooltip) {
            this(stack, background, selected, action, clear, tooltip, null);
        }
    }

    /** Where a slot sits, for drag and drop. */
    public record SlotArea(int x0, int y0, int x1, int y1, Slot slot) {
        boolean contains(double x, double y) { return x >= x0 && x < x1 && y >= y0 && y < y1; }
    }

    /** Scrollbar track of a scrolled list or of a tall panel: pressing or dragging on it scrolls. */
    public record ScrollBar(int x0, int y0, int x1, int y1, int rows, int visible, IntConsumer scrollTo) {
        boolean contains(double x, double y) { return x >= x0 - 2 && x < x1 + 2 && y >= y0 && y < y1; }

        /** Scrolls so the thumb centres on the mouse. */
        void dragTo(double y) {
            int thumb = thumbHeight(y1 - y0, rows, visible);
            double travel = Math.max(1, y1 - y0 - thumb);
            double fraction = Math.clamp((y - y0 - thumb / 2.0) / travel, 0, 1);
            scrollTo.accept((int) Math.round(fraction * (rows - visible)));
        }
    }

    final List<Line> lines = new ArrayList<>();
    final Map<Integer, String> tooltips = new HashMap<>();
    private final int width;
    private int accent;

    public HudPanel(int width) {
        this.width = width;
        this.accent = palette().accent();
    }

    /** State colour of the panel, shown on the header's status socket. */
    public HudPanel accent(int color) { accent = color; return this; }
    public HudPanel header(String title, String meta) { lines.add(new Header(title, meta)); return this; }
    public HudPanel highlight(String text, int color) { lines.add(new Highlight(text, color)); return this; }
    public HudPanel section(String title) { lines.add(new Section(title, null)); return this; }
    /** A section title with a "?" that explains it on hover. */
    public HudPanel section(String title, String info) { lines.add(new Section(title, info)); return this; }
    public HudPanel row(String label, String value) { return row(label, value, palette().text(), null); }
    public HudPanel row(String label, String value, int color, Runnable action) {
        lines.add(new Row(label, value, color, action));
        return this;
    }
    public HudPanel choice(String label, String note, boolean selected, boolean enabled, Runnable action) {
        return choice(label, note, selected, enabled, action, null);
    }
    /** A choice whose right click runs {@code secondary} (editing the option, for instance). */
    public HudPanel choice(String label, String note, boolean selected, boolean enabled, Runnable action,
                           Runnable secondary) {
        lines.add(new Choice(label, note, selected, enabled, action, secondary));
        return this;
    }
    /** Labelled text box; {@code invalid} draws it in the error colour. */
    public HudPanel field(String label, String value, String placeholder, boolean focused, boolean invalid,
                          Runnable focus, Consumer<String> edit) {
        lines.add(new Field(label, value, placeholder, focused, invalid, focus, edit));
        return this;
    }
    public HudPanel stepper(String label, String value, Runnable minus, Runnable plus) {
        lines.add(new Stepper(label, value, minus, plus));
        return this;
    }
    public HudPanel buttons(List<String> labels, List<Runnable> actions) {
        lines.add(new Buttons(List.copyOf(labels), List.copyOf(actions)));
        return this;
    }
    public HudPanel note(String text) { lines.add(new Note(text)); return this; }
    /**
     * A list that shows at most {@code visibleRows} of the one-row lines {@code content} adds (rows,
     * choices, notes), starting at row {@code offset}; the mouse wheel and the scrollbar call
     * {@code scrollTo} with the new first row, already clamped. Tooltips added inside stay per row.
     */
    public HudPanel scroll(int visibleRows, int offset, IntConsumer scrollTo, Consumer<HudPanel> content) {
        HudPanel inner = new HudPanel(width);
        content.accept(inner);
        lines.add(new Scrolled(inner, Math.max(1, visibleRows), offset, scrollTo));
        return this;
    }
    /** A labelled strip of item slots; without a label the slots fill the width and wrap. */
    public HudPanel items(String label, List<Slot> slots, String note, int noteColor) {
        lines.add(new Items(label, List.copyOf(slots), note, noteColor, 0));
        return this;
    }
    /** Unlabelled grid of item slots with a fixed column count (an inventory is 9 wide). */
    public HudPanel grid(List<Slot> slots, int columns) {
        lines.add(new Items("", List.copyOf(slots), "", 0, columns));
        return this;
    }
    /** Hover text of the line added last (the guide keeps help in tooltips, never on the panel). */
    public HudPanel tooltip(String text) {
        if (!lines.isEmpty() && text != null && !text.isEmpty()) tooltips.put(lines.size() - 1, text);
        return this;
    }

    public int width() { return width; }

    int accent() { return accent; }

    int lineHeight(Line line) {
        return switch (line) {
            case Buttons ignored -> BUTTON_ABOVE + BUTTON + BUTTON_BELOW;
            case Header ignored -> HEADER;
            case Section ignored -> SECTION_LEAD + ROW + SECTION_TITLE_PAD;
            case Field ignored -> FIELD;
            case Scrolled scrolled -> scrolled.shown() * ROW;
            case Items items -> itemRows(items) * (SLOT + 1);
            default -> ROW;
        };
    }

    int itemColumns(Items items) {
        if (items.columns() > 0) return items.columns();
        return items.label().isEmpty() ? Math.max(1, (width - 2 * PAD + 1) / (SLOT + 1))
                : Math.max(1, items.slots().size());
    }

    private int itemRows(Items items) {
        return Math.max(1, (items.slots().size() + itemColumns(items) - 1) / itemColumns(items));
    }

    public int height() {
        int height = PAD;
        Line previous = null;
        for (Line line : lines) {
            if (line instanceof Items && previous instanceof Items) height += GRID_GAP;
            height += lineHeight(line);
            previous = line;
        }
        return height + PAD - 2;
    }

    /** Draws the panel at (x0, y0) with no interaction, as the in-world label does. */
    public void draw(GuiGraphics graphics, Font font, int x0, int y0) {
        HudView view = new HudView();
        view.update(this, font, x0, y0);
        view.render(graphics, font, -1, -1);
    }

    static int thumbHeight(int track, int rows, int visible) {
        return Math.max(6, Math.round(track * visible / (float) Math.max(1, rows)));
    }

    static String fit(Font font, String text, int maxWidth) {
        if (maxWidth <= 0) return "";
        if (font.width(text) <= maxWidth) return text;
        String ellipsis = "…";
        return font.plainSubstrByWidth(text, Math.max(0, maxWidth - font.width(ellipsis))) + ellipsis;
    }

    public static int withAlpha(int argb, int alpha) {
        return (alpha & 0xFF) << 24 | (argb & 0xFFFFFF);
    }

    static int lerp(int from, int to, float t) {
        if (t <= 0) return from;
        int result = 0;
        for (int shift = 0; shift <= 24; shift += 8) {
            int a = from >>> shift & 0xFF;
            int b = to >>> shift & 0xFF;
            result |= Math.round(a + (b - a) * t) << shift;
        }
        return result;
    }

    /** Lights a row's value in the warning colour for two seconds after it changes, then fades. */
    public static final class Changes {
        private final Map<String, String> values = new HashMap<>();
        private final Map<String, Long> changedAt = new HashMap<>();

        float intensity(String key, String value) {
            long now = System.currentTimeMillis();
            String previous = values.put(key, value);
            if (previous != null && !previous.equals(value)) changedAt.put(key, now);
            Long at = changedAt.get(key);
            if (at == null) return 0;
            float remaining = 1 - (now - at) / (float) HIGHLIGHT_MILLIS;
            if (remaining <= 0) changedAt.remove(key);
            return Math.max(0, remaining);
        }
    }
}
