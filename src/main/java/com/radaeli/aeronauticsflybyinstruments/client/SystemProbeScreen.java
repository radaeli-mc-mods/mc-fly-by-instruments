package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.network.SystemProbeActionPayload;
import com.radaeli.aeronauticsflybyinstruments.network.SystemProbeScreenPayload;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemProbeConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringUtil;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * System Probe: the live reading, the alert's name (the player's own, or Fuel / Battery by default), what it reads
 * and when it alerts. The name is typed into the field and applies with Enter, on leaving the field or on closing;
 * the other settings apply at once. The screen asks the server for a fresh reading every half second.
 */
public final class SystemProbeScreen extends HudScreen {
    static final String KEY = "gui.aeronautics_fly_by_instruments.system_probe.";
    private static final int WIDTH = 220;
    private static final int REFRESH_TICKS = 10;
    static final int CAUTION_COLOR = 0xFFE0A030;
    private static final int STEP = 5;

    private final Consumer<SystemProbeActionPayload> sender;
    private SystemProbeScreenPayload payload;
    private String name;
    private boolean editing;
    private int ticks;

    public SystemProbeScreen(SystemProbeScreenPayload payload) {
        this(payload, PacketDistributor::sendToServer);
    }

    SystemProbeScreen(SystemProbeScreenPayload payload, Consumer<SystemProbeActionPayload> sender) {
        super(Component.translatable(KEY + "title"));
        this.payload = payload;
        this.sender = sender;
        this.name = payload.label();
    }

    public static void openOrUpdate(SystemProbeScreenPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof SystemProbeScreen open && open.position().equals(payload.position())) {
            open.accept(payload);
        } else {
            minecraft.setScreen(new SystemProbeScreen(payload));
        }
    }

    BlockPos position() { return payload.position(); }

    SystemProbeScreenPayload payload() { return payload; }

    String name() { return name; }

    boolean editing() { return editing; }

    void accept(SystemProbeScreenPayload updated) {
        payload = updated;
        if (!editing) name = updated.label();
    }

    @Override
    public void tick() {
        if (++ticks % REFRESH_TICKS == 0) send("refresh", "", 0, 0);
    }

    void send(String action, String text, int first, int second) {
        sender.accept(new SystemProbeActionPayload(payload.position(), action, text, first, second));
    }

    @Override
    protected HudPanel build() {
        var palette = HudPanel.palette();
        int severityColor = payload.severity() >= 3 ? palette.warning()
                : payload.severity() >= 2 ? CAUTION_COLOR : palette.success();
        HudPanel panel = new HudPanel(WIDTH).header(tr(KEY + "title"), payload.effectiveLabel());
        if (payload.severity() >= 2) panel.accent(severityColor);

        panel.section(tr(KEY + "reading"), tr(KEY + "info_reading"));
        if (!payload.status().equals("ok")) {
            panel.row(tr(KEY + "status"), tr(KEY + "status." + payload.status()), palette.warning(), null);
            panel.note(tr(KEY + "no_target_note"));
        } else {
            String unit = payload.kind().equals("energy") ? "FE" : "mB";
            panel.row(tr(KEY + "kind"), tr(KEY + "kind." + payload.kind()));
            panel.row(tr(KEY + "level"), percent(payload.ratio()), severityColor, null);
            panel.row(tr(KEY + "amount"), amount(payload.amount()) + " / " + amount(payload.capacity()) + " " + unit);
            panel.row(tr(KEY + "alert"), tr(KEY + "severity." + severity(payload.severity())), severityColor, null);
        }
        panel.row(tr(KEY + "redstone"), Integer.toString(payload.redstone())).tooltip(tr(KEY + "redstone_note"));

        panel.section(tr(KEY + "name"), tr(KEY + "info_name"));
        panel.field(tr(KEY + "name"), name, payload.kind().equals("energy") ? SystemProbeConfig.DEFAULT_ENERGY_LABEL
                : SystemProbeConfig.DEFAULT_FLUID_LABEL, editing, false, () -> editing = true);
        panel.tooltip(tr(KEY + "name_note"));
        panel.buttons(List.of(tr(KEY + "apply_name"), tr(KEY + "default_name")),
                List.of(this::commitName, this::resetName));

        panel.section(tr(KEY + "mode"), tr(KEY + "info_mode"));
        for (SystemProbeConfig.Mode mode : SystemProbeConfig.Mode.values()) {
            panel.choice(tr(KEY + "mode." + mode.id()), "", payload.mode().equals(mode.id()), true,
                    () -> { commitName(); send("mode", mode.id(), 0, 0); });
        }

        panel.section(tr(KEY + "thresholds"), tr(KEY + "info_thresholds"));
        panel.choice(tr(KEY + "direction.low"), "", !payload.inverted(), true, () -> setInverted(false))
                .tooltip(tr(KEY + "direction.low_note"));
        panel.choice(tr(KEY + "direction.high"), "", payload.inverted(), true, () -> setInverted(true))
                .tooltip(tr(KEY + "direction.high_note"));
        panel.stepper(tr(KEY + "caution"), payload.caution() + "%",
                () -> setThresholds(payload.caution() - STEP, payload.warning()),
                () -> setThresholds(payload.caution() + STEP, payload.warning()));
        panel.stepper(tr(KEY + "warning"), payload.warning() + "%",
                () -> setThresholds(payload.caution(), payload.warning() - STEP),
                () -> setThresholds(payload.caution(), payload.warning() + STEP));
        panel.note(tr(KEY + (payload.inverted() ? "thresholds_high_note" : "thresholds_low_note"),
                payload.caution(), payload.warning()));
        return panel;
    }

    private void setInverted(boolean inverted) {
        if (inverted != payload.inverted()) send("inverted", "", inverted ? 1 : 0, 0);
    }

    /** Only a valid pair is sent: caution stays on the safe side of warning. */
    void setThresholds(int caution, int warning) {
        caution = Math.clamp(caution, 0, 100);
        warning = Math.clamp(warning, 0, 100);
        boolean valid = payload.inverted() ? caution < warning : caution > warning;
        if (valid) send("thresholds", "", caution, warning);
    }

    void commitName() {
        editing = false;
        String trimmed = name.trim();
        name = trimmed;
        if (!trimmed.equals(payload.label())) send("label", trimmed, 0, 0);
    }

    void resetName() {
        name = "";
        commitName();
    }

    void type(char character) {
        if (!editing || !StringUtil.isAllowedChatCharacter(character)
                || name.length() >= SystemProbeConfig.MAX_LABEL_LENGTH) return;
        name += character;
    }

    @Override
    public boolean charTyped(char character, int modifiers) {
        if (!editing) return super.charTyped(character, modifiers);
        type(character);
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (editing) {
            switch (keyCode) {
                case GLFW.GLFW_KEY_BACKSPACE -> {
                    name = hasControlDown() || name.isEmpty() ? "" : name.substring(0, name.length() - 1);
                    return true;
                }
                case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_TAB -> {
                    commitName();
                    return true;
                }
                default -> {
                    if (isPaste(keyCode) && minecraft != null) {
                        for (char character : minecraft.keyboardHandler.getClipboard().toCharArray()) type(character);
                        return true;
                    }
                    // Letters that are also key bindings (E closes inventories) must reach the field.
                    if (keyCode != GLFW.GLFW_KEY_ESCAPE) return true;
                }
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        boolean wasEditing = editing;
        editing = false;
        boolean handled = super.mouseClicked(mouseX, mouseY, button);
        // A click anywhere but the field leaves it and applies the name.
        if (wasEditing && !editing) commitName();
        return handled;
    }

    @Override
    public void onClose() {
        if (editing) commitName();
        super.onClose();
    }

    static String severity(int severity) {
        return severity >= 3 ? "warning" : severity >= 2 ? "caution" : "normal";
    }

    static String percent(double ratio) {
        return Double.isNaN(ratio) ? "---" : String.format(Locale.ROOT, "%.0f%%", ratio * 100);
    }

    static String amount(long value) {
        if (value >= 1_000_000_000L) return String.format(Locale.ROOT, "%.1fG", value / 1e9);
        if (value >= 1_000_000L) return String.format(Locale.ROOT, "%.1fM", value / 1e6);
        if (value >= 10_000L) return String.format(Locale.ROOT, "%.1fk", value / 1e3);
        return Long.toString(value);
    }
}
