package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.ruilib.ui.Bounds;
import com.radaeli.ruilib.ui.TextField;
import com.radaeli.ruilib.ui.UiContainer;
import com.radaeli.ruilib.ui.UiContext;
import com.radaeli.ruilib.ui.UiScreen;
import com.radaeli.ruilib.ui.UiSize;
import com.radaeli.ruilib.ui.UiTheme;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * R-UI Lib screen around one centred {@link HudPanel}: the panel is described again every frame and
 * {@link HudView} keeps its components; choices apply immediately. The mouse wheel steps the stepper
 * under it or scrolls a list, and Tab moves between the controls. A panel with frequency slots gets
 * the player's inventory beside it, centred on the screen, to drag items from (see
 * {@link InventoryPanel}). A panel taller than the screen is shrunk and, past the smallest scale,
 * scrolled by the wheel or its own scrollbar (see {@link HudViewport}); the components work in
 * unscaled canvas coordinates, so mouse positions are converted before they reach them.
 */
abstract class HudScreen extends UiScreen {
    /** Pixels one wheel notch scrolls a panel taller than the screen. */
    private static final int SCROLL_STEP = 16;
    /** A wheel gesture that is scrolling the panel keeps doing so over a stepper this long. */
    private static final long SCROLL_GESTURE_MILLIS = 400;
    /** No field focus applied yet: the next frame applies the screen's. */
    private static final int UNAPPLIED = -2;
    private static final String INVENTORY_KEY = "gui.aeronautics_fly_by_instruments.inventory";

    /** The fixed root of the lib screen: the panel the view currently has, and the inventory beside it. */
    private static final class Host extends UiContainer {
        @Override
        protected UiSize measureIntrinsic(Font font, UiTheme theme, int maxWidth, int maxHeight) {
            return new UiSize(maxWidth, maxHeight);
        }
    }

    private final Host host;
    private final HudView view;
    private final InventoryPanel inventory = new InventoryPanel(tr(INVENTORY_KEY));
    /** What the screen covers, in screen pixels, for JEI to keep clear of; null before the first frame. */
    private Bounds covered;
    /** The scrollbar of the panel itself, in screen coordinates; null while the panel fits. */
    private HudPanel.ScrollBar panelBar;
    private boolean draggingPanelBar;
    private HudViewport viewport = HudViewport.fit(0, 0, 0, 0, 0);
    private int scrollOffset;
    private long scrolledAt;
    /** The wheel steps values silently; presses and keys click. */
    private boolean wheeling;
    /** The field the screen had focused in the last frame, so a change is applied only once. */
    private int appliedFocus = UNAPPLIED;
    /** Tooltip under the mouse in the last frame, or null: how a screen knows which line is pointed at. */
    private String pointed;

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

    /** The tooltip of the line under the mouse, or null. */
    protected String pointedTooltip() {
        return pointed;
    }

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
        boolean linked = panel.hasLink();
        viewport = HudViewport.fit(width, height, panel.width(), panel.height(), scrollOffset,
                linked ? InventoryPanel.WIDTH + InventoryPanel.GAP : 0);
        scrollOffset = viewport.scroll();
        float scale = viewport.scale();
        int originX = viewport.originX(), originY = viewport.originY();
        boolean rebuilt = view.update(panel, font, originX, originY);
        if (rebuilt) attach(panel);
        host.layout(font, theme(), new Bounds(0, 0, (int) Math.ceil(viewport.canvas(width)),
                (int) Math.ceil(viewport.canvas(height))));
        covered = new Bounds(viewport.x(), viewport.y(), viewport.width(), viewport.height());
        if (linked) layoutInventory(originX);
        applyFieldFocus(rebuilt);
        double x = viewport.canvas(mouseX), y = viewport.canvas(mouseY);
        graphics.pose().pushPose();
        graphics.pose().scale(scale, scale, 1);
        view.render(graphics, font, x, y);
        if (linked) inventory.render(new UiContext(graphics, font, theme(), x, y, graphics.guiWidth(),
                graphics.guiHeight()));
        renderCarriedItem(graphics, (int) x, (int) y);
        graphics.pose().popPose();
        drawPanelBar(graphics, mouseX, mouseY);
        pointed = view.tooltipAt(font, x, y);
        // An item on the pointer is looking for a slot: nothing should cover them.
        if (isCarryingItem()) return;
        String tooltip = pointed;
        if (tooltip != null) {
            graphics.renderTooltip(font, font.split(Component.literal(tooltip), 200), mouseX, mouseY);
            return;
        }
        var hovered = host.inspectionHitTest(x, y);
        ItemStack item = hovered == null ? ItemStack.EMPTY : hovered.itemTooltipAt(x, y);
        if (!item.isEmpty()) graphics.renderTooltip(font, item, mouseX, mouseY);
    }

    /** Puts the inventory left of the panel and centred on the screen, whatever the panel's height. */
    private void layoutInventory(int panelLeft) {
        float scale = viewport.scale();
        int left = panelLeft - InventoryPanel.GAP - InventoryPanel.WIDTH;
        int top = (int) Math.round((viewport.canvas(height) - InventoryPanel.HEIGHT) / 2);
        inventory.layout(font, theme(), new Bounds(left, top, InventoryPanel.WIDTH, InventoryPanel.HEIGHT));
        int screenLeft = Math.round(left * scale), screenTop = Math.round(top * scale);
        int coveredTop = Math.min(screenTop, covered.y());
        int coveredBottom = Math.max(screenTop + Math.round(InventoryPanel.HEIGHT * scale), covered.bottom());
        covered = new Bounds(screenLeft, coveredTop, covered.right() - screenLeft, coveredBottom - coveredTop);
    }

    /** JEI lays its lists around this: the panel and, when there is one, the inventory. */
    @Override
    public Bounds jeiGuiBounds() {
        return covered == null ? super.jeiGuiBounds() : covered;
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
        if (panel.hasLink()) host.add(inventory);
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
        view.keyboard = false;
        if (button == 0 && panelBar != null && panelBar.contains(mouseX, mouseY)) {
            draggingPanelBar = true;
            panelBar.dragTo(mouseY);
            return true;
        }
        boolean handled = super.mouseClicked(viewport.canvas(mouseX), viewport.canvas(mouseY), button);
        reportFieldFocus();
        return handled;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (draggingPanelBar && button == 0) {
            if (panelBar != null) panelBar.dragTo(mouseY);
            return true;
        }
        return super.mouseDragged(viewport.canvas(mouseX), viewport.canvas(mouseY), button,
                viewport.canvas(dragX), viewport.canvas(dragY));
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (draggingPanelBar && button == 0) {
            draggingPanelBar = false;
            return true;
        }
        return super.mouseReleased(viewport.canvas(mouseX), viewport.canvas(mouseY), button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY == 0) return false;
        boolean scrollable = viewport.maxScroll() > 0;
        long now = System.currentTimeMillis();
        // Rows moving under the mouse must not turn a panel scroll into a value change.
        if (!scrollable || now - scrolledAt > SCROLL_GESTURE_MILLIS) {
            wheeling = true;
            boolean handled = super.mouseScrolled(viewport.canvas(mouseX), viewport.canvas(mouseY), scrollX, scrollY);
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
