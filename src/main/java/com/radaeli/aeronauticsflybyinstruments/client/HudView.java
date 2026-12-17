package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.ruilib.compat.create.RedstoneLinkFrequencySlots;
import com.radaeli.ruilib.ui.Bounds;
import com.radaeli.ruilib.ui.Button;
import com.radaeli.ruilib.ui.Divider;
import com.radaeli.ruilib.ui.InfoBox;
import com.radaeli.ruilib.ui.Insets;
import com.radaeli.ruilib.ui.Panel;
import com.radaeli.ruilib.ui.Radio;
import com.radaeli.ruilib.ui.Stepper;
import com.radaeli.ruilib.ui.ItemSlot;
import com.radaeli.ruilib.ui.TextField;
import com.radaeli.ruilib.ui.UiColor;
import com.radaeli.ruilib.ui.UiComponent;
import com.radaeli.ruilib.ui.UiContainer;
import com.radaeli.ruilib.ui.UiContext;
import com.radaeli.ruilib.ui.UiPaint;
import com.radaeli.ruilib.ui.UiPalette;
import com.radaeli.ruilib.ui.UiSize;
import com.radaeli.ruilib.ui.UiTheme;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;

import static com.radaeli.aeronauticsflybyinstruments.client.HudPanel.*;

/**
 * The R-UI Lib component tree of a {@link HudPanel}: the lib's {@code Panel} around one component per
 * line. The tree is kept between frames, so presses, focus and animations survive while a screen
 * describes its panel again every frame; it is rebuilt only when the shape of the panel changes.
 */
final class HudView {
    private final Changes changes;
    /** Runs when the player activates something: the screen's click sound. */
    private final Runnable activated;

    private HudPanel spec;
    private String shape = "";
    private Panel panel;
    /** One updater per line, in order, fed with the line of the current description. */
    private final List<BiConsumer<HudPanel.Line, Font>> updaters = new ArrayList<>();
    private final List<UiComponent> lineComponents = new ArrayList<>();
    private final List<FieldLine> fields = new ArrayList<>();
    /** Set by the screen while the player moves the focus with Tab, so that the focus is shown. */
    boolean keyboard;
    private int accent;

    HudView() { this(null, () -> { }); }

    HudView(Changes changes, Runnable activated) {
        this.changes = changes;
        this.activated = activated;
    }

    static UiTheme theme() { return FbiTheme.THEME; }

    /** The lib panel of the last description. */
    Panel root() { return panel; }

    /** Text boxes of the panel, in line order. */
    List<FieldLine> fields() { return fields; }

    /** Applies a new description; true when the tree was rebuilt. */
    boolean update(HudPanel next, Font font, int x, int y) {
        spec = next;
        accent = next.accent();
        String nextShape = shape(next);
        boolean rebuild = panel == null || !nextShape.equals(shape);
        if (rebuild) {
            shape = nextShape;
            build(font);
        }
        Map<String, Integer> seenLabels = new HashMap<>();
        for (int index = 0; index < updaters.size(); index++) {
            updaters.get(index).accept(next.lines.get(index), font);
            keyRows(lineComponents.get(index), seenLabels);
        }
        if (rebuild || panel.bounds().x() != x || panel.bounds().y() != y) {
            panel.layout(font, theme(), new Bounds(x, y, next.width(), next.height()));
        }
        return rebuild;
    }

    void render(GuiGraphics graphics, Font font, double mouseX, double mouseY) {
        panel.render(new UiContext(graphics, font, theme(), mouseX, mouseY, graphics.guiWidth(),
                graphics.guiHeight()));
    }

    /** Rows may share a label (two auxiliary scanners): key the change highlight by label and occurrence. */
    private void keyRows(UiComponent component, Map<String, Integer> seenLabels) {
        component.visitComponents(child -> {
            if (child instanceof RowLine row) {
                row.key = row.spec.label() + "#" + seenLabels.merge(row.spec.label(), 1, Integer::sum);
            }
        });
    }

    private static String shape(HudPanel panel) {
        StringBuilder shape = new StringBuilder().append(panel.width());
        for (HudPanel.Line line : panel.lines) shape.append('|').append(shapeOf(panel, line));
        return shape.toString();
    }

    private static String shapeOf(HudPanel panel, HudPanel.Line line) {
        return switch (line) {
            case HudPanel.Header ignored -> "H";
            case HudPanel.Highlight ignored -> "h";
            case HudPanel.Section section -> "S" + section.title() + (section.info() != null);
            case HudPanel.Row ignored -> "r";
            case HudPanel.Choice ignored -> "c";
            case HudPanel.Stepper stepper -> "s" + stepper.label();
            case HudPanel.Buttons buttons -> "b" + buttons.labels().size();
            case HudPanel.Note ignored -> "n";
            case HudPanel.Link link -> "k" + link.label();
            case HudPanel.Slots slots -> "o" + slots.label() + slots.count();
            case HudPanel.Field field -> "f" + field.placeholder();
            case HudPanel.Scrolled scrolled -> {
                StringBuilder rows = new StringBuilder("l").append(scrolled.shown())
                        .append(scrolled.rows() > scrolled.visible());
                for (int row = scrolled.first(); row < scrolled.first() + scrolled.shown(); row++) {
                    rows.append(shapeOf(scrolled.content(), scrolled.content().lines.get(row)));
                }
                yield rows.toString();
            }
        };
    }

    private void build(Font font) {
        updaters.clear();
        lineComponents.clear();
        Map<String, FieldLine> kept = new HashMap<>();
        for (FieldLine field : fields) kept.put(field.spec.label(), field);
        fields.clear();
        var column = new com.radaeli.ruilib.ui.Column(0);
        for (HudPanel.Line line : spec.lines) column.add(line(line, font, kept));
        panel = new Panel(column, new Insets(PAD, PAD, PAD - 2, PAD));
    }

    private UiComponent line(HudPanel.Line line, Font font, Map<String, FieldLine> kept) {
        UiComponent component = switch (line) {
            case HudPanel.Header ignored -> {
                var header = new HeaderLine();
                updaters.add((next, f) -> header.spec = (HudPanel.Header) next);
                yield header;
            }
            case HudPanel.Highlight ignored -> {
                var text = new TextLine();
                updaters.add((next, f) -> {
                    var highlight = (HudPanel.Highlight) next;
                    text.set("» " + highlight.text(), highlight.color());
                });
                yield text;
            }
            case HudPanel.Note ignored -> {
                var text = new TextLine();
                updaters.add((next, f) -> text.set(((HudPanel.Note) next).text(),
                        withAlpha(palette().mutedText(), 0xB0)));
                yield text;
            }
            case HudPanel.Section section -> {
                var title = new SectionLine(section, font);
                updaters.add((next, f) -> { });
                yield title;
            }
            case HudPanel.Row ignored -> {
                var row = new RowLine();
                updaters.add((next, f) -> row.spec = (HudPanel.Row) next);
                yield row;
            }
            case HudPanel.Choice ignored -> {
                var choice = new ChoiceLine();
                updaters.add((next, f) -> choice.spec = (HudPanel.Choice) next);
                yield choice;
            }
            case HudPanel.Stepper stepper -> stepper(stepper);
            case HudPanel.Buttons buttons -> buttons(buttons);
            case HudPanel.Field field -> {
                FieldLine old = kept.get(field.label());
                var input = old != null && old.spec.placeholder().equals(field.placeholder()) ? old : new FieldLine(field);
                fields.add(input);
                updaters.add((next, f) -> input.set((HudPanel.Field) next));
                yield input;
            }
            case HudPanel.Link link -> {
                var frequency = new LinkLine(link);
                updaters.add((next, f) -> frequency.set((HudPanel.Link) next));
                yield frequency;
            }
            case HudPanel.Slots slots -> {
                var row = new SlotsLine(slots);
                updaters.add((next, f) -> row.set((HudPanel.Slots) next));
                yield row;
            }
            case HudPanel.Scrolled scrolled -> scrollList(scrolled, font, kept);
        };
        lineComponents.add(component);
        return component;
    }

    /** The lib stepper counts presses; the screen owns the value and only hears which way it went. */
    private UiComponent stepper(HudPanel.Stepper line) {
        HudPanel.Stepper[] current = {line};
        int[] last = {0};
        var stepper = new Stepper<>(Component.literal(line.label()), 0, new Stepper.Model<Integer>() {
            @Override public Integer step(Integer value, int delta) { return value + delta; }

            @Override public Component format(Integer value) { return Component.literal(current[0].value()); }
        }, value -> {
            Runnable action = value > last[0] ? current[0].plus() : current[0].minus();
            last[0] = value;
            activated.run();
            action.run();
        }).setShiftMultiplier(1);
        updaters.add((next, font) -> current[0] = (HudPanel.Stepper) next);
        // One pixel up, so its text sits on the same line as every other row's.
        return new Cell(stepper, -1, ROW, ROW);
    }

    private UiComponent buttons(HudPanel.Buttons line) {
        HudPanel.Buttons[] current = {line};
        int gap = 4, count = line.labels().size();
        int width = (spec.width() - 2 * PAD - gap * (count - 1)) / Math.max(1, count);
        var row = new com.radaeli.ruilib.ui.Row(gap);
        List<Button> buttons = new ArrayList<>();
        for (int index = 0; index < count; index++) {
            int which = index;
            var button = new Button(Component.literal(line.labels().get(index)), () -> {
                activated.run();
                current[0].actions().get(which).run();
            });
            button.setPreferredSize(width, BUTTON);
            buttons.add(row.add(button));
        }
        updaters.add((next, font) -> {
            current[0] = (HudPanel.Buttons) next;
            for (int index = 0; index < buttons.size(); index++) {
                buttons.get(index).setLabel(Component.literal(fit(font, current[0].labels().get(index), width - 6)));
            }
        });
        return new Cell(row, BUTTON_ABOVE, BUTTON, BUTTON_ABOVE + BUTTON + BUTTON_BELOW);
    }

    private UiComponent scrollList(HudPanel.Scrolled line, Font font, Map<String, FieldLine> kept) {
        var list = new ScrollList();
        list.spec = line;
        List<BiConsumer<HudPanel.Line, Font>> rows = new ArrayList<>();
        for (int row = line.first(); row < line.first() + line.shown(); row++) {
            // Each row is built like a top level line, then moved from the panel's lists into this list's.
            list.add(line(line.content().lines.get(row), font, kept));
            rows.add(updaters.removeLast());
            lineComponents.removeLast();
        }
        updaters.add((next, f) -> {
            list.spec = (HudPanel.Scrolled) next;
            for (int row = 0; row < rows.size(); row++) {
                rows.get(row).accept(list.spec.content().lines.get(list.spec.first() + row), f);
            }
        });
        return list;
    }

    /** Help text under the mouse in panel coordinates, or null. */
    String tooltipAt(Font font, double mouseX, double mouseY) {
        for (int index = 0; index < lineComponents.size(); index++) {
            UiComponent component = lineComponents.get(index);
            HudPanel.Line line = spec.lines.get(index);
            if (component instanceof ScrollList list) {
                String tooltip = list.tooltipAt(font, mouseX, mouseY);
                if (tooltip != null) return tooltip;
                continue;
            }
            if (component instanceof SectionLine section && section.box != null
                    && section.box.bounds().contains(mouseX, mouseY)) {
                return ((HudPanel.Section) line).info();
            }
            if (component instanceof SlotsLine slots) {
                String hint = slots.hintAt(mouseX, mouseY);
                if (hint != null) return hint.isEmpty() ? null : hint;
            }
            if (component instanceof LinkLine link) {
                // Over a slot the line says nothing of its own: the item names itself.
                String hint = link.hintAt(mouseX, mouseY);
                if (hint != null) return hint.isEmpty() ? null : hint;
            }
            String tooltip = spec.tooltips.get(index);
            if (tooltip == null) continue;
            Bounds b = component.bounds();
            // A section's tooltip belongs to its title, not to the divider space above it.
            int textTop = line instanceof HudPanel.Section ? b.y() + SECTION_LEAD : b.y();
            if (mouseX >= b.x() - 4 && mouseX < tooltipRight(line, font, b)
                    && mouseY >= textTop - 1 && mouseY < b.bottom() - 1) {
                return tooltip;
            }
        }
        return null;
    }

    /**
     * Right edge of a line's tooltip area. Lines with a value or slots keep the tooltip on the
     * label, so it never covers the value or the arrows the mouse is about to click.
     */
    private static int tooltipRight(HudPanel.Line line, Font font, Bounds b) {
        return switch (line) {
            case HudPanel.Stepper stepper -> Stepper.layout(font, theme(),
                    new Bounds(b.x(), b.y() - 1, b.width(), ROW), Component.literal(stepper.label()),
                    Component.literal(stepper.value())).labelRight();
            case HudPanel.Row row -> b.x() + font.width(fit(font, row.label(), b.width() / 2)) + 2;
            case HudPanel.Field field -> b.x() + font.width(fit(font, field.label(), b.width() / 3)) + 2;
            case HudPanel.Link link -> b.x() + font.width(fit(font, link.label(), b.width() / 3)) + 2;
            case HudPanel.Slots slots -> b.x() + font.width(fit(font, slots.label(), b.width() / 3)) + 2;
            default -> b.right() + 2;
        };
    }

    /** The title plate of every screen: lighter metal, a brass rule, the status socket before the title. */
    static void paintHeader(GuiGraphics g, Font font, Bounds b, String title, String meta, int accent) {
        UiPalette palette = palette();
        g.fill(b.x() - PAD + 1, b.y() - PAD + 1, b.right() + PAD - 1, b.y() + HEADER - 3, FbiTheme.METAL_MID);
        g.fill(b.x() - PAD + 1, b.y() + HEADER - 3, b.right() + PAD - 1, b.y() + HEADER - 2, FbiTheme.BRASS_DARK);
        socket(g, b.x(), b.y() + 1, accent);
        int titleLeft = b.x() + SOCKET + 4;
        int metaWidth = font.width(meta);
        g.drawString(font, fit(font, title, b.right() - titleLeft - metaWidth - 6), titleLeft, b.y() + 1,
                palette.text(), false);
        g.drawString(font, meta, b.right() - metaWidth, b.y() + 1, palette.mutedText(), false);
    }

    /** Status socket of the header: dark ring and a lit core with a glint, steady in every state. */
    private static void socket(GuiGraphics g, int x, int y, int accent) {
        int core = FbiTheme.socket(accent);
        g.fill(x, y, x + SOCKET, y + SOCKET, FbiTheme.METAL_DEEP);
        g.fill(x + 1, y + 1, x + SOCKET - 1, y + SOCKET - 1, core);
        g.fill(x + 2, y + 2, x + 3, y + 3, lerp(core, 0xFFFFFFFF, 0.55f));
    }

    private static boolean activationKey(int keyCode) {
        return keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER
                || keyCode == GLFW.GLFW_KEY_SPACE;
    }

    // --- Components ----------------------------------------------------------------------------

    /** A line of fixed height across the panel. */
    private abstract static class LineComponent extends UiComponent {
        private final int height;

        LineComponent(int height) { this.height = height; }

        @Override
        protected UiSize measureIntrinsic(Font font, UiTheme theme, int maxWidth, int maxHeight) {
            return new UiSize(maxWidth, height);
        }
    }

    /** Places a lib component {@code top} pixels into a line of fixed height. */
    private static final class Cell extends UiContainer {
        private final int top, childHeight, height;

        Cell(UiComponent child, int top, int childHeight, int height) {
            add(child);
            this.top = top;
            this.childHeight = childHeight;
            this.height = height;
        }

        @Override
        protected UiSize measureIntrinsic(Font font, UiTheme theme, int maxWidth, int maxHeight) {
            return new UiSize(maxWidth, height);
        }

        @Override
        protected void layoutChildren(Font font, UiTheme theme) {
            children().getFirst().layout(font, theme,
                    new Bounds(bounds().x(), bounds().y() + top, bounds().width(), childHeight));
        }
    }

    private final class HeaderLine extends LineComponent {
        HudPanel.Header spec;

        HeaderLine() { super(HEADER); }

        @Override
        public void render(UiContext context) {
            paintHeader(context.graphics(), context.font(), bounds(), spec.title(), spec.meta(), accent);
        }
    }

    private static final class TextLine extends LineComponent {
        private String text = "";
        private int color;

        TextLine() { super(ROW); }

        void set(String text, int color) {
            this.text = text;
            this.color = color;
        }

        @Override
        public void render(UiContext context) {
            context.graphics().drawString(context.font(), fit(context.font(), text, bounds().width()),
                    bounds().x(), bounds().y(), color, false);
        }
    }

    /** The lib's divider, the uppercase title and, when the section explains itself, the lib's "?" box. */
    private static final class SectionLine extends UiContainer {
        private final String title;
        private final Divider rule = add(new Divider(Divider.Orientation.HORIZONTAL, 1, null,
                Insets.symmetric(0, DIVIDER_SPACING)));
        private final InfoBox box;
        private String heading;

        SectionLine(HudPanel.Section section, Font font) {
            title = section.title().toUpperCase(Locale.ROOT);
            box = section.info() == null ? null : add(new InfoBox(Component.literal(section.info())));
            heading = title;
        }

        @Override
        protected UiSize measureIntrinsic(Font font, UiTheme theme, int maxWidth, int maxHeight) {
            return new UiSize(maxWidth, SECTION_LEAD + ROW + SECTION_TITLE_PAD);
        }

        @Override
        protected void layoutChildren(Font font, UiTheme theme) {
            Bounds b = bounds();
            rule.layout(font, theme, new Bounds(b.x(), b.y(), b.width(), SECTION_LEAD));
            heading = fit(font, title, box == null ? b.width() : b.width() - InfoBox.SIZE - 4);
            if (box != null) {
                box.layout(font, theme, new Bounds(b.x() + font.width(heading) + 4, b.y() + SECTION_LEAD - 1,
                        InfoBox.SIZE, InfoBox.SIZE));
            }
        }

        @Override
        public void render(UiContext context) {
            super.render(context);
            context.graphics().drawString(context.font(), heading, bounds().x(), bounds().y() + SECTION_LEAD,
                    FbiTheme.BRASS, false);
        }
    }

    /** Muted label and right aligned value; clickable when the line has an action. */
    private final class RowLine extends LineComponent {
        HudPanel.Row spec;
        String key = "";

        RowLine() { super(ROW); }

        @Override
        public void render(UiContext context) {
            UiPalette palette = palette();
            GuiGraphics g = context.graphics();
            Font font = context.font();
            int left = bounds().x(), right = bounds().right(), y = bounds().y();
            boolean lit = spec.action() != null && (over(context.mouseX(), context.mouseY())
                    || keyboard && isFocused());
            if (lit) g.fill(left - 4, y - 1, right + 2, y + ROW - 1, withAlpha(palette.buttonHover(), 0x80));
            float changed = changes == null ? 0 : changes.intensity(key, spec.value());
            if (changed > 0) g.fill(left - 5, y, left - 3, y + 8, withAlpha(palette.warning(), (int) (0xFF * changed)));
            String label = fit(font, spec.label(), bounds().width() / 2);
            g.drawString(font, label, left, y, palette.mutedText(), false);
            String value = fit(font, spec.value(), right - (left + font.width(label) + 6));
            g.drawString(font, value, right - font.width(value), y, lerp(spec.color(), palette.warning(), changed), false);
        }

        private boolean over(double x, double y) {
            return x >= bounds().x() - 4 && x < bounds().right() + 2 && y >= bounds().y() - 1
                    && y < bounds().y() + ROW - 1;
        }

        private boolean activate() {
            if (spec.action() == null) return false;
            activated.run();
            spec.action().run();
            return true;
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            return button == 0 && over(mouseX, mouseY) && activate();
        }

        @Override
        public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
            return isFocused() && activationKey(keyCode) && activate();
        }

        @Override
        public boolean isFocusable() { return spec != null && spec.action() != null; }
    }

    /** One option of an exclusive list, with the lib's radio mark. */
    private final class ChoiceLine extends LineComponent {
        HudPanel.Choice spec;

        ChoiceLine() { super(ROW); }

        @Override
        public void render(UiContext context) {
            UiPalette palette = palette();
            GuiGraphics g = context.graphics();
            Font font = context.font();
            int left = bounds().x(), right = bounds().right(), y = bounds().y();
            boolean hover = spec.enabled() && spec.action() != null && over(context.mouseX(), context.mouseY());
            boolean focus = keyboard && isFocused();
            if (hover || focus) g.fill(left - 4, y - 1, right + 2, y + ROW - 1, withAlpha(palette.buttonHover(), 0x80));
            int color = !spec.enabled() ? palette.disabled() : spec.selected() ? palette.text() : palette.mutedText();
            UiPaint.radio(context, new Bounds(left, y, Radio.INDICATOR, Radio.INDICATOR), spec.selected(), hover,
                    spec.enabled(), focus);
            int labelLeft = left + Radio.INDICATOR + 4;
            if (spec.button() != null) {
                Bounds button = buttonBounds(font);
                boolean over = spec.enabled() && button.contains(context.mouseX(), context.mouseY());
                int edge = spec.buttonActive() ? FbiTheme.BRASS_BRIGHT : over ? palette.text() : palette.divider();
                int fill = spec.buttonActive() ? withAlpha(FbiTheme.BRASS, over ? 0xB0 : 0x80)
                        : over ? withAlpha(palette.buttonHover(), 0xC0) : withAlpha(palette.buttonHover(), 0x50);
                g.fill(button.x(), button.y(), button.right(), button.bottom(), edge);
                g.fill(button.x() + 1, button.y() + 1, button.right() - 1, button.bottom() - 1, fill);
                g.drawString(font, spec.button(), button.x() + 4, button.y() + 2,
                        spec.buttonActive() ? palette.text() : palette.mutedText(), false);
                g.drawString(font, fit(font, spec.label(), button.x() - labelLeft - 6), labelLeft, y, color, false);
                return;
            }
            // The note never takes more than half the row, and the label gets what the note leaves.
            String note = fit(font, spec.note(), (right - labelLeft) / 2);
            int noteWidth = font.width(note);
            g.drawString(font, fit(font, spec.label(), right - labelLeft - noteWidth - 6), labelLeft, y, color, false);
            g.drawString(font, note, right - noteWidth, y,
                    spec.enabled() ? palette.mutedText() : palette.disabled(), false);
        }

        private boolean over(double x, double y) {
            return x >= bounds().x() - 4 && x < bounds().right() + 2 && y >= bounds().y() - 1
                    && y < bounds().y() + ROW - 1;
        }

        /** The button at the right end of the row: its text and 4 px of air on each side. */
        private Bounds buttonBounds(Font font) {
            int width = font.width(spec.button()) + 8;
            return new Bounds(bounds().right() - width, bounds().y() - 1, width, ROW);
        }

        private boolean run(Runnable action) {
            if (!spec.enabled() || action == null) return false;
            activated.run();
            action.run();
            return true;
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (!over(mouseX, mouseY)) return false;
            if (spec.button() != null && buttonBounds(net.minecraft.client.Minecraft.getInstance().font).contains(mouseX, mouseY)) {
                return button == 0 && run(spec.buttonAction());
            }
            return button == 0 ? run(spec.action()) : button == 1 && run(spec.secondary());
        }

        @Override
        public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
            return isFocused() && activationKey(keyCode) && run(spec.action());
        }

        @Override
        public boolean isFocusable() { return spec != null && spec.enabled() && spec.action() != null; }
    }

    /** Label and the lib's text field. */
    static final class FieldLine extends UiContainer {
        HudPanel.Field spec;
        final TextField input;
        /** True while the description's value is being copied into the field, which is not typing. */
        private boolean syncing;

        FieldLine(HudPanel.Field spec) {
            this.spec = spec;
            input = add(new TextField(Component.literal(spec.placeholder())));
            input.setResponder(value -> {
                if (!syncing) this.spec.edit().accept(value);
            });
        }

        void set(HudPanel.Field next) {
            spec = next;
            input.setInvalid(next.invalid());
            if (!input.value().equals(next.value())) {
                syncing = true;
                input.setValue(next.value());
                syncing = false;
            }
        }

        @Override
        protected UiSize measureIntrinsic(Font font, UiTheme theme, int maxWidth, int maxHeight) {
            return new UiSize(maxWidth, FIELD);
        }

        @Override
        protected void layoutChildren(Font font, UiTheme theme) {
            int boxLeft = bounds().x() + bounds().width() / 3 + 4;
            input.layout(font, theme, new Bounds(boxLeft, bounds().y() - 1, bounds().right() - boxLeft, FIELD - 2));
        }

        @Override
        public void render(UiContext context) {
            Font font = context.font();
            int y = bounds().y() + 2;
            context.graphics().drawString(font, fit(font, spec.label(), bounds().width() / 3), bounds().x(), y,
                    palette().mutedText(), false);
            super.render(context);
            if (input.value().isEmpty() && !input.isFocused()) {
                Bounds box = input.bounds();
                context.graphics().drawString(font, fit(font, spec.placeholder(), box.width() - 8), box.x() + 4, y,
                        palette().disabled(), false);
            }
        }
    }

    /** A row of ghost slots (see {@link HudPanel.Slots}), after the label; shift-click on the inventory fills them. */
    private final class SlotsLine extends UiContainer implements com.radaeli.ruilib.ui.QuickFillTarget {
        HudPanel.Slots spec;
        private final List<ItemSlot> slots = new ArrayList<>();
        /** True while the screen's own values are being shown, which is not the player editing. */
        private boolean syncing;

        SlotsLine(HudPanel.Slots spec) {
            this.spec = spec;
            for (int index = 0; index < spec.count(); index++) {
                ItemSlot slot = new ItemSlot(index < spec.stacks().size() ? spec.stacks().get(index) : ItemStack.EMPTY);
                slot.setOnItemChanged(ignored -> changed());
                slots.add(slot);
                add(slot);
            }
        }

        private void changed() {
            if (syncing) return;
            activated.run();
            List<ItemStack> stacks = new ArrayList<>();
            for (ItemSlot slot : slots) if (!slot.itemStack().isEmpty()) stacks.add(slot.itemStack());
            spec.change().accept(stacks);
        }

        void set(HudPanel.Slots next) {
            spec = next;
            syncing = true;
            for (int index = 0; index < slots.size(); index++) {
                slots.get(index).setItemStack(index < next.stacks().size() ? next.stacks().get(index) : ItemStack.EMPTY);
            }
            syncing = false;
        }

        String hintAt(double x, double y) {
            for (ItemSlot slot : slots) {
                if (slot.bounds().contains(x, y)) return slot.itemStack().isEmpty() ? spec.hint() : "";
            }
            return null;
        }

        @Override public List<ItemSlot> quickFillSlots() { return slots; }

        /** Fills the first empty slot with an item the row does not hold yet. */
        @Override
        public boolean quickFill(ItemStack stack) {
            if (!isEnabled() || stack.isEmpty()) return false;
            for (ItemSlot slot : slots) if (ItemStack.isSameItem(slot.itemStack(), stack)) return false;
            for (ItemSlot slot : slots) {
                if (slot.itemStack().isEmpty()) {
                    slot.setItemStack(stack);
                    return true;
                }
            }
            return false;
        }

        @Override
        protected UiSize measureIntrinsic(Font font, UiTheme theme, int maxWidth, int maxHeight) {
            return new UiSize(maxWidth, SLOTS_LINE);
        }

        @Override
        protected void layoutChildren(Font font, UiTheme theme) {
            int gap = 1;
            int left = bounds().x() + (bounds().width() - (slots.size() * SLOT + (slots.size() - 1) * gap)) / 2;
            for (int index = 0; index < slots.size(); index++) {
                slots.get(index).layout(font, theme,
                        new Bounds(left + index * (SLOT + gap), bounds().y(), SLOT, SLOT));
            }
        }
    }

    /** The R-UI Lib frequency slots of a {@link HudPanel.Link}, after its label and before its state. */
    private final class LinkLine extends UiContainer {
        HudPanel.Link spec;
        private final RedstoneLinkFrequencySlots slots;
        /** True while the screen's own values are being shown, which is not the player editing. */
        private boolean syncing;

        LinkLine(HudPanel.Link spec) {
            this.spec = spec;
            slots = new RedstoneLinkFrequencySlots(spec.first(), spec.second())
                    .setGap(LINK_GAP)
                    .setFirstBackgroundColor(new UiColor(FIRST_FREQUENCY_COLOR))
                    .setSecondBackgroundColor(new UiColor(SECOND_FREQUENCY_COLOR));
            slots.setOnFrequencyChanged((first, second) -> {
                if (syncing) return;
                activated.run();
                this.spec.change().accept(first, second);
            });
            add(slots);
        }

        void set(HudPanel.Link next) {
            spec = next;
            syncing = true;
            slots.setFrequency(next.first(), next.second());
            syncing = false;
        }

        /** The hint of an empty slot under the mouse, "" over a filled one, null off the slots. */
        String hintAt(double x, double y) {
            for (ItemSlot slot : slots.quickFillSlots()) {
                if (slot.bounds().contains(x, y)) return slot.itemStack().isEmpty() ? spec.hint() : "";
            }
            return null;
        }

        private int slotsLeft(Font font) {
            return bounds().x() + font.width(fit(font, spec.label(), bounds().width() / 3)) + 6;
        }

        @Override
        protected UiSize measureIntrinsic(Font font, UiTheme theme, int maxWidth, int maxHeight) {
            return new UiSize(maxWidth, HudView.this.spec.lineHeight(spec));
        }

        @Override
        protected void layoutChildren(Font font, UiTheme theme) {
            slots.layout(font, theme, new Bounds(slotsLeft(font), bounds().y(), 2 * SLOT + LINK_GAP, SLOT));
        }

        @Override
        public void render(UiContext context) {
            GuiGraphics g = context.graphics();
            Font font = context.font();
            int textY = bounds().y() + (SLOT - 8) / 2;
            g.drawString(font, fit(font, spec.label(), bounds().width() / 3), bounds().x(), textY,
                    palette().mutedText(), false);
            super.render(context);
            if (spec.note().isEmpty()) return;
            String note = fit(font, spec.note(), bounds().right() - slots.bounds().right() - 4);
            g.drawString(font, note, bounds().right() - font.width(note), textY, spec.noteColor(), false);
        }
    }

    /**
     * A window of rows with its scrollbar. The screen owns the first row, so the list reopens where it
     * was; rows are whole, which also keeps it free of scissoring under the scale of a tall panel.
     */
    private final class ScrollList extends UiContainer {
        HudPanel.Scrolled spec;
        private boolean dragging;

        @Override
        protected UiSize measureIntrinsic(Font font, UiTheme theme, int maxWidth, int maxHeight) {
            return new UiSize(maxWidth, spec.shown() * ROW);
        }

        private boolean scrollable() { return spec.rows() > spec.visible(); }

        @Override
        protected void layoutChildren(Font font, UiTheme theme) {
            int width = bounds().width() - (scrollable() ? 5 : 0);
            int y = bounds().y();
            for (UiComponent row : children()) {
                row.layout(font, theme, new Bounds(bounds().x(), y, width, ROW));
                y += ROW;
            }
        }

        private HudPanel.ScrollBar bar() {
            int top = bounds().y() - 1, right = bounds().right();
            return new HudPanel.ScrollBar(right - 2, top, right, top + spec.shown() * ROW + 1, spec.rows(),
                    spec.visible(), spec.scrollTo());
        }

        String tooltipAt(Font font, double mouseX, double mouseY) {
            for (int row = 0; row < children().size(); row++) {
                String tooltip = spec.content().tooltips.get(spec.first() + row);
                Bounds b = children().get(row).bounds();
                if (tooltip != null && mouseX >= b.x() - 4 && mouseX < b.right() + 2
                        && mouseY >= b.y() - 1 && mouseY < b.y() + ROW - 1) {
                    return tooltip;
                }
            }
            return null;
        }

        @Override
        public void render(UiContext context) {
            super.render(context);
            if (!scrollable()) return;
            HudPanel.ScrollBar bar = bar();
            int track = bar.y1() - bar.y0();
            int thumb = thumbHeight(track, spec.rows(), spec.visible());
            int thumbTop = bar.y0() + Math.round((track - thumb) * spec.first() / (float) (spec.rows() - spec.visible()));
            GuiGraphics g = context.graphics();
            g.fill(bar.x0(), bar.y0(), bar.x1(), bar.y1(), palette().divider());
            g.fill(bar.x0(), thumbTop, bar.x1(), thumbTop + thumb,
                    dragging || bar.contains(context.mouseX(), context.mouseY()) ? FbiTheme.BRASS_BRIGHT : FbiTheme.BRASS);
        }

        @Override
        public UiComponent hitTest(double mouseX, double mouseY) {
            if (spec != null && scrollable() && bar().contains(mouseX, mouseY) && bounds().contains(mouseX, mouseY)) {
                return this;
            }
            return super.hitTest(mouseX, mouseY);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (button != 0 || !scrollable() || !bar().contains(mouseX, mouseY)) return false;
            dragging = true;
            bar().dragTo(mouseY);
            return true;
        }

        @Override
        public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
            if (!dragging || button != 0) return false;
            bar().dragTo(mouseY);
            return true;
        }

        @Override
        public boolean mouseReleased(double mouseX, double mouseY, int button) {
            if (!dragging || button != 0) return false;
            dragging = false;
            return true;
        }

        @Override
        public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
            if (!scrollable() || scrollY == 0 || !bounds().contains(mouseX, mouseY)) return false;
            // Wheel up moves the list towards its first row.
            int next = spec.first() + (scrollY > 0 ? -1 : 1);
            spec.scrollTo().accept(Math.clamp(next, 0, spec.rows() - spec.visible()));
            return true;
        }
    }
}
