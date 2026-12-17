package com.radaeli.aeronauticsflybyinstruments.panel;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

import java.util.Objects;

/**
 * What the player set on one Turn Coordinator: the standard rate (the turn rate at which the miniature aircraft meets
 * its L / R mark) and the display palette. Every setting has a safe default, so a save from before a setting existed
 * (or a corrupt value) reads as the default.
 */
public final class TurnCoordinatorData {
    private double standardRate = TurnCoordinatorMath.DEFAULT_STANDARD_RATE;
    private AttitudeIndicatorData.DisplayMode displayMode = AttitudeIndicatorData.DisplayMode.AUTO;

    /** Whether {@code rate} (degrees per second) is inside the range the module accepts. */
    public static boolean validStandardRate(double rate) {
        return Double.isFinite(rate) && rate >= TurnCoordinatorMath.MIN_STANDARD_RATE
                && rate <= TurnCoordinatorMath.MAX_STANDARD_RATE;
    }

    public double standardRate() { return standardRate; }

    /**
     * Sets the standard rate, snapped to its step; a rate out of range is ignored. Returns whether it was accepted
     * (a rate that snaps to the current value is accepted, so callers can tell a refusal from a no-op by comparing).
     */
    public boolean setStandardRate(double rate) {
        if (!validStandardRate(rate)) return false;
        standardRate = TurnCoordinatorMath.clampStandardRate(rate);
        return true;
    }

    public AttitudeIndicatorData.DisplayMode displayMode() { return displayMode; }

    public void setDisplayMode(AttitudeIndicatorData.DisplayMode value) {
        displayMode = value == null ? AttitudeIndicatorData.DisplayMode.AUTO : value;
    }

    public TurnCoordinatorData copy() {
        TurnCoordinatorData copy = new TurnCoordinatorData();
        copy.standardRate = standardRate;
        copy.displayMode = displayMode;
        return copy;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putDouble("StandardRate", standardRate);
        tag.putString("DisplayMode", displayMode.id());
        return tag;
    }

    /** A missing, unknown or out-of-range value reads as that setting's default. */
    public static TurnCoordinatorData load(CompoundTag tag) {
        TurnCoordinatorData data = new TurnCoordinatorData();
        if (tag.contains("StandardRate", Tag.TAG_ANY_NUMERIC)) data.setStandardRate(tag.getDouble("StandardRate"));
        if (tag.contains("DisplayMode", Tag.TAG_STRING)) {
            data.setDisplayMode(AttitudeIndicatorData.DisplayMode.byId(tag.getString("DisplayMode"))
                    .orElse(AttitudeIndicatorData.DisplayMode.AUTO));
        }
        return data;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof TurnCoordinatorData data && standardRate == data.standardRate
                && displayMode == data.displayMode;
    }

    @Override
    public int hashCode() {
        return Objects.hash(standardRate, displayMode);
    }
}
