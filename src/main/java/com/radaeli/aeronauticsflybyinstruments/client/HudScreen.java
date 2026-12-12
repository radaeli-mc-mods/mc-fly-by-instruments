package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.ruilib.ui.Bounds;
import com.radaeli.ruilib.ui.TextField;
import com.radaeli.ruilib.ui.UiContainer;
import com.radaeli.ruilib.ui.UiScreen;
import com.radaeli.ruilib.ui.UiSize;
import com.radaeli.ruilib.ui.UiTheme;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * R-UI Lib screen around one centred {@link HudPanel}: the panel is described again every frame and
 * {@link HudView} keeps its components; choices apply immediately. The mouse wheel steps the stepper
 * under it or scrolls a list, Tab moves between the controls, and on panels with drop slots an item
 * can be dragged from one slot to another (a press and release on the same slot is still a click). A
 * panel taller than the screen is shrunk and, past the smallest scale, scrolled by the wheel or its
 * own scrollbar (see {@link HudViewport}); the components work in unscaled panel coordinates, so
 * mouse positions are converted before they reach them.
 */
abstract class HudScreen extends UiScreen {
    /** Pixels the mouse must travel before a press on a slot becomes a drag. */
    private static final double DRAG_THRESHOLD = 3;
    /** Pixels one wheel notch scrolls a panel taller than the screen. */
    private static final int SCROLL_STEP = 16;
    /** A wheel gesture that is scrolling the panel keeps doing so over a stepper this long. */
    private static final long SCROLL_GESTURE_MILLIS = 400;
    /** No field focus applied yet: the next frame applies the screen's. */
    private static final int UNAPPLIED = -2;

    /** The fixed root of the lib screen, holding whichever panel the view currently has. */
    private static final class Host extends UiContainer {
        @Override
        protected UiSize measureIntrinsic(Font font, UiTheme theme, int maxWidth, int maxHeight) {
            return new UiSize(maxWidth, maxHeight);
        }
    }

    private final Host host;
    private final HudView view;
    private List<HudPanel.SlotArea> slotAreas = List.of();
    /** The scrollbar of the panel itself, in screen coordinates; null while the panel fits. */
    private HudPanel.ScrollBar panelBar;
    private boolean draggingPanelBar;
    private HudViewport viewport = HudViewport.fit(0, 0, 0, 0, 0);
    private int scrollOffset;
    private long scrolledAt;
    private HudPanel.Slot pressed;
    private double pressX, pressY;
    private boolean dragging;
    /** The wheel steps values silently; presses and keys click. */
    private boolean wheeling;
    /** The field the screen had focused in the last frame, so a change is applied only once. */
    private int appliedFocus = UNAPPLIED;

    protected HudScreen(Component title) {
        this(title, new Host());
    }

    private HudScreen(Component title, Host host) {
        super(title, host, FbiTheme.THEME);
        this.host = host;
        this.view = new HudView(new HudPanel.Changes(), () -> {
            if (!wheeling) playClick();
        });
    }

    protected abstract HudPanel build();

    @Override
    protected void init() {
        super.init();
        appliedFocus = UNAPPLIED;
    }

    /** The panel is laid out each frame, from its description; the screen size does not shape it. */
    @Override
    protected void layoutRoot(UiTheme theme) {
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        HudPanel panel = build();
        boolean rebuilt = view.update(panel, font, 0, 0);
        if (rebuilt) attach(panel);
        applyFieldFocus(rebuilt);
        viewport = HudViewport.fit(width, height, panel.width(), panel.height(), scrollOffset);
        scrollOffset = viewport.scroll();
        double x = viewport.localX(mouseX), y = viewport.localY(mouseY);
        graphics.pose().pushPose();
        graphics.pose().translate(viewport.x(), viewport.y(), 0);
        graphics.pose().scale(viewport.scale(), viewport.scale(), 1);
        view.render(graphics, font, x, y);
        graphics.pose().popPose();
        slotAreas = view.slotAreas();
        drawPanelBar(graphics, mouseX, mouseY);
        if (dragging) {
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 232);
            graphics.renderItem(pressed.stack(), mouseX - 8, mouseY - 8);
            graphics.pose().popPose();
            return;
        }
        String tooltip = view.tooltipAt(font, x, y);
        if (tooltip != null) {
            graphics.renderTooltip(font, font.split(Component.literal(tooltip), 200), mouseX, mouseY);
        }
    }

    /** Puts a rebuilt panel under the root, keeping the keyboard focus on the same control. */
    private void attach(HudPanel panel) {
        int focused = -1;
        var before = new java.util.ArrayList<com.radaeli.ruilib.ui.UiComponent>();
        host.visitFocusable(before::add);
        if (view.keyboard && focusedComponent() != null) focused = before.indexOf(focusedComponent());
        focusComponent(null);
        for (var child : List.copyOf(host.children())) host.remove(child);
        host.add(view.root());
        host.layout(font, theme(), new Bounds(0, 0, panel.width(), panel.height()));
        if (focused < 0) return;
        var after = new java.util.ArrayList<com.radaeli.ruilib.ui.UiComponent>();
        host.visitFocusable(after::add);
        if (focused < after.size()) focusComponent(after.get(focused));
    }

    /** The screen says which field is focused; its change (or a new tree) moves the lib focus there. */
    private void applyFieldFocus(boolean rebuilt) {
        var fields = view.fields();
        int wanted = -1;
        for (int index = 0; index < fields.size(); index++) {
            if (fields.get(index).spec.focused()) wanted = index;
        }
        if (wanted == appliedFocus && (!rebuilt || focusedComponent() != null)) return;
        appliedFocus = wanted;
        if (wanted >= 0) focusComponent(fields.get(wanted).input);
        else if (focusedComponent() instanceof TextField) focusComponent(null);
    }

    /** The player moved the lib focus into a field: tell the screen which one. */
    private void reportFieldFocus() {
        var fields = view.fields();
        for (int index = 0; index < fields.size(); index++) {
            if (fields.get(index).input != focusedComponent()) continue;
            appliedFocus = index;
            fields.get(index).spec.focus().run();
        }
    }

    private void drawPanelBar(GuiGraphics graphics, int mouseX, int mouseY) {
        panelBar = null;
        if (viewport.maxScroll() == 0) return;
        var palette = HudPanel.palette();
        int left = Math.min(width - 3, viewport.x() + viewport.width() + 3);
        int top = HudViewport.MARGIN, bottom = height - HudViewport.MARGIN;
        int content = viewport.maxScroll() + height;
        panelBar = new HudPanel.ScrollBar(left, top, left + 2, bottom, content, height,
                offset -> scrollOffset = offset);
        int thumb = HudPanel.thumbHeight(bottom - top, content, height);
        int thumbTop = top + Math.round((bottom - top - thumb) * viewport.scroll() / (float) viewport.maxScroll());
        graphics.fill(left, top, left + 2, bottom, palette.divider());
        graphics.fill(left, thumbTop, left + 2, thumbTop + thumb,
                panelBar.contains(mouseX, mouseY) ? FbiTheme.BRASS_BRIGHT : FbiTheme.BRASS);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        double x = viewport.localX(mouseX), y = viewport.localY(mouseY);
        view.keyboard = false;
        if (button == 0) {
            if (panelBar != null && panelBar.contains(mouseX, mouseY)) {
                draggingPanelBar = true;
                panelBar.dragTo(mouseY);
                return true;
            }
            HudPanel.Slot source = draggableAt(x, y);
            if (source != null) {
                // The click waits for the release: it may still turn into a drag.
                pressed = source;
                pressX = mouseX;
                pressY = mouseY;
                dragging = false;
                return true;
            }
        }
        boolean handled = super.mouseClicked(x, y, button);
        reportFieldFocus();
        return handled;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (draggingPanelBar && button == 0) {
            if (panelBar != null) panelBar.dragTo(mouseY);
            return true;
        }
        if (pressed != null && button == 0) {
            if (Math.hypot(mouseX - pressX, mouseY - pressY) >= DRAG_THRESHOLD) dragging = true;
            return true;
        }
        return super.mouseDragged(viewport.localX(mouseX), viewport.localY(mouseY), button,
                dragX / viewport.scale(), dragY / viewport.scale());
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (draggingPanelBar && button == 0) {
            draggingPanelBar = false;
            return true;
        }
        if (pressed != null && button == 0) {
            HudPanel.Slot source = pressed;
            boolean dragged = dragging;
            pressed = null;
            dragging = false;
            if (!dragged) {
                if (source.action() != null) {
                    source.action().run();
                    playClick();
                }
            } else {
                HudPanel.Slot target = slotAt(viewport.localX(mouseX), viewport.localY(mouseY));
                if (target != null && target.drop() != null) {
                    target.drop().accept(source.stack().copyWithCount(1));
                    playClick();
                }
            }
            return true;
        }
        return super.mouseReleased(viewport.localX(mouseX), viewport.localY(mouseY), button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY == 0) return false;
        boolean scrollable = viewport.maxScroll() > 0;
        long now = System.currentTimeMillis();
        // Rows moving under the mouse must not turn a panel scroll into a value change.
        if (!scrollable || now - scrolledAt > SCROLL_GESTURE_MILLIS) {
            wheeling = true;
            boolean handled = super.mouseScrolled(viewport.localX(mouseX), viewport.localY(mouseY), scrollX, scrollY);
            wheeling = false;
            if (handled) return true;
        }
        if (!scrollable) return false;
        scrollOffset = Math.clamp(scrollOffset - (int) Math.signum(scrollY) * SCROLL_STEP, 0, viewport.maxScroll());
        scrolledAt = now;
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_TAB) view.keyboard = true;
        boolean handled = super.keyPressed(keyCode, scanCode, modifiers);
        if (keyCode == GLFW.GLFW_KEY_TAB) reportFieldFocus();
        return handled;
    }

    /** True when the focus is on a footer button, which Enter then presses. */
    protected boolean buttonFocused() {
        return focusedComponent() instanceof com.radaeli.ruilib.ui.Button;
    }

    /** A non-empty slot that is not itself a drop target, on a panel that has drop targets. */
    private HudPanel.Slot draggableAt(double mouseX, double mouseY) {
        if (slotAreas.stream().noneMatch(area -> area.slot().drop() != null)) return null;
        HudPanel.Slot slot = slotAt(mouseX, mouseY);
        return slot != null && slot.drop() == null && !slot.stack().isEmpty() ? slot : null;
    }

    private HudPanel.Slot slotAt(double mouseX, double mouseY) {
        for (HudPanel.SlotArea area : slotAreas) {
            if (area.contains(mouseX, mouseY)) return area.slot();
        }
        return null;
    }

    private static void playClick() {
        var minecraft = net.minecraft.client.Minecraft.getInstance();
        minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.0f));
    }

    protected static String tr(String key, Object... args) {
        return Component.translatable(key, args).getString();
    }

    @Override public boolean isPauseScreen() { return false; }
}
