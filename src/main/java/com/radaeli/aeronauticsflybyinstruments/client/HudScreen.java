package com.radaeli.aeronauticsflybyinstruments.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Screen that rebuilds one centred {@link HudPanel} every frame; choices apply immediately. The
 * mouse wheel steps the stepper under it, and on panels with drop slots an item can be dragged
 * from one slot to another (a press and release on the same slot is still a click). The wheel
 * scrolls a scrolled list under it, and its scrollbar can be pressed or dragged. A panel taller than
 * the screen is shrunk and, past the smallest scale, scrolled by the wheel or its own scrollbar
 * (see {@link HudViewport}); the panel works in its unscaled coordinates, so mouse positions are
 * converted before they reach it.
 */
abstract class HudScreen extends Screen {
    /** Pixels the mouse must travel before a press on a slot becomes a drag. */
    private static final double DRAG_THRESHOLD = 3;
    /** Pixels one wheel notch scrolls a panel taller than the screen. */
    private static final int SCROLL_STEP = 16;
    /** A wheel gesture that is scrolling the panel keeps doing so over a stepper this long. */
    private static final long SCROLL_GESTURE_MILLIS = 400;

    private final HudPanel.Changes changes = new HudPanel.Changes();
    private List<HudPanel.Hit> hits = List.of();
    private List<HudPanel.SlotArea> slotAreas = List.of();
    private List<HudPanel.Scroll> scrolls = List.of();
    private List<HudPanel.ScrollBar> scrollBars = List.of();
    private HudPanel.ScrollBar draggedBar;
    /** The scrollbar of the panel itself, in screen coordinates; null while the panel fits. */
    private HudPanel.ScrollBar panelBar;
    /** The dragged bar is the panel's own, which lives on screen rather than in panel coordinates. */
    private boolean draggingPanelBar;
    private HudViewport viewport = HudViewport.fit(0, 0, 0, 0, 0);
    private int scrollOffset;
    private long scrolledAt;
    private HudPanel.Slot pressed;
    private double pressX, pressY;
    private boolean dragging;

    protected HudScreen(Component title) {
        super(title);
    }

    protected abstract HudPanel build();

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        HudPanel panel = build();
        viewport = HudViewport.fit(width, height, panel.width(), panel.height(), scrollOffset);
        scrollOffset = viewport.scroll();
        graphics.pose().pushPose();
        graphics.pose().translate(viewport.x(), viewport.y(), 0);
        graphics.pose().scale(viewport.scale(), viewport.scale(), 1);
        hits = panel.draw(graphics, font, 0, 0, viewport.localX(mouseX), viewport.localY(mouseY), changes);
        graphics.pose().popPose();
        slotAreas = panel.slotAreas();
        scrolls = panel.scrolls();
        scrollBars = panel.scrollBars();
        drawPanelBar(graphics, mouseX, mouseY);
        if (dragging) {
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 232);
            graphics.renderItem(pressed.stack(), mouseX - 8, mouseY - 8);
            graphics.pose().popPose();
            return;
        }
        String tooltip = panel.hoveredTooltip();
        if (tooltip != null) {
            graphics.renderTooltip(font, font.split(Component.literal(tooltip), 200), mouseX, mouseY);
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
        if (button == 0) {
            if (panelBar != null && panelBar.contains(mouseX, mouseY)) {
                draggedBar = panelBar;
                draggingPanelBar = true;
                panelBar.dragTo(mouseY);
                return true;
            }
            for (HudPanel.ScrollBar bar : scrollBars) {
                if (!bar.contains(x, y)) continue;
                draggedBar = bar;
                draggingPanelBar = false;
                bar.dragTo(y);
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
        if ((button == 0 || button == 1) && HudPanel.click(hits, x, y, button)) {
            playClick();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (draggedBar != null && button == 0) {
            draggedBar.dragTo(draggingPanelBar ? mouseY : viewport.localY(mouseY));
            return true;
        }
        if (pressed != null && button == 0) {
            if (Math.hypot(mouseX - pressX, mouseY - pressY) >= DRAG_THRESHOLD) dragging = true;
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (draggedBar != null && button == 0) {
            draggedBar = null;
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
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0) {
            boolean scrollable = viewport.maxScroll() > 0;
            long now = System.currentTimeMillis();
            // Rows moving under the mouse must not turn a panel scroll into a value change.
            if (!scrollable || now - scrolledAt > SCROLL_GESTURE_MILLIS) {
                double x = viewport.localX(mouseX), y = viewport.localY(mouseY);
                for (HudPanel.Scroll scroll : scrolls) {
                    if (!scroll.contains(x, y)) continue;
                    (scrollY > 0 ? scroll.plus() : scroll.minus()).run();
                    return true;
                }
            }
            if (scrollable) {
                scrollOffset = Math.clamp(scrollOffset - (int) Math.signum(scrollY) * SCROLL_STEP, 0,
                        viewport.maxScroll());
                scrolledAt = now;
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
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
