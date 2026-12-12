package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.panel.ModuleVariant;
import com.radaeli.aeronauticsflybyinstruments.panel.ModuleVariants;
import com.radaeli.ruilib.ui.Bounds;
import com.radaeli.ruilib.ui.Divider;
import com.radaeli.ruilib.ui.Insets;
import com.radaeli.ruilib.ui.Panel;
import com.radaeli.ruilib.ui.Spacer;
import com.radaeli.ruilib.ui.UiContext;
import com.radaeli.ruilib.ui.UiPaint;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Locale;

import static com.radaeli.aeronauticsflybyinstruments.client.ModuleVariantPickerLayout.*;

/**
 * Module look picker, opened from the "Model" button of a module screen (plan beta.6 §1.3; the same dialog pattern as
 * {@link FrequencyPickerScreen}). Two columns in the mod's theme: the models the module offers on the left, each an
 * icon and a name, and on the right the real 3D model of the selected one on a slow turntable that a drag takes
 * over. A click on a row selects it, updates the preview and applies it at once through the host; ESC and Done go
 * back to the host screen, which shows the new name once the server confirms.
 */
public final class ModuleVariantPickerScreen extends Screen {
    static final String KEY = "gui.aeronautics_fly_by_instruments.module_variant.";

    private final ModuleVariantHost host;
    private final String type;
    private final List<ModuleVariant> variants;
    private final ModuleVariantCamera camera = new ModuleVariantCamera();
    private final ModuleVariantPreviewSpec.State preview;
    private String selected;
    private int scroll;
    private boolean scrollFixed;
    private boolean draggingBar, orbiting;
    private Frame frame = frame(0, 0, false);
    private long lastFrame, startedAt = System.nanoTime();
    /** Where the toggle keys and the Done key were drawn in the last frame, for clicks. */
    private List<Rect> toggleKeys = List.of();

    ModuleVariantPickerScreen(ModuleVariantHost host) {
        super(Component.translatable(KEY + "title"));
        this.host = host;
        this.type = host.moduleType();
        this.variants = ModuleVariants.forType(type);
        this.selected = ModuleVariants.resolve(type, host.variant());
        this.preview = new ModuleVariantPreviewSpec.State(type);
    }

    /** The screen the picker returns to; the open handlers use it to keep feeding that screen. */
    Screen parentScreen() { return host.parentScreen(); }

    String selected() { return selected; }

    // --- Selection -------------------------------------------------------------------------

    /** Selects a variant: the preview follows at once, and the host is asked to apply it. A repeat is a no-op. */
    void select(String variant) {
        if (!ModuleVariants.isValid(type, variant) || variant.equals(selected)) return;
        selected = variant;
        host.chooseVariant(variant);
    }

    private void step(int delta) {
        int index = indexOf(selected);
        int next = Math.clamp(index + delta, 0, variants.size() - 1);
        if (next == index) return;
        select(variants.get(next).id());
        scrollFixed = false;
    }

    private int indexOf(String id) {
        for (int index = 0; index < variants.size(); index++) {
            if (variants.get(index).id().equals(id)) return index;
        }
        return 0;
    }

    // --- Drawing ---------------------------------------------------------------------------

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        var palette = HudPanel.palette();
        var toggles = ModuleVariantPreviewSpec.toggles(type);
        frame = frame(width, height, !toggles.isEmpty());
        long now = System.nanoTime();
        camera.advance(lastFrame == 0 ? 0 : Math.min(0.25f, (now - lastFrame) / 1.0e9f));
        lastFrame = now;
        double seconds = (now - startedAt) / 1.0e9;

        Rect panel = frame.panel();
        var shell = new Panel(Spacer.fixed(0, 0));
        shell.layout(font, FbiTheme.THEME, new Bounds(panel.x0(), panel.y0(), panel.width(), panel.height()));
        shell.render(context(g, mouseX, mouseY));
        header(g, panel);
        divider(g, mouseX, mouseY);
        drawList(g, mouseX, mouseY);
        drawViewport(g, mouseX, mouseY, seconds, toggles);
        drawDone(g, mouseX, mouseY);
    }

    private UiContext context(GuiGraphics g, double mouseX, double mouseY) {
        return new UiContext(g, font, FbiTheme.THEME, mouseX, mouseY, width, height);
    }

    private void header(GuiGraphics g, Rect panel) {
        HudView.paintHeader(g, font, new Bounds(panel.x0() + HudPanel.PAD, panel.y0() + HudPanel.PAD,
                        panel.width() - 2 * HudPanel.PAD, HEADER), getTitle().getString(), host.moduleName(),
                HudPanel.palette().accent());
    }

    private void divider(GuiGraphics g, int mouseX, int mouseY) {
        Rect line = frame.divider();
        var rule = new Divider(Divider.Orientation.VERTICAL, 1, null, Insets.symmetric(3, 0));
        rule.layout(font, FbiTheme.THEME, new Bounds(line.x0() - 3, line.y0(), 7, line.height()));
        rule.render(context(g, mouseX, mouseY));
    }

    /** Rows of the list inside a scissor; the brass scrollbar appears when they do not all fit. */
    private void drawList(GuiGraphics g, int mouseX, int mouseY) {
        var palette = HudPanel.palette();
        Rect list = frame.list();
        int rows = variants.size(), viewHeight = list.height();
        if (!scrollFixed) {
            scroll = scrollToShow(indexOf(selected), scroll, rows, viewHeight);
            scrollFixed = true;
        }
        scroll = clampScroll(scroll, rows, viewHeight);
        boolean bar = scrollable(rows, viewHeight);
        int right = bar ? list.x1() - BAR_WIDTH - 2 : list.x1();
        g.enableScissor(list.x0() - 2, list.y0(), list.x1() + 1, list.y1());
        for (int row = 0; row < rows; row++) {
            int top = list.y0() + row * ROW_HEIGHT - scroll;
            if (top + ROW_HEIGHT <= list.y0() || top >= list.y1()) continue;
            var variant = variants.get(row);
            boolean isSelected = variant.id().equals(selected);
            boolean hover = list.contains(mouseX, mouseY) && mouseX < right + 2 && mouseY >= top && mouseY < top + ROW_HEIGHT - 2;
            int rowBottom = top + ROW_HEIGHT - 2;
            if (isSelected) {
                g.fill(list.x0() - 2, top, right + 2, rowBottom, FbiTheme.METAL_MID);
                g.renderOutline(list.x0() - 2, top, right + 4 - list.x0(), rowBottom - top, FbiTheme.BRASS_SHADE);
                g.fill(list.x0() - 1, top + 1, list.x0() + 1, rowBottom - 1, FbiTheme.BRASS);
            } else if (hover) {
                g.fill(list.x0() - 2, top, right + 2, rowBottom, HudPanel.withAlpha(palette.buttonHover(), 0x80));
            }
            ItemStack icon = ModuleVariantPreview.iconStack(type, variant.id());
            g.renderItem(icon, list.x0() + 3, top + (ROW_HEIGHT - 2 - ICON) / 2);
            String name = HudPanel.fit(font, Component.translatable(variant.translationKey()).getString(),
                    right - (list.x0() + 3 + ICON + 5));
            g.drawString(font, name, list.x0() + 3 + ICON + 5, top + (ROW_HEIGHT - 2 - 8) / 2 + 1,
                    isSelected ? palette.text() : hover ? palette.text() : palette.mutedText(), false);
        }
        g.disableScissor();
        if (bar) {
            int trackTop = list.y0(), trackHeight = list.height();
            int thumb = thumbHeight(trackHeight, rows, viewHeight);
            int thumbTop = thumbTop(trackTop, trackHeight, scroll, rows, viewHeight);
            int barLeft = list.x1() - BAR_WIDTH;
            g.fill(barLeft, trackTop, list.x1(), trackTop + trackHeight, palette.divider());
            boolean over = draggingBar || mouseX >= barLeft - 2 && mouseX < list.x1() + 2 && list.contains(mouseX, mouseY);
            g.fill(barLeft, thumbTop, list.x1(), thumbTop + thumb, over ? FbiTheme.BRASS_BRIGHT : FbiTheme.BRASS);
        }
    }

    private void drawViewport(GuiGraphics g, int mouseX, int mouseY, double seconds,
                              List<ModuleVariantPreviewSpec.Toggle> toggles) {
        var palette = HudPanel.palette();
        Rect view = frame.viewport();
        // A recessed window: dark brass frame, shaded from the top left, over the deepest metal.
        g.fill(view.x0() - 1, view.y0() - 1, view.x1() + 1, view.y1() + 1, FbiTheme.BRASS_DARK);
        g.fill(view.x1(), view.y0() - 1, view.x1() + 1, view.y1() + 1, FbiTheme.BRASS_SHADE);
        g.fill(view.x0() - 1, view.y1(), view.x1() + 1, view.y1() + 1, FbiTheme.BRASS_SHADE);
        g.fill(view.x0(), view.y0(), view.x1(), view.y1(), FbiTheme.METAL_DEEP);
        g.fill(view.x0(), view.y0(), view.x1(), view.y0() + 1, FbiTheme.METAL_DARK);
        ModuleVariantPreview.render(g, view, type, selected, preview, camera, seconds);

        Rect caption = frame.caption();
        var variant = ModuleVariants.byId(selected).orElseThrow();
        String kind = Component.translatable(KEY + "kind." + variant.kind().name().toLowerCase(Locale.ROOT)).getString();
        String name = Component.translatable(variant.translationKey()).getString();
        int kindWidth = font.width(kind);
        g.drawString(font, HudPanel.fit(font, name, caption.width() - kindWidth - 6), caption.x0(), caption.y0() + 2,
                palette.text(), false);
        g.drawString(font, kind, caption.x1() - kindWidth, caption.y0() + 2, palette.mutedText(), false);

        // Footer toggles share the width evenly.
        Rect row = frame.toggles();
        var keys = new java.util.ArrayList<Rect>();
        for (int index = 0; index < toggles.size(); index++) {
            int count = toggles.size(), gap = 4;
            int keyWidth = (row.width() - gap * (count - 1)) / count;
            int x = row.x0() + index * (keyWidth + gap);
            Rect key = new Rect(x, row.y0() + 1, x + keyWidth, row.y1() - 1);
            keys.add(key);
            var toggle = toggles.get(index);
            button(g, key, toggleLabel(toggle), mouseX, mouseY,
                    toggle == ModuleVariantPreviewSpec.Toggle.POWER && preview.on);
        }
        toggleKeys = keys;
        if (view.contains(mouseX, mouseY) && !orbiting) {
            g.renderTooltip(font, Component.translatable(KEY + "drag_tooltip"), mouseX, mouseY);
        }
    }

    private String toggleLabel(ModuleVariantPreviewSpec.Toggle toggle) {
        String state = switch (toggle) {
            case POWER -> preview.on ? "on" : "off";
            case LAMP_COLOR -> preview.amber ? "amber" : "red";
            case ATTITUDE_SHAPE -> preview.wedge ? "wedge" : "plate";
        };
        return Component.translatable(KEY + "toggle." + state).getString();
    }

    private void drawDone(GuiGraphics g, int mouseX, int mouseY) {
        Rect done = frame.done();
        button(g, done, Component.translatable(KEY + "done").getString(), mouseX, mouseY, false);
    }

    /** A key painted as the lib paints its buttons; {@code lit} shows a toggle that is on. */
    private void button(GuiGraphics g, Rect key, String text, int mouseX, int mouseY, boolean lit) {
        Bounds bounds = new Bounds(key.x0(), key.y0(), key.width(), key.height());
        UiPaint.button(context(g, mouseX, mouseY), bounds, key.contains(mouseX, mouseY), lit, true, lit);
        String label = HudPanel.fit(font, text, key.width() - 6);
        g.drawString(font, label, key.x0() + (key.width() - font.width(label)) / 2,
                key.y0() + (key.height() - 8) / 2, lit ? FbiTheme.BRASS_BRIGHT : HudPanel.palette().text(), false);
    }

    // --- Input -----------------------------------------------------------------------------

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            Rect list = frame.list();
            int rows = variants.size();
            if (scrollable(rows, list.height()) && mouseX >= list.x1() - BAR_WIDTH - 2 && mouseX < list.x1() + 2
                    && list.contains(mouseX, mouseY)) {
                draggingBar = true;
                scrollFixed = true;
                scroll = scrollForThumb(mouseY, list.y0(), list.height(), rows, list.height());
                return true;
            }
            int row = rowAt(mouseY, list.y0(), list.height(), scroll, rows);
            if (row >= 0 && mouseX >= list.x0() - 2 && mouseX < list.x1()) {
                select(variants.get(row).id());
                playClick();
                return true;
            }
            var toggles = ModuleVariantPreviewSpec.toggles(type);
            for (int index = 0; index < toggleKeys.size() && index < toggles.size(); index++) {
                if (!toggleKeys.get(index).contains(mouseX, mouseY)) continue;
                preview.flip(toggles.get(index));
                playClick();
                return true;
            }
            if (frame.done().contains(mouseX, mouseY)) {
                playClick();
                onClose();
                return true;
            }
            if (frame.viewport().contains(mouseX, mouseY)) {
                orbiting = true;
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (button == 0 && draggingBar) {
            Rect list = frame.list();
            scroll = scrollForThumb(mouseY, list.y0(), list.height(), variants.size(), list.height());
            return true;
        }
        if (button == 0 && orbiting) {
            camera.drag(dragX, dragY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && (draggingBar || orbiting)) {
            draggingBar = false;
            orbiting = false;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        Rect list = frame.list();
        if (scrollY != 0 && list.contains(mouseX, mouseY)) {
            scrollFixed = true;
            scroll = scrollByWheel(scroll, scrollY, variants.size(), list.height());
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN) {
            step(key == GLFW.GLFW_KEY_UP ? -1 : 1);
            return true;
        }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    /** ESC and Done go back to the host screen, not out of the game menu. */
    @Override
    public void onClose() {
        if (minecraft != null) minecraft.setScreen(host.parentScreen());
    }

    @Override public boolean isPauseScreen() { return false; }

    private static void playClick() {
        var minecraft = net.minecraft.client.Minecraft.getInstance();
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
    }
}
