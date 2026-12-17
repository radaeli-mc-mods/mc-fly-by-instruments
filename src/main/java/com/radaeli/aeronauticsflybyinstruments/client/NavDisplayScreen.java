package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.network.NavDisplayActionPayload;
import com.radaeli.aeronauticsflybyinstruments.network.NavDisplayScreenPayload;
import com.radaeli.aeronauticsflybyinstruments.network.SetModuleVariantPayload;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.panel.NavDisplayData;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelGrid;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Navigation Display in the mod's screen language (visual guide §12): what the display shows now, where it gets it
 * from on the cable network, which page it draws and which FMS it follows. Every change applies at once; the server
 * answers with the fresh state, and the screen asks for it every half second while open.
 */
public final class NavDisplayScreen extends HudScreen implements ModuleVariantHost {
    static final String KEY = "gui.aeronautics_fly_by_instruments.navigation_display.";
    private static final int WIDTH = 220;
    private static final int REFRESH_TICKS = 10;
    static final List<String> DISPLAY_MODES = List.of("auto", "day", "night");

    private final Consumer<NavDisplayActionPayload> sender;
    /** Where a pick of the model picker goes; the tests swap it. */
    Consumer<SetModuleVariantPayload> variantSender = PacketDistributor::sendToServer;
    private NavDisplayScreenPayload payload;
    private int ticks;

    public NavDisplayScreen(NavDisplayScreenPayload payload) {
        this(payload, PacketDistributor::sendToServer);
    }

    NavDisplayScreen(NavDisplayScreenPayload payload, Consumer<NavDisplayActionPayload> sender) {
        super(Component.translatable(KEY + "title"));
        this.payload = payload;
        this.sender = sender;
    }

    boolean isFor(NavDisplayScreenPayload other) {
        return payload.position().equals(other.position()) && payload.column() == other.column()
                && payload.row() == other.row();
    }

    void accept(NavDisplayScreenPayload updated) { payload = updated; }

    boolean hasModelButton() { return ModuleVariantHost.offered(moduleType()); }

    private void openVariantPicker() {
        if (minecraft != null) minecraft.setScreen(new ModuleVariantPickerScreen(this));
    }

    // --- ModuleVariantHost -----------------------------------------------------------------

    @Override public net.minecraft.client.gui.screens.Screen parentScreen() { return this; }

    /** The payload does not say which size the module is: ask the table the screen belongs to, the 2x2 when it is not around. */
    @Override public String moduleType() {
        var level = Minecraft.getInstance() == null ? null : Minecraft.getInstance().level;
        if (level != null && level.getBlockEntity(payload.position()) instanceof ModularTableBlockEntity table) {
            return table.grid().at(payload.column(), payload.row()).map(PanelGrid.Module::type)
                    .filter(PanelCoordinates::isNavDisplay).orElse(PanelCoordinates.NAVIGATION_DISPLAY);
        }
        return PanelCoordinates.NAVIGATION_DISPLAY;
    }

    @Override public String moduleName() { return tr(KEY + "title"); }
    @Override public String variant() { return payload.variant(); }
    @Override public void chooseVariant(String variant) {
        ModuleVariantHost.send(variantSender, moduleType(), ModuleVariantHost.request(payload.position(),
                payload.column(), payload.row(), variant, payload.interactionToken()));
    }

    @Override
    public void tick() {
        if (++ticks % REFRESH_TICKS == 0) send("refresh", 0, Optional.empty());
    }

    void send(String action, int value, Optional<UUID> fms) {
        sender.accept(new NavDisplayActionPayload(payload.position(), payload.column(), payload.row(),
                payload.interactionToken(), action, value, fms));
    }

    /** Chooses the page ({@code rose} or {@code arc}); a no-op on the current one. */
    void mode(String mode) {
        if (!mode.equals(payload.mode())) send("mode", NavDisplayData.Mode.byId(mode).orElseThrow().ordinal(), Optional.empty());
    }

    void orientation(String orientation) {
        if (!orientation.equals(payload.orientation())) {
            send("orientation", NavDisplayData.Orientation.byId(orientation).orElseThrow().ordinal(), Optional.empty());
        }
    }

    void range(int blocks) {
        if (blocks != payload.range()) send("range", blocks, Optional.empty());
    }

    void cdiScale(int blocksPerDot) {
        if (blocksPerDot != payload.cdiScale()) send("cdi", blocksPerDot, Optional.empty());
    }

    /** Follows this FMS, or the first one found when {@code id} is empty; a no-op on the current choice. */
    void fms(Optional<UUID> id) {
        if (!id.equals(payload.fmsLink())) send("fms", 0, id);
    }

    /** Turns the terrain map on or off; a no-op on the current state. */
    void terrain(boolean on) {
        if (on != payload.terrainOn()) send("terrain", on ? 1 : 0, Optional.empty());
    }

    /** Holds the display palette ({@code auto}, {@code day} or {@code night}); a no-op on the current one. */
    void displayMode(String mode) {
        if (!mode.equals(payload.displayMode())) send("display_" + mode, 0, Optional.empty());
    }

    @Override
    protected HudPanel build() {
        var palette = HudPanel.palette();
        String status = payload.status();
        int accent = status.equals("ok") ? palette.success() : palette.error();
        HudPanel panel = new HudPanel(WIDTH).accent(accent)
                .header(tr(KEY + "title"), tr(KEY + "status." + status));
        if (hasModelButton()) {
            panel.buttons(List.of(ModuleVariantHost.buttonLabel(payload.variant())), List.of(this::openVariantPicker));
            panel.tooltip(tr(ModuleVariantPickerScreen.KEY + "button_tooltip"));
        }

        panel.section(tr(KEY + "navigation"), tr(KEY + "info_navigation"));
        if (status.equals("no_data")) {
            panel.note(tr(KEY + "no_data_note"));
        } else {
            panel.row(tr(KEY + "heading"), degrees(payload.heading()));
        }
        boolean fmsOk = payload.fms().equals("ok");
        if (fmsOk && !payload.waypoint().isEmpty()) {
            panel.row(tr(KEY + "waypoint"), payload.waypoint());
            panel.row(tr(KEY + "distance"), blocks(payload.distance()));
            panel.row(tr(KEY + "ground_speed"), speed(payload.groundSpeed()));
            panel.row(tr(KEY + "eta"), eta(payload.eta()));
            panel.row(tr(KEY + "cross_track"), crossTrack(payload.crossTrack()));
        } else if (fmsOk) {
            panel.note(tr(KEY + "no_waypoint_note"));
        } else {
            panel.note(tr(KEY + "no_fms_note"));
        }

        panel.section(tr(KEY + "sources"), tr(KEY + "info_sources"));
        panel.row(tr(KEY + "unit"), tr(KEY + "link." + payload.attitude()), linkColor(payload.attitude(), true), null);
        panel.row(tr(KEY + "fms"), tr(KEY + "fms_state." + payload.fms()), fmsColor(payload.fms()), null);
        panel.row(tr(KEY + "velocity"), tr(KEY + "link." + payload.velocity()),
                linkColor(payload.velocity(), false), null);

        panel.section(tr(KEY + "page"), tr(KEY + "info_page"));
        for (var mode : NavDisplayData.Mode.values()) {
            panel.choice(tr(KEY + "mode." + mode.id()), "", mode.id().equals(payload.mode()), true,
                    () -> mode(mode.id())).tooltip(tr(KEY + "mode." + mode.id() + "_note"));
        }
        boolean arc = payload.mode().equals("arc");
        for (var orientation : NavDisplayData.Orientation.values()) {
            panel.choice(tr(KEY + "orientation." + orientation.id()), "", orientation.id().equals(payload.orientation()),
                    arc, () -> orientation(orientation.id())).tooltip(tr(KEY + "orientation_note"));
        }

        panel.section(tr(KEY + "range"), tr(KEY + "info_range"));
        for (int blocks : NavDisplayData.RANGES) {
            panel.choice(tr(KEY + "blocks", blocks), "", blocks == payload.range(), true, () -> range(blocks));
        }

        panel.section(tr(KEY + "terrain"), tr(KEY + "info_terrain"));
        var source = payload.terrainSource();
        String sourceId = source.name().toLowerCase(Locale.ROOT);
        panel.row(tr(KEY + "terrain_source"), tr(KEY + "terrain_source." + sourceId),
                source == com.radaeli.aeronauticsflybyinstruments.panel.NavDisplayFeed.TerrainSource.NONE
                        ? palette.mutedText() : palette.success(), null);
        boolean available = source != com.radaeli.aeronauticsflybyinstruments.panel.NavDisplayFeed.TerrainSource.NONE;
        panel.choice(tr(KEY + "terrain.on"), "", payload.terrainOn(), available || payload.terrainOn(),
                () -> terrain(true)).tooltip(tr(KEY + (available ? "terrain.on_note" : "terrain.needs_scanner")));
        panel.choice(tr(KEY + "terrain.off"), "", !payload.terrainOn(), true, () -> terrain(false));

        panel.section(tr(KEY + "cdi"), tr(KEY + "info_cdi"));
        for (int blocks : NavDisplayData.CDI_SCALES) {
            panel.choice(tr(KEY + "per_dot", blocks), "", blocks == payload.cdiScale(), true, () -> cdiScale(blocks));
        }

        panel.section(tr(KEY + "fms_link"), tr(KEY + "info_fms_link"));
        panel.choice(tr(KEY + "fms_auto"), "", payload.fmsLink().isEmpty(), true, () -> fms(Optional.empty()))
                .tooltip(tr(KEY + "fms_auto_note"));
        for (var choice : payload.choices()) {
            panel.choice(fmsLabel(choice), "", payload.fmsLink().filter(choice.id()::equals).isPresent(), true,
                    () -> fms(Optional.of(choice.id())));
        }

        panel.section(tr(KEY + "display"), tr(KEY + "info_display"));
        for (String mode : DISPLAY_MODES) {
            panel.choice(tr(KEY + "display." + mode), "", mode.equals(payload.displayMode()), true,
                    () -> displayMode(mode)).tooltip(tr(KEY + "display." + mode + "_note"));
        }
        return panel;
    }

    /** "FMS 12, 64, -30 (1,0)", plus the selected waypoint when it has one. */
    static String fmsLabel(NavDisplayScreenPayload.Choice choice) {
        String where = tr(KEY + "fms_at", choice.table().getX(), choice.table().getY(), choice.table().getZ());
        return choice.waypoint().isEmpty() ? where : where + " · " + choice.waypoint();
    }

    private static int linkColor(String link, boolean required) {
        var palette = HudPanel.palette();
        return switch (link) {
            case "ok" -> palette.success();
            case "none" -> required ? palette.error() : palette.mutedText();
            case "no_network" -> palette.error();
            default -> palette.warning();
        };
    }

    private static int fmsColor(String state) {
        var palette = HudPanel.palette();
        return switch (state) {
            case "ok" -> palette.success();
            case "missing" -> palette.error();
            default -> palette.mutedText();
        };
    }

    static String degrees(double value) {
        return Double.isNaN(value) ? "---" : String.format(Locale.ROOT, "%03.0f°", value);
    }

    static String blocks(double value) {
        return Double.isNaN(value) ? "---" : tr(KEY + "blocks", String.format(Locale.ROOT, "%.0f", value));
    }

    static String speed(double value) {
        return Double.isNaN(value) ? "---" : tr(KEY + "speed_value", String.format(Locale.ROOT, "%.1f", value));
    }

    /** {@code m:ss}, or dashes when the time is unknown. */
    static String eta(double seconds) {
        if (Double.isNaN(seconds) || seconds < 0) return "---";
        long total = Math.round(seconds);
        return String.format(Locale.ROOT, "%d:%02d", total / 60, total % 60);
    }

    /** Blocks left (L) or right (R) of the course line; dashes without a captured course. */
    static String crossTrack(double value) {
        if (Double.isNaN(value)) return "---";
        long blocks = Math.round(Math.abs(value));
        return blocks == 0 ? "0" : tr(KEY + (value < 0 ? "left" : "right"), blocks);
    }
}
