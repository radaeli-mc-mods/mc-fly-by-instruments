package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.network.ConfigurePanelInputPayload;
import com.radaeli.aeronauticsflybyinstruments.network.PanelInputScreenPayload;
import com.radaeli.aeronauticsflybyinstruments.network.SetModuleVariantPayload;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelInputData;
import com.radaeli.aeronauticsflybyinstruments.sensor.SensorOutputConfig;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** Configuration screen for cockpit input modules (switch, button, dial). */
public final class PanelInputScreen extends HudScreen implements ModuleVariantHost {
    private static final String KEY = "gui.aeronautics_fly_by_instruments.panel_input.";
    private static final String PANEL_KEY = "gui.aeronautics_fly_by_instruments.panel.";
    private static final int WIDTH = 220;

    private final Consumer<ConfigurePanelInputPayload> sender;
    /** Where a pick of the model picker goes; the tests swap it. */
    Consumer<SetModuleVariantPayload> variantSender = PacketDistributor::sendToServer;
    private PanelInputScreenPayload payload;
    private PanelInputData data;

    public PanelInputScreen(PanelInputScreenPayload payload) {
        this(payload, PacketDistributor::sendToServer);
    }

    PanelInputScreen(PanelInputScreenPayload payload, Consumer<ConfigurePanelInputPayload> sender) {
        super(Component.translatable(KEY + "title"));
        this.sender = sender;
        accept(payload);
    }

    boolean isFor(PanelInputScreenPayload other) {
        // A module is the same module whichever table of a joined panel the screen was opened from.
        if (payload.ownerPos().equals(other.ownerPos())
                && payload.localColumn() == other.localColumn() && payload.localRow() == other.localRow()) {
            return true;
        }
        return payload.position().equals(other.position())
                && payload.column() == other.column()
                && payload.row() == other.row();
    }

    void accept(PanelInputScreenPayload updated) {
        this.payload = updated;
        this.data = updated.data().copy();
    }

    PanelInputData data() { return data.copy(); }

    void chooseSwitchAction(PanelInputData.SwitchAction action) {
        if (data.switchAction() == action) return;
        data.setSwitchAction(action);
        apply();
    }

    void toggleInverted() {
        data.setInverted(!data.inverted());
        apply();
    }

    void stepGpwsTarget(int delta) {
        List<String> targets = PanelInputData.validGpwsTargets();
        int idx = targets.indexOf(data.gpwsTarget());
        int next = idx < 0 ? 0 : Math.floorMod(idx + delta, targets.size());
        data.setGpwsTarget(targets.get(next));
        apply();
    }

    void chooseButtonAction(PanelInputData.ButtonAction action) {
        if (data.buttonAction() == action) return;
        data.setButtonAction(action);
        apply();
    }

    void stepPulseTicks(int delta) {
        int next = Math.clamp(data.pulseTicks() + delta, PanelInputData.MIN_PULSE_TICKS, PanelInputData.MAX_PULSE_TICKS);
        if (next == data.pulseTicks()) return;
        data.setPulseTicks(next);
        apply();
    }

    void chooseDialAction(PanelInputData.DialAction action) {
        if (data.dialAction() == action) return;
        data.setDialAction(action);
        apply();
    }

    void stepDialSteps(int delta) {
        int next = Math.clamp(data.dialSteps() + delta, PanelInputData.MIN_DIAL_STEPS, PanelInputData.MAX_DIAL_STEPS);
        if (next == data.dialSteps()) return;
        data.setDialSteps(next);
        apply();
    }

    private void apply() {
        sender.accept(new ConfigurePanelInputPayload(payload.position(), payload.column(), payload.row(),
                data, payload.interactionToken()));
    }

    @Override
    protected HudPanel build() {
        String title = tr(PANEL_KEY + "module." + payload.moduleType()) + " "
                + (payload.column() + 1) + ", " + (payload.row() + 1);
        HudPanel panel = new HudPanel(WIDTH).header(title, stateMeta());
        if (hasModelButton()) {
            panel.buttons(List.of(ModuleVariantHost.buttonLabel(payload.variant())), List.of(this::openVariantPicker));
            panel.tooltip(tr(ModuleVariantPickerScreen.KEY + "button_tooltip"));
        }
        switch (payload.moduleType()) {
            case PanelInputData.SWITCH -> buildSwitch(panel);
            case PanelInputData.BUTTON -> buildButton(panel);
            case PanelInputData.DIAL -> buildDial(panel);
            default -> { }
        }
        return panel;
    }

    private String stateMeta() {
        return switch (payload.moduleType()) {
            case PanelInputData.SWITCH -> tr(PANEL_KEY + (data.switchOn() ? "state_on" : "state_off"));
            case PanelInputData.BUTTON -> tr(PANEL_KEY + (payload.buttonPressed() ? "state_on" : "state_off"));
            case PanelInputData.DIAL -> data.dialValue() + " / " + data.effectiveDialSteps();
            default -> "";
        };
    }

    private void buildSwitch(HudPanel panel) {
        panel.section(tr(KEY + "mode"));
        for (var action : PanelInputData.SwitchAction.values()) {
            panel.choice(tr(KEY + "switch." + action.name().toLowerCase(Locale.ROOT)), "",
                    data.switchAction() == action, true, () -> chooseSwitchAction(action));
        }
        if (data.switchAction() == PanelInputData.SwitchAction.REDSTONE_LINK) {
            addLinkSection(panel);
            panel.stepper(tr(KEY + "inverted"), tr(KEY + "bool." + data.inverted()),
                    this::toggleInverted, this::toggleInverted);
        } else if (data.switchAction() == PanelInputData.SwitchAction.GPWS_INHIBIT) {
            panel.section(tr(KEY + "gpws_section"));
            panel.stepper(tr(KEY + "target"), gpwsTargetLabel(data.gpwsTarget()),
                    () -> stepGpwsTarget(-1), () -> stepGpwsTarget(1));
        } else if (data.switchAction() == PanelInputData.SwitchAction.GPWS_LOW_ALTITUDE) {
            panel.note(tr(KEY + "low_altitude_note"));
        } else {
            panel.note(tr(KEY + "lua_note"));
        }
    }

    private void buildButton(HudPanel panel) {
        panel.section(tr(KEY + "action"));
        for (var action : PanelInputData.ButtonAction.values()) {
            panel.choice(tr(KEY + "button." + action.name().toLowerCase(Locale.ROOT)), "",
                    data.buttonAction() == action, true, () -> chooseButtonAction(action));
        }
        if (data.buttonAction() == PanelInputData.ButtonAction.REDSTONE_LINK_PULSE) {
            addLinkSection(panel);
            panel.stepper(tr(KEY + "pulse"), tr(KEY + "ticks", data.pulseTicks()),
                    () -> stepPulseTicks(-5), () -> stepPulseTicks(5));
        } else if (data.buttonAction() == PanelInputData.ButtonAction.LUA_INPUT) {
            panel.note(tr(KEY + "lua_note"));
        } else if (data.buttonAction() == PanelInputData.ButtonAction.ND_MODE) {
            panel.note(tr(KEY + "nd_mode_note"));
        } else if (data.buttonAction() == PanelInputData.ButtonAction.ND_TERRAIN) {
            panel.note(tr(KEY + "nd_terrain_note"));
        } else if (data.buttonAction() == PanelInputData.ButtonAction.EICAS_PAGE) {
            panel.note(tr(KEY + "eicas_page_note"));
        }
    }

    private void buildDial(HudPanel panel) {
        panel.section(tr(KEY + "mode"));
        for (var action : PanelInputData.DialAction.values()) {
            panel.choice(tr(KEY + "dial." + action.name().toLowerCase(Locale.ROOT)), "",
                    data.dialAction() == action, true, () -> chooseDialAction(action));
        }
        if (data.dialAction() == PanelInputData.DialAction.REDSTONE_LINK) {
            addLinkSection(panel);
            panel.stepper(tr(KEY + "steps"), String.valueOf(data.dialSteps()),
                    () -> stepDialSteps(-1), () -> stepDialSteps(1));
        } else if (data.dialAction() == PanelInputData.DialAction.LUA_INPUT) {
            panel.section(tr(KEY + "dial_section"));
            panel.stepper(tr(KEY + "steps"), String.valueOf(data.dialSteps()),
                    () -> stepDialSteps(-1), () -> stepDialSteps(1));
            panel.note(tr(KEY + "lua_note"));
        } else if (data.dialAction() == PanelInputData.DialAction.MINIMUMS) {
            panel.section(tr(KEY + "dial_section"));
            panel.row(tr(KEY + "minimums"), tr(KEY + "minimums_positions"));
            panel.note(tr(KEY + "minimums_note"));
        } else if (data.dialAction() == PanelInputData.DialAction.ND_RANGE) {
            panel.section(tr(KEY + "dial_section"));
            panel.row(tr(KEY + "nd_range"), tr(KEY + "nd_range_positions"));
            panel.note(tr(KEY + "nd_range_note"));
        } else if (data.dialAction() == PanelInputData.DialAction.SELECTED_ALTITUDE) {
            panel.section(tr(KEY + "dial_section"));
            panel.row(tr(KEY + "selected_altitude"), tr(KEY + "selected_altitude_positions"));
            panel.note(tr(KEY + "selected_altitude_note"));
        } else if (data.dialAction() == PanelInputData.DialAction.EICAS_PAGE) {
            panel.section(tr(KEY + "dial_section"));
            panel.row(tr(KEY + "eicas_page"), tr(KEY + "eicas_page_positions"));
            panel.note(tr(KEY + "eicas_page_dial_note"));
        } else {
            panel.section(tr(KEY + "dial_section"));
            panel.row(tr(KEY + "sensitivity"), tr(KEY + "sensitivity_positions"));
        }
    }

    private void addLinkSection(HudPanel panel) {
        panel.section(tr(PANEL_KEY + "indication.redstone_link"));
        var pair = data.frequencies();
        panel.link(tr(SensorOutputConfigScreen.GUI + "link"), pair.first(), pair.second(), tr(linkStatusKey()),
                linkStatusColor(), tr(SensorOutputConfigScreen.GUI + "slot_tooltip"), this::setLinkFrequency);
        panel.tooltip(tr(KEY + "link_tooltip"));
    }

    boolean hasModelButton() {
        return ModuleVariantHost.offered(payload.moduleType());
    }

    private void openVariantPicker() {
        if (minecraft != null) minecraft.setScreen(new ModuleVariantPickerScreen(this));
    }

    private int linkStatusColor() {
        var palette = HudPanel.palette();
        String key = linkStatusKey();
        if (key.endsWith("status.link")) return palette.success();
        return key.endsWith("link_unset") ? palette.mutedText() : palette.warning();
    }

    private static String gpwsTargetLabel(String target) {
        if (PanelInputData.GPWS_TARGET_ALL.equals(target)) return tr(KEY + "target.all");
        return tr("gui.aeronautics_fly_by_instruments.avionics_computer.function." + target);
    }

    // --- ModuleVariantHost -----------------------------------------------------------------

    @Override public Screen parentScreen() { return this; }
    @Override public String moduleType() { return payload.moduleType(); }
    @Override public String moduleName() { return tr(PANEL_KEY + "module." + payload.moduleType()); }
    @Override public String variant() { return payload.variant(); }
    @Override public void chooseVariant(String variant) {
        ModuleVariantHost.send(variantSender, payload.moduleType(), ModuleVariantHost.request(payload.ownerPos(),
                payload.localColumn(), payload.localRow(), variant, payload.interactionToken()));
    }

    // --- Redstone Link ---------------------------------------------------------------------

    /** The player edited the module's frequency slots. */
    void setLinkFrequency(ItemStack first, ItemStack second) {
        var next = new SensorOutputConfig.FrequencyPair(first, second);
        if (next.sameIdentity(data.frequencies())) return;
        data.setFrequencies(next);
        apply();
    }

    private String linkStatusKey() {
        var pair = data.frequencies();
        if (pair.enabled()) return SensorOutputConfigScreen.GUI + "status.link";
        if (!pair.first().isEmpty() || !pair.second().isEmpty()) return SensorOutputConfigScreen.GUI + "status.incomplete";
        return PANEL_KEY + "link_unset";
    }
}
