package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.network.GaugeActionPayload;
import com.radaeli.aeronauticsflybyinstruments.network.GaugeScreenPayload;
import com.radaeli.aeronauticsflybyinstruments.network.SetModuleVariantPayload;
import com.radaeli.aeronauticsflybyinstruments.systems.GaugeModuleLogic;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Locale;
import java.util.function.Consumer;

/**
 * Gauge Module: what it shows now and which systems source it follows. Auto follows the first source on the network
 * (probes by name, then Stressometers, then Speedometers); a probe name follows every System Probe with that name.
 * Picks apply at once; the screen asks for a fresh state every half second.
 */
public final class GaugeScreen extends HudScreen implements ModuleVariantHost {
    static final String KEY = "gui.aeronautics_fly_by_instruments.gauge.";
    private static final int WIDTH = 220;
    private static final int REFRESH_TICKS = 10;

    private final Consumer<GaugeActionPayload> sender;
    /** Where a pick of the model picker goes; the tests swap it. */
    Consumer<SetModuleVariantPayload> variantSender = PacketDistributor::sendToServer;
    private GaugeScreenPayload payload;
    private int ticks;

    public GaugeScreen(GaugeScreenPayload payload) {
        this(payload, PacketDistributor::sendToServer);
    }

    GaugeScreen(GaugeScreenPayload payload, Consumer<GaugeActionPayload> sender) {
        super(Component.translatable(KEY + "title"));
        this.payload = payload;
        this.sender = sender;
    }

    public static void openOrUpdate(GaugeScreenPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof GaugeScreen open && open.same(payload)) open.accept(payload);
        else if (minecraft.screen instanceof ModuleVariantPickerScreen picker
                && picker.parentScreen() instanceof GaugeScreen open && open.same(payload)) open.accept(payload);
        else minecraft.setScreen(new GaugeScreen(payload));
    }

    boolean same(GaugeScreenPayload other) {
        return payload.position().equals(other.position()) && payload.column() == other.column()
                && payload.row() == other.row();
    }

    BlockPos position() { return payload.position(); }

    boolean hasModelButton() { return ModuleVariantHost.offered(moduleType()); }

    private void openVariantPicker() {
        if (minecraft != null) minecraft.setScreen(new ModuleVariantPickerScreen(this));
    }

    // --- ModuleVariantHost -----------------------------------------------------------------

    @Override public net.minecraft.client.gui.screens.Screen parentScreen() { return this; }
    @Override public String moduleType() { return "gauge"; }
    @Override public String moduleName() { return tr(KEY + "title"); }
    @Override public String variant() { return payload.variant(); }
    @Override public void chooseVariant(String variant) {
        ModuleVariantHost.send(variantSender, moduleType(), ModuleVariantHost.request(payload.position(),
                payload.column(), payload.row(), variant, payload.moduleToken()));
    }

    void accept(GaugeScreenPayload updated) { payload = updated; }

    @Override
    public void tick() {
        if (++ticks % REFRESH_TICKS == 0) send("refresh", "");
    }

    void send(String action, String source) {
        sender.accept(new GaugeActionPayload(payload.position(), payload.column(), payload.row(), action, source));
    }

    @Override
    protected HudPanel build() {
        var display = payload.display();
        HudPanel panel = new HudPanel(WIDTH).header(tr(KEY + "title"), reading(display));
        if (hasModelButton()) {
            panel.buttons(java.util.List.of(ModuleVariantHost.buttonLabel(payload.variant())),
                    java.util.List.of(this::openVariantPicker));
            panel.tooltip(tr(ModuleVariantPickerScreen.KEY + "button_tooltip"));
        }
        if (display.ok() && display.severity() >= 2) panel.accent(display.severity() >= 3
                ? HudPanel.palette().error() : HudPanel.palette().warning());
        panel.row(tr(KEY + "showing"), sourceName(display), color(display), null);
        panel.section(tr(KEY + "source"), tr(KEY + "info_source"));
        panel.choice(tr(KEY + "auto"), tr(KEY + "auto_note"), payload.source().isEmpty(), true,
                () -> send("source", GaugeModuleLogic.AUTO));
        if (payload.options().isEmpty()) panel.note(tr(KEY + "no_sources"));
        for (var option : payload.options()) {
            boolean selected = GaugeModuleLogic.sameKey(option.key(), payload.source());
            panel.choice(optionName(option), optionNote(option), selected, true,
                    () -> send("source", option.key()));
        }
        return panel;
    }

    static int color(GaugeModuleLogic.Display display) {
        var palette = HudPanel.palette();
        if (!display.ok()) return palette.mutedText();
        return display.severity() >= 3 ? palette.error() : display.severity() >= 2 ? palette.warning() : palette.text();
    }

    /** The reading as the gauge face would read: a percentage or the reason there is none. */
    static String reading(GaugeModuleLogic.Display display) {
        return display.ok() ? GaugeModuleLogic.percent(display) : tr(KEY + "status." + display.status());
    }

    static String sourceName(GaugeModuleLogic.Display display) {
        if (!display.label().isEmpty()) return display.label();
        return tr(KEY + "kind." + display.kind());
    }

    static String optionName(GaugeModuleLogic.Option option) {
        return option.label().isEmpty() ? tr(KEY + "kind." + option.kind()) : option.label();
    }

    static String optionNote(GaugeModuleLogic.Option option) {
        if (option.status().equals("missing")) return tr(KEY + "status.missing");
        if (!option.label().isEmpty()) return tr(KEY + "kind." + option.kind()).toLowerCase(Locale.ROOT);
        String position = option.key().substring(option.key().indexOf(':') + 1).replace(",", " ");
        return position;
    }
}
