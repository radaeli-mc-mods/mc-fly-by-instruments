package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.network.AltitudeModuleActionPayload;
import com.radaeli.aeronauticsflybyinstruments.network.AltitudeModuleScreenPayload;
import com.radaeli.aeronauticsflybyinstruments.network.SetModuleVariantPayload;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Altimeter Module and Vertical Speed Indicator in the mod's screen language (visual guide §12): what the instrument
 * reads now and from where, and its settings. The altimeter sets the reference (sea level, a field elevation, raw Y, ground),
 * the selected altitude and its alert; the VSI its unit. Both hold the display palette. Every change applies at once;
 * the server answers with the fresh state, and the screen asks for it every half second while open.
 */
public final class AltitudeModuleScreen extends HudScreen implements ModuleVariantHost {
    static final String KEY = "gui.aeronautics_fly_by_instruments.altitude_module.";
    private static final int WIDTH = 220;
    private static final int REFRESH_TICKS = 10;
    static final List<String> REFERENCES = List.of("sea", "field", "raw", "agl");
    static final List<String> UNITS = List.of("bps", "bpm");
    static final List<String> DISPLAY_MODES = List.of("auto", "day", "night");
    /** Selected altitude and field elevation steps: plain click, and with Shift held. */
    static final int STEP = 10, STEP_SHIFT = 100, FIELD_STEP = 1, FIELD_STEP_SHIFT = 10;

    private final Consumer<AltitudeModuleActionPayload> sender;
    /** Where a pick of the model picker goes; the tests swap it. */
    Consumer<SetModuleVariantPayload> variantSender = PacketDistributor::sendToServer;
    private AltitudeModuleScreenPayload payload;
    private int ticks;

    public AltitudeModuleScreen(AltitudeModuleScreenPayload payload) {
        this(payload, PacketDistributor::sendToServer);
    }

    AltitudeModuleScreen(AltitudeModuleScreenPayload payload, Consumer<AltitudeModuleActionPayload> sender) {
        super(Component.translatable(KEY + "title." + payload.kind()));
        this.payload = payload;
        this.sender = sender;
    }

    boolean isFor(AltitudeModuleScreenPayload other) {
        return payload.position().equals(other.position()) && payload.column() == other.column()
                && payload.row() == other.row();
    }

    void accept(AltitudeModuleScreenPayload updated) { payload = updated; }

    boolean altimeter() { return payload.kind().equals("altimeter"); }

    boolean hasModelButton() { return ModuleVariantHost.offered(moduleType()); }

    private void openVariantPicker() {
        if (minecraft != null) minecraft.setScreen(new ModuleVariantPickerScreen(this));
    }

    // --- ModuleVariantHost -----------------------------------------------------------------

    @Override public net.minecraft.client.gui.screens.Screen parentScreen() { return this; }
    @Override public String moduleType() {
        var fallback = altimeter() ? PanelCoordinates.ALTIMETER : PanelCoordinates.VERTICAL_SPEED_INDICATOR;
        var level = net.minecraft.client.Minecraft.getInstance() == null
                ? null : net.minecraft.client.Minecraft.getInstance().level;
        if (level != null && level.getBlockEntity(payload.position())
                instanceof com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity table) {
            return table.grid().at(payload.column(), payload.row())
                    .map(com.radaeli.aeronauticsflybyinstruments.panel.PanelGrid.Module::type)
                    .filter(PanelCoordinates::isAltitudeModule).orElse(fallback);
        }
        return fallback;
    }
    @Override public String moduleName() { return tr(KEY + "title." + payload.kind()); }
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
        sender.accept(new AltitudeModuleActionPayload(payload.position(), payload.column(), payload.row(),
                payload.interactionToken(), action, value));
    }

    void reference(String reference) {
        if (!reference.equals(payload.reference())) send("reference", REFERENCES.indexOf(reference));
    }

    void selectedAltitude(int delta) {
        send("selected_altitude", payload.selectedAltitude() + delta);
    }

    void fieldElevation(int delta) {
        send("field_elevation", payload.fieldElevation() + delta);
    }

    void unit(String unit) {
        if (!unit.equals(payload.unit())) send("unit", UNITS.indexOf(unit));
    }

    void displayMode(String mode) {
        if (!mode.equals(payload.displayMode())) send("display_" + mode, 0);
    }

    private static int step(int plain, int shifted) {
        return hasShiftDown() ? shifted : plain;
    }

    @Override
    protected HudPanel build() {
        var palette = HudPanel.palette();
        boolean ok = payload.status().equals("ok");
        boolean ground = altimeter() && payload.reference().equals("agl");
        HudPanel panel = new HudPanel(WIDTH).accent(ok ? palette.success() : palette.error())
                .header(tr(KEY + "title." + payload.kind()), tr(KEY + "status." + payload.status()));
        if (hasModelButton()) {
            panel.buttons(List.of(ModuleVariantHost.buttonLabel(payload.variant())), List.of(this::openVariantPicker));
            panel.tooltip(tr(ModuleVariantPickerScreen.KEY + "button_tooltip"));
        }

        panel.section(tr(KEY + "reading"), tr(KEY + "info_reading." + payload.kind()));
        if (!ok) {
            panel.note(tr(KEY + (ground ? "no_data_note_agl" : "no_data_note")));
        } else if (altimeter()) {
            panel.row(tr(KEY + "altitude"), altitude(payload.altitude(), payload.reference()));
            panel.row(tr(KEY + "vertical_speed"), verticalSpeed(payload.verticalSpeed(), "bps"));
            panel.row(tr(KEY + "alert"), tr(KEY + "alert_state." + payload.alert()), alertColor(payload.alert()), null);
        } else {
            panel.row(tr(KEY + "vertical_speed"), verticalSpeed(payload.verticalSpeed(), payload.unit()));
        }
        panel.row(tr(KEY + (ground ? "radar_altimeter" : "unit")), tr(KEY + "link." + payload.attitude()), linkColor(payload.attitude()), null);

        if (altimeter()) {
            panel.section(tr(KEY + "reference"), tr(KEY + "info_reference"));
            for (String reference : REFERENCES) {
                panel.choice(tr(KEY + "reference." + reference), "", reference.equals(payload.reference()), true,
                        () -> reference(reference)).tooltip(tr(KEY + "reference." + reference + "_note"));
            }
            if (payload.reference().equals("field")) {
                panel.stepper(tr(KEY + "field_elevation"), tr(KEY + "y_value", payload.fieldElevation()),
                        () -> fieldElevation(-step(FIELD_STEP, FIELD_STEP_SHIFT)),
                        () -> fieldElevation(step(FIELD_STEP, FIELD_STEP_SHIFT)));
                panel.tooltip(tr(KEY + "step_note", FIELD_STEP, FIELD_STEP_SHIFT));
                panel.buttons(List.of(tr(KEY + "field_here")), List.of(() -> send("field_here", 0)));
                panel.tooltip(tr(KEY + "field_here_note"));
            }

            panel.section(tr(KEY + "selected"), tr(KEY + "info_selected"));
            panel.stepper(tr(KEY + "selected_altitude"), tr(KEY + "blocks", payload.selectedAltitude()),
                    () -> selectedAltitude(-step(STEP, STEP_SHIFT)), () -> selectedAltitude(step(STEP, STEP_SHIFT)));
            panel.tooltip(tr(KEY + "step_note", STEP, STEP_SHIFT));
            panel.choice(tr(KEY + "alert_enabled"), "", payload.alertEnabled(), true,
                    () -> send("alert", payload.alertEnabled() ? 0 : 1)).tooltip(tr(KEY + "alert_enabled_note"));
        } else {
            panel.section(tr(KEY + "unit_section"), tr(KEY + "info_unit"));
            for (String unit : UNITS) {
                panel.choice(tr(KEY + "unit." + unit), "", unit.equals(payload.unit()), true, () -> unit(unit))
                        .tooltip(tr(KEY + "unit." + unit + "_note"));
            }
        }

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

    private static int alertColor(String alert) {
        var palette = HudPanel.palette();
        return alert.equals("off") ? palette.mutedText() : palette.warning();
    }

    /** "142 b (SEA)"; dashes without a value. */
    static String altitude(double blocks, String reference) {
        if (Double.isNaN(blocks)) return "---";
        return tr(KEY + "altitude_value", String.format(Locale.ROOT, "%.0f", blocks),
                tr(KEY + "reference_short." + reference));
    }

    /** "+2.4 b/s" or "+140 b/min" (rounded to tens, as the dial reads); dashes without a value. */
    static String verticalSpeed(double blocksPerSecond, String unit) {
        if (Double.isNaN(blocksPerSecond)) return "---";
        if (unit.equals("bpm")) {
            long perMinute = Math.round(blocksPerSecond * 6) * 10;
            return tr(KEY + "speed_bpm", (perMinute > 0 ? "+" : "") + perMinute);
        }
        String value = String.format(Locale.ROOT, "%.1f", blocksPerSecond);
        return tr(KEY + "speed_bps", (blocksPerSecond >= 0.05 ? "+" : "") + value);
    }
}
