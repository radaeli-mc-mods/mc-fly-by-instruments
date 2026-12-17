package com.radaeli.aeronauticsflybyinstruments.systems;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Player settings of one System Probe.
 *
 * <ul>
 *   <li>{@code label}: the name the alert, lamps, gauges, Display Links and Lua use ("Fuel L", "APU Battery"). Blank
 *       means the default for what the probe reads: {@code Fuel} for a fluid, {@code Battery} for energy.</li>
 *   <li>{@code mode}: what to read when the block offers both a tank and an energy store; ITEMS reads the
 *       inventory instead.</li>
 *   <li>{@code filter}: up to {@value #MAX_FILTER} item types the ITEMS mode counts, as one fill level; empty counts
 *       every item.</li>
 *   <li>{@code cautionPercent} / {@code warningPercent}: fill levels, in percent. Normally the probe alerts as the
 *       level drops to them (caution above warning); {@code inverted} alerts as it rises to them instead (a waste
 *       or cargo tank getting full), so caution is then below warning.</li>
 * </ul>
 */
public record SystemProbeConfig(String label, Mode mode, int cautionPercent, int warningPercent, boolean inverted,
                                List<ResourceLocation> filter) {
    public static final int MAX_LABEL_LENGTH = 24;
    public static final String DEFAULT_FLUID_LABEL = "Fuel";
    public static final String DEFAULT_ENERGY_LABEL = "Battery";
    public static final String DEFAULT_ITEMS_LABEL = "Cargo";
    public static final int MAX_FILTER = 9;
    public static final SystemProbeConfig DEFAULT = new SystemProbeConfig("", Mode.AUTO, 20, 5, false, List.of());

    public enum Mode {
        AUTO, FLUID, ENERGY, ITEMS;

        public String id() { return name().toLowerCase(Locale.ROOT); }

        public static Mode byId(String id) {
            for (Mode mode : values()) if (mode.id().equalsIgnoreCase(id == null ? "" : id)) return mode;
            return AUTO;
        }
    }

    public SystemProbeConfig {
        label = sanitizeLabel(label);
        mode = Objects.requireNonNullElse(mode, Mode.AUTO);
        filter = normalizeFilter(filter);
    }

    public SystemProbeConfig(String label, Mode mode, int cautionPercent, int warningPercent, boolean inverted) {
        this(label, mode, cautionPercent, warningPercent, inverted, List.of());
    }

    /** No repeats, no more than {@link #MAX_FILTER}, in the order given. */
    public static List<ResourceLocation> normalizeFilter(List<ResourceLocation> items) {
        if (items == null) return List.of();
        List<ResourceLocation> result = new ArrayList<>();
        for (ResourceLocation item : items) {
            if (item != null && !result.contains(item) && result.size() < MAX_FILTER) result.add(item);
        }
        return List.copyOf(result);
    }

    public boolean filtered() { return !filter.isEmpty(); }

    /** Trimmed, control characters and the channel separator removed, at most {@link #MAX_LABEL_LENGTH}. */
    public static String sanitizeLabel(String label) {
        if (label == null) return "";
        StringBuilder clean = new StringBuilder();
        for (char character : label.toCharArray()) {
            if (character >= ' ' && character != 127 && character != ';' && character != '§') clean.append(character);
        }
        String result = clean.toString().trim().replaceAll(" {2,}", " ");
        return result.length() > MAX_LABEL_LENGTH ? result.substring(0, MAX_LABEL_LENGTH).trim() : result;
    }

    /** Thresholds in range and in the right order for the direction the probe alerts in. */
    public boolean valid() {
        if (cautionPercent < 0 || cautionPercent > 100 || warningPercent < 0 || warningPercent > 100) return false;
        return inverted ? cautionPercent < warningPercent : warningPercent < cautionPercent;
    }

    /** The label shown and published: the player's, or the default for what is read. */
    public String effectiveLabel(SystemProbeReading.Kind kind) {
        if (!label.isBlank()) return label;
        if (kind == SystemProbeReading.Kind.ITEMS || kind == SystemProbeReading.Kind.NONE && mode == Mode.ITEMS) {
            return DEFAULT_ITEMS_LABEL;
        }
        return kind == SystemProbeReading.Kind.ENERGY ? DEFAULT_ENERGY_LABEL : DEFAULT_FLUID_LABEL;
    }

    public SystemProbeConfig withLabel(String value) {
        return new SystemProbeConfig(value, mode, cautionPercent, warningPercent, inverted, filter);
    }

    public SystemProbeConfig withMode(Mode value) {
        return new SystemProbeConfig(label, value, cautionPercent, warningPercent, inverted, filter);
    }

    public SystemProbeConfig withThresholds(int caution, int warning) {
        return new SystemProbeConfig(label, mode, caution, warning, inverted, filter);
    }

    public SystemProbeConfig withFilter(List<ResourceLocation> value) {
        return new SystemProbeConfig(label, mode, cautionPercent, warningPercent, inverted, value);
    }

    /** Flips the alert direction, mirroring the thresholds (20 / 5 low becomes 80 / 95 high). */
    public SystemProbeConfig withInverted(boolean value) {
        if (value == inverted) return this;
        return new SystemProbeConfig(label, mode, 100 - cautionPercent, 100 - warningPercent, value, filter);
    }

    /**
     * Alert severity of a fill ratio (0..1): 3 warning, 2 caution, 0 none. A reading that is not a number (nothing to
     * read) never alerts: the probe reports that as its status instead.
     */
    public int severity(double ratio) {
        if (!Double.isFinite(ratio)) return 0;
        double percent = ratio * 100.0;
        if (inverted) {
            if (percent >= warningPercent) return 3;
            if (percent >= cautionPercent) return 2;
        } else {
            if (percent <= warningPercent) return 3;
            if (percent <= cautionPercent) return 2;
        }
        return 0;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Label", label);
        tag.putString("Mode", mode.id());
        tag.putInt("Caution", cautionPercent);
        tag.putInt("Warning", warningPercent);
        tag.putBoolean("Inverted", inverted);
        if (!filter.isEmpty()) {
            ListTag items = new ListTag();
            for (ResourceLocation item : filter) items.add(StringTag.valueOf(item.toString()));
            tag.put("Filter", items);
        }
        return tag;
    }

    private static List<ResourceLocation> loadFilter(CompoundTag tag) {
        List<ResourceLocation> result = new ArrayList<>();
        ListTag items = tag.getList("Filter", Tag.TAG_STRING);
        for (int index = 0; index < items.size(); index++) {
            ResourceLocation id = ResourceLocation.tryParse(items.getString(index));
            if (id != null) result.add(id);
        }
        return result;
    }

    /** Invalid or missing thresholds fall back to the defaults for the saved direction. */
    public static SystemProbeConfig load(CompoundTag tag) {
        if (tag == null) return DEFAULT;
        boolean inverted = tag.getBoolean("Inverted");
        int caution = tag.contains("Caution", Tag.TAG_INT) ? tag.getInt("Caution") : inverted ? 80 : 20;
        int warning = tag.contains("Warning", Tag.TAG_INT) ? tag.getInt("Warning") : inverted ? 95 : 5;
        SystemProbeConfig config = new SystemProbeConfig(tag.getString("Label"), Mode.byId(tag.getString("Mode")),
                caution, warning, inverted, loadFilter(tag));
        if (config.valid()) return config;
        return new SystemProbeConfig(config.label(), config.mode(), inverted ? 80 : 20, inverted ? 95 : 5, inverted,
                config.filter());
    }
}
