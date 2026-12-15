package com.radaeli.aeronauticsflybyinstruments.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

/**
 * Debug panel to calibrate the instrument displays under shader packs ({@link DisplayPass}): the pass as radio
 * buttons and the day and night brightness and the gamma as sliders in their ranges. It leaves the world visible and the game running, so
 * every change shows on the displays at once. Opened and closed with the {@code =/+} key; nothing is saved. Dev
 * environment only (not registered in production), and temporary, like the {@code /fbi_display} commands.
 */
public final class DisplayCalibrationScreen extends Screen {
    static final KeyMapping OPEN = new KeyMapping(
            "key.aeronautics_fly_by_instruments.display_calibration",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_EQUAL,
            "key.categories.aeronautics_fly_by_instruments");

    private static final int MARGIN = 10, PAD = 6, WIDTH = 220, ROW = 20, GAP = 4;
    private static final float STEP = 0.05f;
    /** Widget rows: pass, day, night, gamma, buttons. */
    private static final int ROWS = 5;

    private final List<Button> passButtons = new ArrayList<>();
    private Slider day, night, gamma;

    public DisplayCalibrationScreen() {
        super(Component.literal("Display calibration"));
    }

    public static void registerKeyMapping(RegisterKeyMappingsEvent event) {
        event.register(OPEN);
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        while (OPEN.consumeClick()) {
            if (minecraft.screen == null && minecraft.level != null) minecraft.setScreen(new DisplayCalibrationScreen());
        }
    }

    @Override
    protected void init() {
        passButtons.clear();
        int x = MARGIN + PAD, y = MARGIN + PAD + 12, inner = WIDTH - 2 * PAD;
        var modes = DisplayPass.Mode.values();
        int buttonWidth = (inner - GAP * (modes.length - 1)) / modes.length;
        for (int i = 0; i < modes.length; i++) {
            var mode = modes[i];
            var button = Button.builder(Component.empty(), pressed -> {
                DisplayPass.setMode(mode);
                refresh();
            }).bounds(x + i * (buttonWidth + GAP), y, buttonWidth, ROW).build();
            passButtons.add(addRenderableWidget(button));
        }
        y += ROW + GAP;
        day = addRenderableWidget(new Slider(x, y, inner, "Brightness (day)", DisplayPass.MIN_BRIGHTNESS,
                DisplayPass.MAX_BRIGHTNESS, DisplayPass.dayBrightness(), DisplayPass::setDayBrightness));
        y += ROW + GAP;
        night = addRenderableWidget(new Slider(x, y, inner, "Brightness (night)", DisplayPass.MIN_BRIGHTNESS,
                DisplayPass.MAX_BRIGHTNESS, DisplayPass.nightBrightness(), DisplayPass::setNightBrightness));
        y += ROW + GAP;
        gamma = addRenderableWidget(new Slider(x, y, inner, "Gamma", DisplayPass.MIN_GAMMA, DisplayPass.MAX_GAMMA,
                DisplayPass.gamma(), DisplayPass::setGamma));
        y += ROW + GAP;
        int half = (inner - GAP) / 2;
        addRenderableWidget(Button.builder(Component.literal("Reset"), pressed -> {
            DisplayPass.reset();
            day.set(DisplayPass.dayBrightness());
            night.set(DisplayPass.nightBrightness());
            gamma.set(DisplayPass.gamma());
            refresh();
        }).bounds(x, y, half, ROW).build());
        addRenderableWidget(Button.builder(Component.literal("Close"), pressed -> onClose())
                .bounds(x + half + GAP, y, half, ROW).build());
        refresh();
    }

    /** Marks the selected pass, radio style. */
    private void refresh() {
        var modes = DisplayPass.Mode.values();
        for (int i = 0; i < passButtons.size(); i++) {
            boolean selected = modes[i] == DisplayPass.mode();
            passButtons.get(i).setMessage(Component.literal((selected ? "● " : "○ ") + modes[i].id()));
        }
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // No blur or dim: the displays behind are what is being calibrated.
        int height = PAD + 12 + ROWS * (ROW + GAP) + 23 + PAD;
        graphics.fill(MARGIN, MARGIN, MARGIN + WIDTH, MARGIN + height, 0xC0101218);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawString(font, title, MARGIN + PAD, MARGIN + PAD, 0xFFE4B763);
        var level = Minecraft.getInstance().level;
        boolean end = level != null && level.dimension() == Level.END;
        boolean pack = ShaderCompat.packInUse();
        var pass = DisplayPass.resolve(DisplayPass.mode(), pack, end);
        float daylight = DisplayRenderTypes.daylight();
        String status = String.format(Locale.ROOT, "Drawing: %s | shader pack %s",
                pass.name().toLowerCase(Locale.ROOT), pack ? "on" : "off");
        String now = pass == DisplayPass.Pass.FLAT ? "Sliders have no effect on flat"
                : String.format(Locale.ROOT, "Brightness now %.2f (daylight %.0f%%)",
                        DisplayPass.brightness(daylight), daylight * 100);
        int y = MARGIN + PAD + 12 + ROWS * (ROW + GAP) + 2;
        graphics.drawString(font, status, MARGIN + PAD, y, 0xFFB0B4C0);
        graphics.drawString(font, now, MARGIN + PAD, y + 11, 0xFFB0B4C0);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (OPEN.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** A slider over a value range, snapped to {@link #STEP}, that applies as it moves. */
    private static final class Slider extends AbstractSliderButton {
        private final String label;
        private final float min, max;
        private final java.util.function.Consumer<Float> apply;

        Slider(int x, int y, int width, String label, float min, float max, float current,
               java.util.function.Consumer<Float> apply) {
            super(x, y, width, ROW, Component.empty(), 0);
            this.label = label;
            this.min = min;
            this.max = max;
            this.apply = apply;
            set(current);
        }

        /** Moves the slider to a value without applying it again. */
        void set(float current) {
            value = (Math.max(min, Math.min(max, current)) - min) / (max - min);
            updateMessage();
        }

        private float current() {
            float raw = (float) (min + value * (max - min));
            return Math.max(min, Math.min(max, Math.round(raw / STEP) * STEP));
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.literal(String.format(Locale.ROOT, "%s: %.2f", label, current())));
        }

        @Override
        protected void applyValue() {
            apply.accept(current());
        }
    }
}
