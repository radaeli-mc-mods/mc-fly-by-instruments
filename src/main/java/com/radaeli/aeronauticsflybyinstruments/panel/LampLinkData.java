package com.radaeli.aeronauticsflybyinstruments.panel;

import com.radaeli.aeronauticsflybyinstruments.sensor.SensorOutputConfig;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

import java.util.Objects;

/** Persistent Redstone Link receiver settings for one Lamp Module. */
public final class LampLinkData {
    private SensorOutputConfig.FrequencyPair frequencies;
    private int minPower;
    private LampIndication.Color color;

    public LampLinkData() {
        this(new SensorOutputConfig.FrequencyPair(ItemStack.EMPTY, ItemStack.EMPTY), 1, LampIndication.Color.AMBER);
    }

    public LampLinkData(SensorOutputConfig.FrequencyPair frequencies, int minPower, LampIndication.Color color) {
        this.frequencies = frequencies == null
                ? new SensorOutputConfig.FrequencyPair(ItemStack.EMPTY, ItemStack.EMPTY) : frequencies;
        this.minPower = Math.clamp(minPower, 1, 15);
        this.color = color == null ? LampIndication.Color.AMBER : color;
    }

    public SensorOutputConfig.FrequencyPair frequencies() { return frequencies; }
    public int minPower() { return minPower; }
    public LampIndication.Color color() { return color; }

    public void setFrequencies(SensorOutputConfig.FrequencyPair pair) {
        this.frequencies = pair == null ? new SensorOutputConfig.FrequencyPair(ItemStack.EMPTY, ItemStack.EMPTY) : pair;
    }

    public void setMinPower(int minPower) { this.minPower = Math.clamp(minPower, 1, 15); }
    public void setColor(LampIndication.Color color) {
        this.color = color == null ? LampIndication.Color.AMBER : color;
    }

    public LampLinkData copy() {
        return new LampLinkData(new SensorOutputConfig.FrequencyPair(frequencies.first(), frequencies.second()),
                minPower, color);
    }

    public CompoundTag save(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        if (!frequencies.first().isEmpty()) tag.put("FrequencyA", frequencies.first().save(registries));
        if (!frequencies.second().isEmpty()) tag.put("FrequencyB", frequencies.second().save(registries));
        tag.putInt("MinPower", minPower);
        tag.putString("Color", color.name());
        return tag;
    }

    public static LampLinkData load(CompoundTag tag, HolderLookup.Provider registries) {
        ItemStack first = readStack(tag, "FrequencyA", registries);
        ItemStack second = readStack(tag, "FrequencyB", registries);
        int minPower = tag.contains("MinPower", Tag.TAG_INT) ? tag.getInt("MinPower") : 1;
        LampIndication.Color color = LampIndication.Color.AMBER;
        if (tag.contains("Color", Tag.TAG_STRING)) {
            try { color = LampIndication.Color.valueOf(tag.getString("Color")); }
            catch (IllegalArgumentException ignored) { color = LampIndication.Color.AMBER; }
        }
        return new LampLinkData(new SensorOutputConfig.FrequencyPair(first, second), minPower, color);
    }

    private static ItemStack readStack(CompoundTag tag, String key, HolderLookup.Provider registries) {
        if (!tag.contains(key, Tag.TAG_COMPOUND)) return ItemStack.EMPTY;
        return ItemStack.parse(registries, tag.getCompound(key)).orElse(ItemStack.EMPTY);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof LampLinkData data
                && minPower == data.minPower
                && color == data.color
                && frequencies.sameIdentity(data.frequencies);
    }

    @Override
    public int hashCode() {
        return Objects.hash(minPower, color);
    }
}
