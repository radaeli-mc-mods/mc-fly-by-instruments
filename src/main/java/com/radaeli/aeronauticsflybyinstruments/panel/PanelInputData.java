package com.radaeli.aeronauticsflybyinstruments.panel;

import com.radaeli.aeronauticsflybyinstruments.avionics.AlertChannel;
import com.radaeli.aeronauticsflybyinstruments.sensor.SensorOutputConfig;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Persistent configuration and state for one 1x1 input module (switch, button, or dial). */
public final class PanelInputData {
    public static final String SWITCH = "switch";
    public static final String BUTTON = "button";
    public static final String DIAL = "dial";
    public static final String GPWS_TARGET_ALL = "all";

    public static final int MIN_PULSE_TICKS = 5;
    public static final int MAX_PULSE_TICKS = 40;
    public static final int MIN_DIAL_STEPS = 2;
    public static final int MAX_DIAL_STEPS = 15;
    /** Last position of the EICAS page dial: the six pages a screen may have. */
    public static final int EICAS_PAGE_STEPS = 5;

    public enum SwitchAction { REDSTONE_LINK, GPWS_INHIBIT, GPWS_LOW_ALTITUDE, LUA_INPUT }
    public enum ButtonAction { SILENCE_PANEL, GPWS_TEST, FMS_CYCLE, FMS_CLEAR, ND_MODE, ND_TERRAIN, EICAS_PAGE, REDSTONE_LINK_PULSE, LUA_INPUT }
    /**
     * {@code MINIMUMS} sets the minimums of the Aural Warning Modules on the panel that follow a dial;
     * {@code SELECTED_ALTITUDE} sets the altitude bug of the Altimeter Modules on the panel.
     */
    public enum DialAction { REDSTONE_LINK, GPWS_SENSITIVITY, LUA_INPUT, MINIMUMS, ND_RANGE, SELECTED_ALTITUDE, EICAS_PAGE }

    private SensorOutputConfig.FrequencyPair frequencies =
            new SensorOutputConfig.FrequencyPair(ItemStack.EMPTY, ItemStack.EMPTY);

    // Switch
    private SwitchAction switchAction = SwitchAction.REDSTONE_LINK;
    private boolean switchOn;
    private boolean inverted;
    private String gpwsTarget = GPWS_TARGET_ALL;

    // Button
    private ButtonAction buttonAction = ButtonAction.SILENCE_PANEL;
    private int pulseTicks = 10;

    // Dial
    private DialAction dialAction = DialAction.REDSTONE_LINK;
    private int dialSteps = 15;
    private int dialValue;

    public static boolean isInputType(String type) {
        return SWITCH.equals(type) || BUTTON.equals(type) || DIAL.equals(type);
    }

    public static List<String> validGpwsTargets() {
        List<String> targets = new ArrayList<>();
        targets.add(GPWS_TARGET_ALL);
        for (AlertChannel channel : AlertChannel.values()) {
            if (channel != AlertChannel.SENSOR_FAIL) targets.add(channel.id());
        }
        return List.copyOf(targets);
    }

    public SensorOutputConfig.FrequencyPair frequencies() { return frequencies; }
    public SwitchAction switchAction() { return switchAction; }
    public boolean switchOn() { return switchOn; }
    public boolean inverted() { return inverted; }
    public String gpwsTarget() { return gpwsTarget; }
    public ButtonAction buttonAction() { return buttonAction; }
    public int pulseTicks() { return pulseTicks; }
    public DialAction dialAction() { return dialAction; }
    public int dialSteps() { return dialSteps; }
    public int dialValue() { return dialValue; }

    public void setFrequencies(SensorOutputConfig.FrequencyPair pair) {
        this.frequencies = pair == null
                ? new SensorOutputConfig.FrequencyPair(ItemStack.EMPTY, ItemStack.EMPTY) : pair;
    }

    public void setSwitchAction(SwitchAction action) {
        this.switchAction = action == null ? SwitchAction.REDSTONE_LINK : action;
    }

    public void setSwitchOn(boolean switchOn) { this.switchOn = switchOn; }
    public void setInverted(boolean inverted) { this.inverted = inverted; }

    public void setGpwsTarget(String target) {
        this.gpwsTarget = validGpwsTargets().contains(target) ? target : GPWS_TARGET_ALL;
    }

    public void setButtonAction(ButtonAction action) {
        this.buttonAction = action == null ? ButtonAction.SILENCE_PANEL : action;
    }

    public void setPulseTicks(int ticks) {
        this.pulseTicks = Math.clamp(ticks, MIN_PULSE_TICKS, MAX_PULSE_TICKS);
    }

    public void setDialAction(DialAction action) {
        this.dialAction = action == null ? DialAction.REDSTONE_LINK : action;
        this.dialValue = Math.clamp(this.dialValue, 0, effectiveDialSteps());
    }

    public void setDialSteps(int steps) {
        this.dialSteps = Math.clamp(steps, MIN_DIAL_STEPS, MAX_DIAL_STEPS);
        this.dialValue = Math.clamp(this.dialValue, 0, effectiveDialSteps());
    }

    public void setDialValue(int value) {
        this.dialValue = Math.clamp(value, 0, effectiveDialSteps());
    }

    /**
     * Sensitivity mode fixes 3 discrete steps: 0=low, 1=normal, 2=high. Minimums mode fixes 16 (0 to 75 blocks, 5 per
     * click, see AuralWarningData). ND range fixes 4 positions, one per range of the Navigation Display
     * ({@link NavDisplayData#RANGES}). Selected altitude fixes {@link AltitudeModuleData#DIAL_STEPS} + 1 positions of
     * {@link AltitudeModuleData#DIAL_STEP} blocks. EICAS page fixes one position per page of the biggest layout.
     */
    public int effectiveDialSteps() {
        if (dialAction == DialAction.MINIMUMS) return MAX_DIAL_STEPS;
        if (dialAction == DialAction.ND_RANGE) return NavDisplayData.RANGES.size() - 1;
        if (dialAction == DialAction.SELECTED_ALTITUDE) return AltitudeModuleData.DIAL_STEPS;
        if (dialAction == DialAction.EICAS_PAGE) return EICAS_PAGE_STEPS;
        return dialAction == DialAction.GPWS_SENSITIVITY ? 2 : Math.clamp(dialSteps, MIN_DIAL_STEPS, MAX_DIAL_STEPS);
    }

    public boolean transmitsLink(String moduleType) {
        if (!frequencies.enabled()) return false;
        return switch (moduleType) {
            case SWITCH -> switchAction == SwitchAction.REDSTONE_LINK;
            case BUTTON -> buttonAction == ButtonAction.REDSTONE_LINK_PULSE;
            case DIAL -> dialAction == DialAction.REDSTONE_LINK;
            default -> false;
        };
    }

    public int transmittedPower(String moduleType, boolean buttonPressed) {
        return switch (moduleType) {
            case SWITCH -> switchAction == SwitchAction.REDSTONE_LINK && (switchOn ^ inverted) ? 15 : 0;
            case BUTTON -> buttonAction == ButtonAction.REDSTONE_LINK_PULSE && buttonPressed ? 15 : 0;
            case DIAL -> dialAction == DialAction.REDSTONE_LINK
                    ? Math.clamp((int) Math.round(dialValue * 15.0 / Math.max(1, effectiveDialSteps())), 0, 15)
                    : 0;
            default -> 0;
        };
    }

    public PanelInputData copy() {
        PanelInputData copy = new PanelInputData();
        copy.frequencies = new SensorOutputConfig.FrequencyPair(frequencies.first(), frequencies.second());
        copy.switchAction = switchAction;
        copy.switchOn = switchOn;
        copy.inverted = inverted;
        copy.gpwsTarget = gpwsTarget;
        copy.buttonAction = buttonAction;
        copy.pulseTicks = pulseTicks;
        copy.dialAction = dialAction;
        copy.dialSteps = dialSteps;
        copy.dialValue = dialValue;
        return copy;
    }

    public CompoundTag save(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        if (!frequencies.first().isEmpty()) tag.put("FrequencyA", frequencies.first().save(registries));
        if (!frequencies.second().isEmpty()) tag.put("FrequencyB", frequencies.second().save(registries));
        tag.putString("SwitchAction", switchAction.name());
        tag.putBoolean("SwitchOn", switchOn);
        tag.putBoolean("Inverted", inverted);
        tag.putString("GpwsTarget", gpwsTarget);
        tag.putString("ButtonAction", buttonAction.name());
        tag.putInt("PulseTicks", pulseTicks);
        tag.putString("DialAction", dialAction.name());
        tag.putInt("DialSteps", dialSteps);
        tag.putInt("DialValue", dialValue);
        return tag;
    }

    public static PanelInputData load(CompoundTag tag, HolderLookup.Provider registries) {
        PanelInputData data = new PanelInputData();
        ItemStack first = readStack(tag, "FrequencyA", registries);
        ItemStack second = readStack(tag, "FrequencyB", registries);
        data.setFrequencies(new SensorOutputConfig.FrequencyPair(first, second));
        if (tag.contains("SwitchAction", Tag.TAG_STRING)) {
            try { data.setSwitchAction(SwitchAction.valueOf(tag.getString("SwitchAction"))); }
            catch (IllegalArgumentException ignored) {}
        }
        data.setSwitchOn(tag.getBoolean("SwitchOn"));
        data.setInverted(tag.getBoolean("Inverted"));
        if (tag.contains("GpwsTarget", Tag.TAG_STRING)) data.setGpwsTarget(tag.getString("GpwsTarget"));
        if (tag.contains("ButtonAction", Tag.TAG_STRING)) {
            try { data.setButtonAction(ButtonAction.valueOf(tag.getString("ButtonAction"))); }
            catch (IllegalArgumentException ignored) {}
        }
        if (tag.contains("PulseTicks", Tag.TAG_INT)) data.setPulseTicks(tag.getInt("PulseTicks"));
        if (tag.contains("DialAction", Tag.TAG_STRING)) {
            try { data.setDialAction(DialAction.valueOf(tag.getString("DialAction"))); }
            catch (IllegalArgumentException ignored) {}
        }
        if (tag.contains("DialSteps", Tag.TAG_INT)) data.setDialSteps(tag.getInt("DialSteps"));
        if (tag.contains("DialValue", Tag.TAG_INT)) data.setDialValue(tag.getInt("DialValue"));
        return data;
    }

    private static ItemStack readStack(CompoundTag tag, String key, HolderLookup.Provider registries) {
        if (!tag.contains(key, Tag.TAG_COMPOUND)) return ItemStack.EMPTY;
        return ItemStack.parse(registries, tag.getCompound(key)).orElse(ItemStack.EMPTY);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof PanelInputData data
                && switchAction == data.switchAction
                && switchOn == data.switchOn
                && inverted == data.inverted
                && Objects.equals(gpwsTarget, data.gpwsTarget)
                && buttonAction == data.buttonAction
                && pulseTicks == data.pulseTicks
                && dialAction == data.dialAction
                && dialSteps == data.dialSteps
                && dialValue == data.dialValue
                && frequencies.sameIdentity(data.frequencies);
    }

    @Override
    public int hashCode() {
        return Objects.hash(switchAction, switchOn, inverted, gpwsTarget, buttonAction, pulseTicks,
                dialAction, dialSteps, dialValue);
    }
}
