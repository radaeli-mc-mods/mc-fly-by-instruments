package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.network.SetModuleVariantPayload;
import com.radaeli.aeronauticsflybyinstruments.network.TurnCoordinatorActionPayload;
import com.radaeli.aeronauticsflybyinstruments.network.TurnCoordinatorScreenPayload;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates;
import com.radaeli.aeronauticsflybyinstruments.panel.TurnCoordinatorMath;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Turn Coordinator in the mod's screen language (visual guide §12): what the instrument reads now and from where, the
 * standard rate (the turn rate at which the miniature aircraft meets its mark) and the display palette. Every change
 * applies at once; the server answers with the fresh state, and the screen asks for it every half second while open.
 */
public final class TurnCoordinatorScreen extends HudScreen implements ModuleVariantHost {
    static final String KEY = "gui.aeronautics_fly_by_instruments.turn_coordinator.";
    private static final int WIDTH = 220;
    private static final int REFRESH_TICKS = 10;
    static final List<String> DISPLAY_MODES = List.of("auto", "day", "night");

    private final Consumer<TurnCoordinatorActionPayload> sender;
    /** Where a pick of the model picker goes; the tests swap it. */
    Consumer<SetModuleVariantPayload> variantSender = PacketDistributor::sendToServer;
    private TurnCoordinatorScreenPayload payload;
    private int ticks;

    public TurnCoordinatorScreen(TurnCoordinatorScreenPayload payload) {
        this(payload, PacketDistributor::sendToServer);
    }

    TurnCoordinatorScreen(TurnCoordinatorScreenPayload payload, Consumer<TurnCoordinatorActionPayload> sender) {
        super(Component.translatable(KEY + "title"));
        this.payload = payload;
        this.sender = sender;
    }

    boolean isFor(TurnCoordinatorScreenPayload other) {
        return payload.position().equals(other.position()) && payload.column() == other.column()
                && payload.row() == other.row();
    }

    void accept(TurnCoordinatorScreenPayload updated) { payload = updated; }

    boolean hasModelButton() { return ModuleVariantHost.offered(moduleType()); }

    private void openVariantPicker() {
        if (minecraft != null) minecraft.setScreen(new ModuleVariantPickerScreen(this));
    }

    // --- ModuleVariantHost -----------------------------------------------------------------

    @Override public net.minecraft.client.gui.screens.Screen parentScreen() { return this; }
    @Override public String moduleType() {
        var level = net.minecraft.client.Minecraft.getInstance() == null
                ? null : net.minecraft.client.Minecraft.getInstance().level;
        if (level != null && level.getBlockEntity(payload.position())
                instanceof com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity table) {
            return table.grid().at(payload.column(), payload.row())
                    .map(com.radaeli.aeronauticsflybyinstruments.panel.PanelGrid.Module::type)
                    .filter(PanelCoordinates::isTurnCoordinator).orElse(PanelCoordinates.TURN_COORDINATOR);
        }
        return PanelCoordinates.TURN_COORDINATOR;
    }
    @Override public String moduleName() { return tr(KEY + "title"); }
    @Override public String variant() { return payload.variant(); }
    @Override public void chooseVariant(String variant) {
        ModuleVariantHost.send(variantSender, moduleType(), ModuleVariantHost.request(payload.position(),
                payload.column(), payload.row(), variant, payload.interactionToken()));
    }

    @Override
    public void tick() {
        if (++ticks % REFRESH_TICKS == 0) send("refresh", 0);
    }

    void send(String action, int value) {
        sender.accept(new TurnCoordinatorActionPayload(payload.position(), payload.column(), payload.row(),
                payload.interactionToken(), action, value));
    }

    /** Moves the standard rate by {@code steps} steps of {@link TurnCoordinatorMath#STANDARD_RATE_STEP}, within range. */
    void standardRate(int steps) {
        double next = payload.standardRate() + steps * TurnCoordinatorMath.STANDARD_RATE_STEP;
        if (next < TurnCoordinatorMath.MIN_STANDARD_RATE || next > TurnCoordinatorMath.MAX_STANDARD_RATE) return;
        send("standard_rate", (int) Math.round(next * 10));
    }

    void displayMode(String mode) {
        if (!mode.equals(payload.displayMode())) send("display_" + mode, 0);
    }

    @Override
    protected HudPanel build() {
        var palette = HudPanel.palette();
        boolean ok = payload.status().equals("ok");
        boolean degraded = payload.status().equals("degraded");
        HudPanel panel = new HudPanel(WIDTH).accent(ok ? palette.success() : degraded ? palette.warning() : palette.error())
                .header(tr(KEY + "title"), tr(KEY + "status." + payload.status()));
        if (hasModelButton()) {
            panel.buttons(List.of(ModuleVariantHost.buttonLabel(payload.variant())), List.of(this::openVariantPicker));
            panel.tooltip(tr(ModuleVariantPickerScreen.KEY + "button_tooltip"));
        }

        panel.section(tr(KEY + "reading"), tr(KEY + "info_reading"));
        if (payload.status().equals("no_data")) {
            panel.note(tr(KEY + "no_data_note"));
        } else {
            panel.row(tr(KEY + "turn_rate"), turnRate(payload.turnRate()));
            panel.row(tr(KEY + "slip"), slip(payload.slip()));
            if (degraded) panel.note(tr(KEY + "degraded_note"));
        }
        panel.row(tr(KEY + "unit"), tr(KEY + "link." + payload.attitude()), linkColor(payload.attitude()), null);

        panel.section(tr(KEY + "standard"), tr(KEY + "info_standard"));
        panel.stepper(tr(KEY + "standard_rate"), tr(KEY + "rate_value", rate(payload.standardRate())),
                () -> standardRate(-1), () -> standardRate(1));
        panel.tooltip(tr(KEY + "step_note", rate(TurnCoordinatorMath.STANDARD_RATE_STEP),
                rate(TurnCoordinatorMath.MIN_STANDARD_RATE), rate(TurnCoordinatorMath.MAX_STANDARD_RATE)));

        panel.section(tr(KEY + "display"), tr(KEY + "info_display"));
        for (String mode : DISPLAY_MODES) {
            panel.choice(tr(KEY + "display." + mode), "", mode.equals(payload.displayMode()), true,
                    () -> displayMode(mode)).tooltip(tr(KEY + "display." + mode + "_note"));
        }
        return panel;
    }

    private static int linkColor(String link) {
        var palette = HudPanel.palette();
        return switch (link) {
            case "ok" -> palette.success();
            case "none", "no_network" -> palette.error();
            default -> palette.warning();
        };
    }

    private static String rate(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    /** "R 2.5" or "L 1.0" degrees per second; dashes without a value. */
    static String turnRate(double degreesPerSecond) {
        if (Double.isNaN(degreesPerSecond)) return "---";
        String side = degreesPerSecond >= 0.05 ? "R" : degreesPerSecond <= -0.05 ? "L" : "";
        return tr(KEY + "rate_value", side + (side.isEmpty() ? "" : " ") + rate(Math.abs(degreesPerSecond)));
    }

    /** "L 3.2" or "R 0.5" degrees; dashes without a value. The side is where the ball sits (opposite the force). */
    static String slip(double degrees) {
        if (Double.isNaN(degrees)) return "---";
        String side = degrees >= 0.05 ? "L" : degrees <= -0.05 ? "R" : "";
        return tr(KEY + "slip_value", side + (side.isEmpty() ? "" : " ") + rate(Math.abs(degrees)));
    }
}
