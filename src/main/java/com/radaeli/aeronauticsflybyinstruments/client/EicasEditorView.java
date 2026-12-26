package com.radaeli.aeronauticsflybyinstruments.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemSource;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasLayout;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasRanges;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData.Page;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData.Widget;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasWidgetType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The EICAS editor (docs/eicas-plan.md §7): page tabs on top, the widget palette on the left, the screen itself in the
 * middle (drawn by {@link EicasDisplayLayout} with sample readings, the slot grid over it), the properties of the
 * selection on the right, and the hidden widgets, the status line and Undo / Cancel / Apply at the bottom.
 *
 * <p>Gestures: drag a widget from the palette onto the screen; drag a widget to move it; drag a corner to resize it;
 * a refused place shows in red and nothing moves. Delete removes the selection, Ctrl+Z undoes one step, the arrows
 * nudge it. With nothing selected the right column edits the page and the screen (name, auto-page, day / night). Hover
 * a source to outline its block in the world; hold Alt to hide the editor and look. Nothing reaches the table until
 * Apply; the server validates again and answers with the layout it kept or the reason it refused.
 */
public final class EicasEditorView extends Screen {
    static final String KEY = "gui.aeronautics_fly_by_instruments.eicas.";

    /** A source the screen can read, as the server lists it; {@code blocks} are world positions to outline. */
    public record SourceOption(String key, String label, String kind, String where, List<BlockPos> blocks) {}

    /** What the editor works on, from the server's screen payload. */
    public record Session(BlockPos table, int column, int row, java.util.UUID token, int cellsW, int cellsH, int slotsW,
                          int slotsH, EicasScreenData layout, List<SourceOption> sources,
                          EicasScreenData.Limits limits) {}

    /** How Apply reaches the server: the edited layout of this session. */
    public interface Sender {
        void send(Session session, EicasScreenData layout);
    }

    // --- Theme -------------------------------------------------------------------------------------------------------
    private static final int BG = 0xE6141416, PANEL = 0xF2262628, CARD = FbiTheme.METAL_MID, BORDER = FbiTheme.BRASS_SHADE,
            DIVIDER = FbiTheme.METAL_EDGE, TEXT = FbiTheme.PARCHMENT, MUTED = FbiTheme.CANVAS, ACCENT = FbiTheme.BRASS,
            BUTTON = FbiTheme.METAL_LIGHT, HOVER = FbiTheme.IRON_LIGHT, OK = FbiTheme.GREEN, ERROR = FbiTheme.REDSTONE,
            WARN = FbiTheme.BRASS_BRIGHT;
    private static final int MARGIN = 8, TOP = 22, BOTTOM = 24, LEFT_W = 92, RIGHT_W = 156, GAP = 6;

    private final Session session;
    private final Sender sender;
    final EicasEditorModel model;
    private final Map<String, SourceOption> options = new HashMap<>();

    /** Clickable areas of this frame, rebuilt every render. */
    private final List<Hit> hits = new ArrayList<>();
    private record Hit(int x0, int y0, int x1, int y1, Runnable action, String tooltip, SourceOption source) {
        boolean contains(double x, double y) { return x >= x0 && x < x1 && y >= y0 && y < y1; }
    }

    // Canvas geometry of this frame (GUI pixels): lens origin and scale (GUI px per DP).
    private float canvasX, canvasY, canvasScale;
    private EicasDisplayLayout.Frame frame;

    private enum Drag { NONE, NEW, MOVE, RESIZE }
    private Drag drag = Drag.NONE;
    private EicasWidgetType dragType;
    private int dragIndex = -1, grabX, grabY, corner;
    /** The candidate rectangle {x, y, w, h} in slots while dragging, and whether it fits. */
    private int[] ghost;
    private boolean ghostFits;

    private String status = "";
    private int statusColor = MUTED;
    private boolean waiting;
    private int sourceScroll;
    private int propertiesTop;

    private EditBox labelBox, textBox, subLabelsBox, pageNameBox;
    /** Which selection the fields were built for. */
    private int fieldsFor = -2, fieldsPage = -1;

    public EicasEditorView(Session session, Sender sender) {
        super(Component.translatable(KEY + "title"));
        this.session = session;
        this.sender = sender;
        this.model = new EicasEditorModel(session.layout(), session.slotsW(), session.slotsH(), session.limits());
        for (var option : session.sources()) options.put(option.key(), option);
    }

    private Runnable closed = () -> { };

    void onClosed(Runnable action) { closed = action; }

    @Override
    public void removed() {
        EicasSourceHighlight.clear();
        closed.run();
        super.removed();
    }

    boolean isFor(BlockPos table, int column, int row) {
        return session.table().equals(table) && session.column() == column && session.row() == row;
    }

    /** The server's answer to Apply: the layout it kept, or null and the reason it refused. */
    public void applied(EicasScreenData accepted, String reason) {
        waiting = false;
        if (accepted != null) {
            model.accepted(accepted);
            message(tr("applied"), OK);
        } else {
            message(tr("refused", reason == null ? "" : reason), ERROR);
        }
        fieldsFor = -2;
    }

    // --- Layout -----------------------------------------------------------------------------------------------------

    private int left() { return MARGIN; }

    private int right() { return width - MARGIN; }

    private int top() { return MARGIN; }

    private int bottom() { return height - MARGIN; }

    private int canvasLeft() { return left() + LEFT_W + GAP; }

    private int canvasRight() { return right() - RIGHT_W - GAP; }

    private int bodyTop() { return top() + TOP; }

    private int bodyBottom() { return bottom() - BOTTOM; }

    @Override
    protected void init() {
        fieldsFor = -2;
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void onClose() {
        EicasSourceHighlight.clear();
        super.onClose();
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (peeking()) return;
        graphics.fill(0, 0, width, height, 0x99000000);
    }

    private static boolean peeking() {
        long window = Minecraft.getInstance().getWindow().getWindow();
        return GLFW.glfwGetKey(window, GLFW.GLFW_KEY_LEFT_ALT) == GLFW.GLFW_PRESS
                || GLFW.glfwGetKey(window, GLFW.GLFW_KEY_RIGHT_ALT) == GLFW.GLFW_PRESS;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        if (peeking()) {
            graphics.drawCenteredString(font, tr("peeking"), width / 2, height - 20, WARN);
            return;
        }
        hits.clear();
        syncFields();
        frame(graphics, left(), top(), right(), bottom());
        tabs(graphics, mouseX, mouseY);
        palette(graphics, mouseX, mouseY);
        canvas(graphics, mouseX, mouseY);
        properties(graphics, mouseX, mouseY);
        footer(graphics, mouseX, mouseY);
        for (var widget : renderables) widget.render(graphics, mouseX, mouseY, partialTick);
        if (drag == Drag.NEW && dragType != null && ghost == null) {
            graphics.drawString(font, name(dragType), mouseX + 8, mouseY + 4, WARN);
        }
        hoverSource(mouseX, mouseY);
        tooltip(graphics, mouseX, mouseY);
    }

    private void frame(GuiGraphics g, int x0, int y0, int x1, int y1) {
        g.fill(x0, y0, x1, y1, BG);
        g.renderOutline(x0, y0, x1 - x0, y1 - y0, BORDER);
        g.fill(x0 + 1, y0 + TOP - 1, x1 - 1, y0 + TOP, DIVIDER);
        g.fill(x0 + 1, y1 - BOTTOM, x1 - 1, y1 - BOTTOM + 1, DIVIDER);
    }

    // --- Page tabs --------------------------------------------------------------------------------------------------

    private void tabs(GuiGraphics g, int mx, int my) {
        int x = left() + 6, y = top() + 4;
        String title = tr("heading", session.cellsW(), session.cellsH());
        g.drawString(font, title, x, y + 3, ACCENT);
        x += font.width(title) + 10;
        var pages = model.data().pages();
        for (int i = 0; i < pages.size(); i++) {
            String name = EicasDisplayLayout.name(pages.get(i).name(), i);
            int w = Math.max(28, font.width(name) + 12);
            boolean active = i == model.page();
            int index = i;
            button(g, x, y, w, 14, name, active, mx, my, () -> model.showPage(index), tr("tab_tooltip"));
            x += w + 2;
        }
        if (pages.size() < model.limits().maxPages()) {
            button(g, x, y, 14, 14, "+", false, mx, my, () -> { if (model.addPage()) fieldsFor = -2; }, tr("add_page"));
        }
        int rx = right() - 6;
        rx = rightButton(g, rx, y, tr("mode." + model.data().mode().id()), mx, my, this::cycleMode, tr("mode_tooltip"));
        rx = rightButton(g, rx - 4, y, "⟳ " + tr("turn"), mx, my, this::turn, tr("turn_tooltip"));
        rightButton(g, rx - 4, y, (model.data().autoPage() ? "☑ " : "☐ ") + tr("auto_page"), mx, my,
                () -> model.autoPage(!model.data().autoPage()), tr("auto_page_tooltip"));
    }

    private int rightButton(GuiGraphics g, int rx, int y, String label, int mx, int my, Runnable action, String tip) {
        int w = font.width(label) + 10;
        button(g, rx - w, y, w, 14, label, false, mx, my, action, tip);
        return rx - w;
    }

    /**
     * Turns the screen a quarter clockwise on the table; the server answers with the screen again, which reopens the
     * editor on the turned grid. Unsaved edits would be lost, so it waits for Apply or Undo.
     */
    private void turn() {
        if (model.dirty()) { message(tr("turn_unsaved"), WARN); return; }
        EicasClient.sendAction(session.table(), session.column(), session.row(),
                com.radaeli.aeronauticsflybyinstruments.network.EicasActionPayload.Action.TURN, 1);
    }

    private void cycleMode() {
        var modes = EicasScreenData.DisplayMode.values();
        model.mode(modes[(model.data().mode().ordinal() + 1) % modes.length]);
    }

    // --- Palette ----------------------------------------------------------------------------------------------------

    private void palette(GuiGraphics g, int mx, int my) {
        int x = left() + 4, y = bodyTop() + 4, w = LEFT_W - 8;
        g.drawString(font, tr("widgets"), x, y, MUTED);
        y += 11;
        for (var type : EicasWidgetType.values()) {
            int h = 30;
            boolean hover = mx >= x && mx < x + w && my >= y && my < y + h;
            g.fill(x, y, x + w, y + h, hover ? HOVER : CARD);
            g.renderOutline(x, y, w, h, hover ? ACCENT : DIVIDER);
            // Thumbnail: the widget at its palette size, drawn by the display layout.
            var thumbFrame = EicasDisplayLayout.Frame.ofUnits(type.defaultW() * 2, type.defaultH() * 2);
            float scale = Math.min(26f / thumbFrame.height(), 36f / thumbFrame.width());
            drawDisplay(g, x + 2 + 18, y + 15, scale, thumbFrame,
                    EicasDisplayMock.thumbnail(type).content(type.defaultW(), type.defaultH()));
            g.drawString(font, name(type), x + 42, y + 6, TEXT);
            g.drawString(font, type.minW() + "×" + type.minH() + "+", x + 42, y + 17, MUTED);
            var t = type;
            hits.add(new Hit(x, y, x + w, y + h, () -> startNew(t), tr("palette_tooltip"), null));
            y += h + 3;
        }
        y += 4;
        g.drawString(font, tr("presets"), x, y, MUTED);
        y += 11;
        for (var preset : EicasPresets.Preset.values()) {
            var p = preset;
            button(g, x, y, w, 14, tr("preset." + preset.id()), false, mx, my, () -> preset(p),
                    tr("preset." + preset.id() + "_tooltip"));
            y += 16;
        }
    }

    private void startNew(EicasWidgetType type) {
        if (model.full()) { message(tr("page_full"), ERROR); return; }
        drag = Drag.NEW;
        dragType = type;
        ghost = null;
    }

    private void preset(EicasPresets.Preset preset) {
        var sources = session.sources().stream()
                .map(s -> new EicasPresets.Source(s.key(), s.label(), s.kind())).toList();
        var pages = EicasPresets.build(preset, sources, model.slotsW(), model.slotsH());
        model.preset(pages);
        fieldsFor = -2;
        message(tr("preset_applied", tr("preset." + preset.id())), OK);
    }

    // --- Canvas -----------------------------------------------------------------------------------------------------

    private void canvas(GuiGraphics g, int mx, int my) {
        int x0 = canvasLeft(), x1 = canvasRight(), y0 = bodyTop() + 4, y1 = bodyBottom() - 4;
        int lensW = session.cellsW(), lensH = session.cellsH();
        boolean sideways = model.slotsW() != EicasLayout.slots(lensW, lensH).width();
        float[] lens = EicasFrameMesh.lens(lensW, lensH);
        float lw = lens[2] - lens[0], lh = lens[3] - lens[1];
        frame = EicasDisplayLayout.Frame.ofUnits(sideways ? lh : lw, sideways ? lw : lh);
        canvasScale = Math.min((x1 - x0 - 8) / frame.width(), (y1 - y0 - 8) / frame.height());
        float w = frame.width() * canvasScale, h = frame.height() * canvasScale;
        canvasX = (x0 + x1 - w) / 2;
        canvasY = (y0 + y1 - h) / 2;
        // The carcass rim around the lens, in the frame's brass.
        g.fill((int) canvasX - 3, (int) canvasY - 3, (int) (canvasX + w) + 3, (int) (canvasY + h) + 3, FbiTheme.BRASS_SHADE);
        g.fill((int) canvasX - 2, (int) canvasY - 2, (int) (canvasX + w) + 2, (int) (canvasY + h) + 2, FbiTheme.BRASS_LIGHT);
        drawDisplay(g, canvasX + w / 2, canvasY + h / 2, canvasScale, frame, previewContent());
        grid(g);
        Widget selected = model.selectedWidget();
        if (selected != null && model.shown(selected) && drag != Drag.MOVE && drag != Drag.RESIZE) {
            outline(g, selected.x(), selected.y(), selected.w(), selected.h(), FbiTheme.BRASS_BRIGHT, true);
        }
        if (ghost != null) outline(g, ghost[0], ghost[1], ghost[2], ghost[3], ghostFits ? FbiTheme.BRASS_BRIGHT : ERROR, false);
        if (model.widgets().isEmpty() && drag == Drag.NONE) {
            g.drawCenteredString(font, tr("empty_hint"), (int) (canvasX + w / 2), (int) (canvasY + h + 8), MUTED);
        }
    }

    /** The page with sample readings: sources read as the mock of their kind; a widget without sources shows INOP. */
    private EicasDisplayLayout.Content previewContent() {
        var widgets = model.widgets();
        var readings = new ArrayList<List<com.radaeli.aeronauticsflybyinstruments.systems.EicasReading>>();
        for (var w : widgets) {
            var list = new ArrayList<com.radaeli.aeronauticsflybyinstruments.systems.EicasReading>();
            for (int s = 0; s < w.sources().size(); s++) list.add(sample(w.sources().get(s), s));
            readings.add(list);
        }
        var data = model.data().withActivePage(model.page());
        return new EicasView(data, model.page(), readings, true, EicasDisplayMock.casSample(), List.of())
                .content(model.slotsW(), model.slotsH());
    }

    private com.radaeli.aeronauticsflybyinstruments.systems.EicasReading sample(String key, int index) {
        var option = options.get(key);
        String kind = option == null ? SystemSource.FLUID : option.kind();
        String label = option == null ? "" : option.label().toUpperCase(Locale.ROOT);
        float ratio = 0.35f + 0.13f * ((key.hashCode() & 0x7fffffff) % 5);
        return switch (kind) {
            case SystemSource.SPEED -> EicasDisplayMock.speed(ratio * 200);
            case SystemSource.STRESS -> EicasDisplayMock.stress(ratio);
            case SystemSource.ENERGY -> EicasDisplayMock.energy(label, ratio, 0);
            case SystemSource.IO -> EicasDisplayMock.io(label, ratio);
            default -> EicasDisplayMock.fluid(label, ratio, 0);
        };
    }

    private void grid(GuiGraphics g) {
        var header = previewContent().header();
        var grid = EicasDisplayLayout.grid(frame, header, model.slotsW(), model.slotsH());
        int color = drag == Drag.NONE ? 0x22F6EDD8 : 0x55F6EDD8;
        for (int i = 1; i < model.slotsW(); i++) {
            int x = (int) (canvasX + grid.x(i) * canvasScale);
            g.fill(x, (int) (canvasY + grid.top() * canvasScale), x + 1, (int) (canvasY + grid.y(model.slotsH()) * canvasScale), color);
        }
        for (int i = 1; i < model.slotsH(); i++) {
            int y = (int) (canvasY + grid.y(i) * canvasScale);
            g.fill((int) (canvasX + grid.left() * canvasScale), y, (int) (canvasX + grid.x(model.slotsW()) * canvasScale), y + 1, color);
        }
    }

    /** Slot rectangle in GUI pixels: {x0, y0, x1, y1}. */
    private float[] slotRect(int x, int y, int w, int h) {
        var grid = EicasDisplayLayout.grid(frame, previewContent().header(), model.slotsW(), model.slotsH());
        return new float[]{canvasX + grid.x(x) * canvasScale, canvasY + grid.y(y) * canvasScale,
                canvasX + grid.x(x + w) * canvasScale, canvasY + grid.y(y + h) * canvasScale};
    }

    private void outline(GuiGraphics g, int x, int y, int w, int h, int color, boolean handles) {
        float[] r = slotRect(x, y, w, h);
        int x0 = (int) r[0], y0 = (int) r[1], x1 = (int) Math.ceil(r[2]), y1 = (int) Math.ceil(r[3]);
        g.renderOutline(x0, y0, x1 - x0, y1 - y0, color);
        g.renderOutline(x0 + 1, y0 + 1, x1 - x0 - 2, y1 - y0 - 2, color & 0x80FFFFFF);
        if (!handles) return;
        for (int[] c : new int[][]{{x0, y0}, {x1, y0}, {x0, y1}, {x1, y1}}) {
            g.fill(c[0] - 3, c[1] - 3, c[0] + 3, c[1] + 3, FbiTheme.BRASS_DARK);
            g.fill(c[0] - 2, c[1] - 2, c[0] + 2, c[1] + 2, color);
        }
    }

    /** Which corner handle of the selection is under the mouse: 0 NW, 1 NE, 2 SW, 3 SE, -1 none. */
    private int handleAt(double mx, double my) {
        Widget w = model.selectedWidget();
        if (w == null || !model.shown(w)) return -1;
        float[] r = slotRect(w.x(), w.y(), w.w(), w.h());
        float[][] c = {{r[0], r[1]}, {r[2], r[1]}, {r[0], r[3]}, {r[2], r[3]}};
        for (int i = 0; i < 4; i++) if (Math.abs(mx - c[i][0]) <= 4 && Math.abs(my - c[i][1]) <= 4) return i;
        return -1;
    }

    /** The slot under a GUI point, or null outside the grid. */
    private int[] slotAt(double mx, double my) {
        if (frame == null) return null;
        float x = (float) ((mx - canvasX) / canvasScale), y = (float) ((my - canvasY) / canvasScale);
        return EicasDisplayLayout.slotAt(frame, previewContent().header(), model.slotsW(), model.slotsH(), x, y);
    }

    /** Draws the display layout in GUI space: centre (cx, cy), {@code scale} GUI pixels per DP. */
    private void drawDisplay(GuiGraphics g, float cx, float cy, float scale, EicasDisplayLayout.Frame f,
                             EicasDisplayLayout.Content content) {
        Matrix4f matrix = g.pose().last().pose();
        VertexConsumer buffer = g.bufferSource().getBuffer(RenderType.gui());
        AttitudeDisplayLayout.Canvas canvas = (color, xy, count) -> {
            int r = color >> 16 & 255, gr = color >> 8 & 255, b = color & 255;
            // The y flip reverses the layout's winding and the GUI pass culls back faces: send both windings.
            for (int i = 1; i < count - 1; i += 2) {
                int last = Math.min(i + 2, count - 1);
                for (int k : new int[]{0, i, i + 1, last, last, i + 1, i, 0}) {
                    buffer.addVertex(matrix, cx + xy[k * 2] * scale, cy - xy[k * 2 + 1] * scale, 0)
                            .setColor(r, gr, b, 255);
                }
            }
        };
        EicasDisplayLayout.build(canvas, f, content, model.data().mode() == EicasScreenData.DisplayMode.NIGHT ? 1 : 0,
                true);
        g.flush();
    }

    // --- Properties -------------------------------------------------------------------------------------------------

    private void properties(GuiGraphics g, int mx, int my) {
        int x = right() - RIGHT_W, y = bodyTop() + 4, w = RIGHT_W - 4;
        g.fill(x - GAP / 2, bodyTop(), x - GAP / 2 + 1, bodyBottom(), DIVIDER);
        Widget widget = model.selectedWidget();
        if (widget == null) { pageProperties(g, x, y, w, mx, my); return; }
        EicasWidgetType type = widget.kind();
        int index = model.selected();
        g.drawString(font, type == null ? widget.type() : name(type), x, y, ACCENT);
        g.drawString(font, widget.w() + "×" + widget.h(), x + w - font.width(widget.w() + "×" + widget.h()), y, MUTED);
        y += 13;
        if (type == EicasWidgetType.LABEL) {
            y = field(g, textBox, tr("text"), x, y, w);
        } else if (type != EicasWidgetType.CAS) {
            y = field(g, labelBox, tr("label"), x, y, w);
        }
        if (type != null && type.usesSources()) {
            y = sources(g, widget, index, x, y, w, mx, my);
            if (type == EicasWidgetType.BAR_GROUP) y = field(g, subLabelsBox, tr("sub_labels"), x, y, w);
            if (type == EicasWidgetType.BAR || type == EicasWidgetType.BAR_GROUP) {
                y = segmented(g, tr("orientation"), x, y, w, List.of(tr("vertical"), tr("horizontal")),
                        widget.vertical() ? 0 : 1, i -> edit(index, widget.withVertical(i == 0)), mx, my);
            }
            if (type != EicasWidgetType.BAR_GROUP) {
                var units = EicasFormat.UNITS.stream().filter(u -> EicasFormat.applies(u, firstKind(widget))).toList();
                int current = Math.max(0, units.indexOf(widget.unit()));
                y = segmented(g, tr("unit"), x, y, w, units.stream().map(u -> u.equals("auto") ? tr("unit_auto") : u).toList(),
                        current, i -> edit(index, widget.withUnit(units.get(i))), mx, my);
                y = segmented(g, tr("decimals"), x, y, w, List.of("0", "0.0", "0.00"), widget.decimals(),
                        i -> edit(index, widget.withDecimals(i)), mx, my);
            }
            y = ranges(g, widget, index, x, y, w, mx, my);
        }
        if (type != null) y = textSize(g, widget, index, x, y, w, mx, my);
        if (type == EicasWidgetType.CAS) {
            y = segmented(g, tr("gpws"), x, y, w, List.of(tr("off"), tr("on")), widget.includeGpws() ? 1 : 0,
                    i -> edit(index, widget.withIncludeGpws(i == 1)), mx, my);
            g.drawWordWrap(font, Component.translatable(KEY + "cas_note"), x, y + 2, w, MUTED);
        }
        button(g, x, bodyBottom() - 18, w, 14, tr("delete"), false, mx, my, () -> model.delete(index), tr("delete_tooltip"));
    }

    private void pageProperties(GuiGraphics g, int x, int y, int w, int mx, int my) {
        g.drawString(font, tr("page_heading", model.page() + 1), x, y, ACCENT);
        y += 13;
        y = field(g, pageNameBox, tr("page_name"), x, y, w);
        int page = model.page(), count = model.data().pages().size();
        int bw = (w - 4) / 3;
        button(g, x, y, bw, 14, "◀", false, mx, my, () -> model.movePage(page, -1), tr("page_left"));
        button(g, x + bw + 2, y, bw, 14, "▶", false, mx, my, () -> model.movePage(page, 1), tr("page_right"));
        if (count > 1) button(g, x + 2 * bw + 4, y, bw, 14, "✕", false, mx, my, () -> {
            model.removePage(page);
            fieldsFor = -2;
        }, tr("page_remove"));
        y += 22;
        g.drawWordWrap(font, Component.translatable(KEY + "help"), x, y, w, MUTED);
        y += font.wordWrapHeight(Component.translatable(KEY + "help"), w) + 6;
        g.drawString(font, tr("screen_size", session.cellsW(), session.cellsH(), model.slotsW(), model.slotsH()), x, y, MUTED);
    }

    private int field(GuiGraphics g, EditBox box, String label, int x, int y, int w) {
        g.drawString(font, label, x, y, MUTED);
        if (box != null) {
            box.setX(x);
            box.setY(y + 10);
            box.setWidth(w);
        }
        return y + 28;
    }

    private int segmented(GuiGraphics g, String label, int x, int y, int w, List<String> options, int selected,
                          Consumer<Integer> pick, int mx, int my) {
        g.drawString(font, label, x, y, MUTED);
        y += 10;
        int n = options.size(), bw = (w - (n - 1) * 2) / n;
        for (int i = 0; i < n; i++) {
            int index = i;
            button(g, x + i * (bw + 2), y, bw, 14, options.get(i), i == selected, mx, my, () -> pick.accept(index), null);
        }
        return y + 18;
    }

    private int sources(GuiGraphics g, Widget widget, int index, int x, int y, int w, int mx, int my) {
        int max = widget.kind().maxSources();
        g.drawString(font, max > 1 ? tr("sources_many", widget.sources().size(), max) : tr("source"), x, y, MUTED);
        y += 10;
        int rows = 6, rowH = 12, listH = rows * rowH;
        g.fill(x, y, x + w, y + listH, CARD);
        g.renderOutline(x, y, w, listH, DIVIDER);
        var all = session.sources();
        if (all.isEmpty()) {
            g.drawWordWrap(font, Component.translatable(KEY + "no_sources"), x + 3, y + 3, w - 6, MUTED);
            return y + listH + 4;
        }
        sourceScroll = Math.max(0, Math.min(sourceScroll, Math.max(0, all.size() - rows)));
        g.enableScissor(x, y, x + w, y + listH);
        for (int i = 0; i < rows && sourceScroll + i < all.size(); i++) {
            var option = all.get(sourceScroll + i);
            int ry = y + i * rowH;
            boolean on = widget.sources().contains(option.key());
            boolean hover = mx >= x && mx < x + w && my >= ry && my < ry + rowH;
            if (hover) g.fill(x + 1, ry, x + w - 1, ry + rowH, HOVER);
            g.fill(x + 3, ry + 3, x + 9, ry + 9, on ? ACCENT : FbiTheme.METAL_DEEP);
            g.renderOutline(x + 3, ry + 3, 6, 6, BORDER);
            String text = option.label().isBlank() ? tr("kind." + option.kind()) : option.label();
            g.drawString(font, font.plainSubstrByWidth(text, w - 60), x + 12, ry + 2, on ? TEXT : MUTED);
            String where = font.plainSubstrByWidth(option.where(), 46);
            g.drawString(font, where, x + w - 3 - font.width(where), ry + 2, DIVIDER + 0x303030);
            hits.add(new Hit(x, Math.max(y, ry), x + w, Math.min(y + listH, ry + rowH),
                    () -> toggleSource(index, widget, option.key()), null, option));
        }
        g.disableScissor();
        if (all.size() > rows) {
            int barH = Math.max(6, listH * rows / all.size()), barY = y + (listH - barH) * sourceScroll / (all.size() - rows);
            g.fill(x + w - 2, barY, x + w - 1, barY + barH, ACCENT);
        }
        return y + listH + 4;
    }

    private void toggleSource(int index, Widget widget, String key) {
        var list = new ArrayList<>(widget.sources());
        int max = widget.kind().maxSources();
        if (list.contains(key)) list.remove(key);
        else if (max == 1) { list.clear(); list.add(key); }
        else if (list.size() < max) list.add(key);
        else { message(tr("sources_full", max), WARN); return; }
        Widget next = widget.withSources(list);
        // A widget's first source picks its default ranges (Speedometers: custom high bands).
        if (widget.sources().isEmpty() && !list.isEmpty()) next = next.withRanges(EicasRanges.defaultFor(list.get(0)));
        if (!EicasFormat.applies(next.unit(), firstKind(next))) next = next.withUnit(EicasFormat.AUTO);
        edit(index, next);
        if (widget.kind() == EicasWidgetType.BAR_GROUP) fieldsFor = -2;
    }

    private String firstKind(Widget widget) {
        if (widget.sources().isEmpty()) return SystemSource.NONE;
        var option = options.get(widget.sources().get(0));
        return option == null ? SystemSource.NONE : option.kind();
    }

    private int ranges(GuiGraphics g, Widget widget, int index, int x, int y, int w, int mx, int my) {
        EicasRanges r = widget.ranges();
        boolean custom = r.mode() == EicasRanges.Mode.CUSTOM;
        y = segmented(g, tr("ranges"), x, y, w, List.of(tr("ranges.source"), tr("ranges.custom")), custom ? 1 : 0,
                i -> edit(index, widget.withRanges(i == 0 ? EicasRanges.SOURCE : EicasRanges.custom(
                        r.inverted() ? 80 : 20, r.inverted() ? 95 : 5, r.inverted()))), mx, my);
        if (!custom) return y;
        y = stepper(g, tr("caution"), r.cautionPercent(), x, y, w, FbiTheme.BRASS_BRIGHT, mx, my,
                v -> edit(index, widget.withRanges(EicasRanges.custom(v, r.warningPercent(), r.inverted()))));
        y = stepper(g, tr("warning"), r.warningPercent(), x, y, w, ERROR, mx, my,
                v -> edit(index, widget.withRanges(EicasRanges.custom(r.cautionPercent(), v, r.inverted()))));
        return segmented(g, tr("bad_end"), x, y, w, List.of(tr("bad_low"), tr("bad_high")), r.inverted() ? 1 : 0,
                i -> edit(index, widget.withRanges(EicasRanges.custom(100 - r.cautionPercent(),
                        100 - r.warningPercent(), i == 1))), mx, my);
    }

    private int stepper(GuiGraphics g, String label, int value, int x, int y, int w, int color, int mx, int my,
                        Consumer<Integer> set) {
        g.drawString(font, label, x, y + 3, color);
        String text = value + "%";
        int bx = x + w - 66;
        button(g, bx, y, 14, 14, "−", false, mx, my, () -> set.accept(Math.max(0, value - 5)), null);
        g.drawCenteredString(font, text, bx + 33, y + 3, TEXT);
        button(g, bx + 52, y, 14, 14, "+", false, mx, my, () -> set.accept(Math.min(100, value + 5)), null);
        return y + 16;
    }

    /** Text and mark size: Auto (grows with the widget) or a set percent of the design size, in 25% steps. */
    private int textSize(GuiGraphics g, Widget widget, int index, int x, int y, int w, int mx, int my) {
        int scale = widget.scale();
        boolean auto = scale == EicasScreenData.SCALE_AUTO;
        int shown = auto ? Math.round(EicasDisplayLayout.scale(widget) * 100 / EicasScreenData.SCALE_STEP)
                * EicasScreenData.SCALE_STEP : scale;
        shown = Math.max(EicasScreenData.SCALE_MIN, Math.min(EicasScreenData.SCALE_MAX, shown));
        g.drawString(font, tr("text_size"), x, y + 3, MUTED);
        int bx = x + w - 104;
        int from = shown;
        button(g, bx, y, 36, 14, tr("text_auto"), auto, mx, my,
                () -> edit(index, widget.withScale(auto ? from : EicasScreenData.SCALE_AUTO)), tr("text_auto_tooltip"));
        bx += 38;
        button(g, bx, y, 14, 14, "−", false, mx, my, () -> edit(index, widget.withScale(
                Math.max(EicasScreenData.SCALE_MIN, from - EicasScreenData.SCALE_STEP))), null);
        g.drawCenteredString(font, shown + "%", bx + 26, y + 3, auto ? MUTED : TEXT);
        button(g, bx + 38, y, 14, 14, "+", false, mx, my, () -> edit(index, widget.withScale(
                Math.min(EicasScreenData.SCALE_MAX, from + EicasScreenData.SCALE_STEP))), null);
        return y + 18;
    }

    /** Applies a property edit; a refused one (invalid custom bands, no longer fits) leaves a note. */
    private void edit(int index, Widget widget) {
        if (widget.ranges().mode() == EicasRanges.Mode.CUSTOM && !widget.ranges().valid()) {
            message(tr("ranges_invalid"), WARN);
            return;
        }
        if (!model.update(index, widget)) message(tr("refused_place"), ERROR);
    }

    // --- Footer -----------------------------------------------------------------------------------------------------

    private void footer(GuiGraphics g, int mx, int my) {
        int y = bottom() - BOTTOM + 5, x = left() + 6;
        var hidden = model.hidden();
        if (!hidden.isEmpty()) {
            g.drawString(font, tr("hidden"), x, y + 3, WARN);
            x += font.width(tr("hidden")) + 4;
            for (int i : hidden) {
                Widget w = model.widgets().get(i);
                String label = (w.kind() == null ? w.type() : name(w.kind()))
                        + (w.label().isBlank() ? "" : " " + w.label());
                int bw = font.width(label) + 8;
                if (x + bw > canvasRight() - 40) break;
                button(g, x, y, bw, 14, label, false, mx, my, () -> {
                    if (!model.unhide(i)) message(tr("no_room"), ERROR);
                }, tr("hidden_tooltip"));
                x += bw + 2;
            }
        } else {
            g.drawString(font, status, x, y + 3, statusColor);
        }
        int rx = right() - 6;
        rx = rightButton(g, rx, y, waiting ? tr("applying") : tr("apply"), mx, my, this::apply, tr("apply_tooltip"));
        rx = rightButton(g, rx - 4, y, tr("cancel"), mx, my, this::onClose, null);
        rightButton(g, rx - 4, y, tr("undo"), mx, my, model::undo, tr("undo_tooltip"));
        if (!hidden.isEmpty() && !status.isEmpty()) g.drawString(font, status, canvasRight() - 40 - font.width(status),
                y - 10, statusColor);
    }

    private void apply() {
        if (waiting) return;
        var result = model.result();
        var check = result.validate(session.limits());
        if (!check.ok()) { message(tr("refused", check.reason()), ERROR); return; }
        waiting = true;
        message(tr("applying"), MUTED);
        sender.send(session, result);
    }

    private void message(String text, int color) {
        status = text;
        statusColor = color;
    }

    // --- Controls ---------------------------------------------------------------------------------------------------

    private void button(GuiGraphics g, int x, int y, int w, int h, String label, boolean active, int mx, int my,
                        Runnable action, String tooltip) {
        boolean hover = mx >= x && mx < x + w && my >= y && my < y + h;
        g.fill(x, y, x + w, y + h, active ? FbiTheme.BRASS_LIGHT : hover ? HOVER : BUTTON);
        g.renderOutline(x, y, w, h, active ? FbiTheme.BRASS_DARK : hover ? ACCENT : DIVIDER);
        String text = font.plainSubstrByWidth(label, w - 4);
        g.drawCenteredString(font, text, x + w / 2, y + (h - 8) / 2, active ? FbiTheme.METAL_DEEP : TEXT);
        hits.add(new Hit(x, y, x + w, y + h, action, tooltip, null));
    }

    private void tooltip(GuiGraphics g, int mx, int my) {
        if (drag != Drag.NONE) return;
        for (int i = hits.size() - 1; i >= 0; i--) {
            var hit = hits.get(i);
            if (hit.contains(mx, my) && hit.tooltip() != null) {
                g.renderTooltip(font, font.split(Component.literal(hit.tooltip()), 180), mx, my);
                return;
            }
        }
    }

    private void hoverSource(int mx, int my) {
        for (var hit : hits) {
            if (hit.source() != null && hit.contains(mx, my)) {
                EicasSourceHighlight.show(hit.source().blocks());
                return;
            }
        }
        EicasSourceHighlight.clear();
    }

    /** Text fields follow the selection: rebuilt when it or the page changes. */
    private void syncFields() {
        if (fieldsFor == model.selected() && fieldsPage == model.page()) return;
        fieldsFor = model.selected();
        fieldsPage = model.page();
        clearWidgets();
        labelBox = textBox = subLabelsBox = pageNameBox = null;
        Widget widget = model.selectedWidget();
        int index = model.selected();
        if (widget == null) {
            pageNameBox = box(EicasScreenData.MAX_PAGE_NAME, model.currentPage().name(),
                    v -> model.renamePage(model.page(), v));
            return;
        }
        labelBox = box(EicasScreenData.MAX_LABEL, widget.label(), v -> edit(index, model.widgets().get(index).withLabel(v)));
        textBox = box(EicasScreenData.MAX_TEXT, widget.text(), v -> edit(index, model.widgets().get(index).withText(v)));
        subLabelsBox = box(64, String.join(",", widget.subLabels()), v -> edit(index, model.widgets().get(index)
                .withSubLabels(Arrays.stream(v.split(",")).map(String::trim)
                        .map(s -> s.substring(0, Math.min(EicasScreenData.MAX_SUB_LABEL, s.length()))).toList())));
        var type = widget.kind();
        if (type == EicasWidgetType.LABEL) { removeWidget(labelBox); labelBox = null; }
        else { removeWidget(textBox); textBox = null; }
        if (type == EicasWidgetType.CAS) { removeWidget(labelBox); labelBox = null; }
        if (type != EicasWidgetType.BAR_GROUP) { removeWidget(subLabelsBox); subLabelsBox = null; }
    }

    private EditBox box(int max, String value, Consumer<String> changed) {
        var box = new EditBox(font, 0, -100, 100, 14, Component.empty());
        box.setMaxLength(max);
        box.setValue(value);
        box.setTextColor(TEXT);
        box.setResponder(changed);
        addRenderableWidget(box);
        return box;
    }

    // --- Input ------------------------------------------------------------------------------------------------------

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (peeking()) return true;
        for (var child : children()) {
            if (child instanceof EditBox box && box.isMouseOver(mx, my)) {
                setFocused(box);
                return box.mouseClicked(mx, my, button);
            }
        }
        setFocused(null);
        if (button != 0) return super.mouseClicked(mx, my, button);
        int handle = handleAt(mx, my);
        if (handle >= 0) {
            drag = Drag.RESIZE;
            dragIndex = model.selected();
            corner = handle;
            return true;
        }
        int[] slot = slotAt(mx, my);
        if (slot != null) {
            int index = model.widgetAt(slot[0], slot[1]);
            model.select(index);
            if (index >= 0) {
                Widget w = model.widgets().get(index);
                drag = Drag.MOVE;
                dragIndex = index;
                grabX = slot[0] - w.x();
                grabY = slot[1] - w.y();
            }
            return true;
        }
        for (int i = hits.size() - 1; i >= 0; i--) {
            var hit = hits.get(i);
            if (hit.contains(mx, my) && hit.action() != null) {
                click();
                hit.action().run();
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (drag == Drag.NONE) return super.mouseDragged(mx, my, button, dx, dy);
        int[] slot = slotAt(mx, my);
        if (slot == null) { ghost = null; return true; }
        switch (drag) {
            case NEW -> {
                int w = Math.min(dragType.defaultW(), model.slotsW()), h = Math.min(dragType.defaultH(), model.slotsH());
                int x = Math.max(0, Math.min(model.slotsW() - w, slot[0])), y = Math.max(0, Math.min(model.slotsH() - h, slot[1]));
                ghost = new int[]{x, y, w, h};
                ghostFits = model.fits(Widget.of(dragType, x, y, w, h), -1);
            }
            case MOVE -> {
                Widget w = model.widgets().get(dragIndex);
                int x = Math.max(0, Math.min(model.slotsW() - w.w(), slot[0] - grabX));
                int y = Math.max(0, Math.min(model.slotsH() - w.h(), slot[1] - grabY));
                ghost = new int[]{x, y, w.w(), w.h()};
                ghostFits = model.fits(w.withPosition(x, y), dragIndex);
            }
            case RESIZE -> {
                Widget w = model.widgets().get(dragIndex);
                int x0 = w.x(), y0 = w.y(), x1 = w.x() + w.w(), y1 = w.y() + w.h();
                if (corner == 0 || corner == 2) x0 = Math.min(slot[0], x1 - 1); else x1 = Math.max(slot[0] + 1, x0 + 1);
                if (corner == 0 || corner == 1) y0 = Math.min(slot[1], y1 - 1); else y1 = Math.max(slot[1] + 1, y0 + 1);
                ghost = new int[]{x0, y0, x1 - x0, y1 - y0};
                ghostFits = model.fits(w.withBounds(x0, y0, x1 - x0, y1 - y0), dragIndex);
            }
            default -> { }
        }
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (drag == Drag.NONE) return super.mouseReleased(mx, my, button);
        if (ghost != null) {
            boolean done = switch (drag) {
                case NEW -> model.add(Widget.of(dragType, ghost[0], ghost[1], ghost[2], ghost[3]));
                case MOVE -> model.move(dragIndex, ghost[0], ghost[1]);
                case RESIZE -> model.resize(dragIndex, ghost[0], ghost[1], ghost[2], ghost[3]);
                default -> false;
            };
            if (!done) message(tr("refused_place"), ERROR);
            else if (drag == Drag.NEW) { message(tr("added_hint"), MUTED); fieldsFor = -2; }
        }
        drag = Drag.NONE;
        ghost = null;
        dragType = null;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        if (mx >= right() - RIGHT_W) {
            sourceScroll = Math.max(0, sourceScroll - (int) Math.signum(dy));
            return true;
        }
        return super.mouseScrolled(mx, my, dx, dy);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (getFocused() instanceof EditBox box && box.isFocused()) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_ESCAPE) { setFocused(null); return true; }
            return super.keyPressed(key, scan, modifiers);
        }
        boolean ctrl = (modifiers & GLFW.GLFW_MOD_CONTROL) != 0;
        if (ctrl && key == GLFW.GLFW_KEY_Z) { model.undo(); fieldsFor = -2; return true; }
        int selected = model.selected();
        if (selected >= 0) {
            Widget w = model.selectedWidget();
            switch (key) {
                case GLFW.GLFW_KEY_DELETE, GLFW.GLFW_KEY_BACKSPACE -> { model.delete(selected); return true; }
                case GLFW.GLFW_KEY_LEFT -> { model.move(selected, w.x() - 1, w.y()); return true; }
                case GLFW.GLFW_KEY_RIGHT -> { model.move(selected, w.x() + 1, w.y()); return true; }
                case GLFW.GLFW_KEY_UP -> { model.move(selected, w.x(), w.y() - 1); return true; }
                case GLFW.GLFW_KEY_DOWN -> { model.move(selected, w.x(), w.y() + 1); return true; }
                default -> { }
            }
        }
        return super.keyPressed(key, scan, modifiers);
    }

    private static void click() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
    }

    static String name(EicasWidgetType type) {
        return tr("widget." + type.id());
    }

    static String tr(String key, Object... args) {
        return Component.translatable(KEY + key, args).getString();
    }
}
