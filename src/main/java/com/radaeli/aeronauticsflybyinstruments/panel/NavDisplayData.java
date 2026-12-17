package com.radaeli.aeronauticsflybyinstruments.panel;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * What the player set on one Navigation Display module: the page ({@link Mode#ROSE} HSI or {@link Mode#ARC} map),
 * the orientation of the map, its range, the sensitivity of the course deviation bar, which FMS it follows, the
 * display palette and whether the map shows the terrain (TAWS). Every setting has a safe default, so a save from before a setting existed (or a corrupt value)
 * reads as the default.
 */
public final class NavDisplayData {
    /** The page on the screen. Declaration order is the wire order: never reorder. */
    public enum Mode {
        ROSE, ARC;

        public String id() { return name().toLowerCase(Locale.ROOT); }

        public Mode toggled() { return this == ROSE ? ARC : ROSE; }

        public static Optional<Mode> byId(String id) {
            for (Mode mode : values()) if (mode.id().equals(id)) return Optional.of(mode);
            return Optional.empty();
        }
    }

    /** What points up on the map. {@code NORTH_UP} only applies to {@link Mode#ARC}. */
    public enum Orientation {
        HEADING_UP, NORTH_UP;

        public String id() { return name().toLowerCase(Locale.ROOT); }

        public static Optional<Orientation> byId(String id) {
            for (Orientation orientation : values()) if (orientation.id().equals(id)) return Optional.of(orientation);
            return Optional.empty();
        }
    }

    /** Distances (blocks from the aircraft to the outer ring) the map can show, in cycling order. */
    public static final List<Integer> RANGES = List.of(125, 250, 500, 1000, 2000);
    /** The closest range: where the terrain pop-up takes the map, and where the loaded terrain fills it. */
    public static final int TERRAIN_POP_UP_RANGE = 125;
    public static final int DEFAULT_RANGE = 500;
    /** Blocks of cross-track deviation per dot of the course deviation bar (five dots each side). */
    public static final List<Integer> CDI_SCALES = List.of(10, 25, 50);
    public static final int DEFAULT_CDI_SCALE = 25;

    private Mode mode = Mode.ROSE;
    private Orientation orientation = Orientation.HEADING_UP;
    private int range = DEFAULT_RANGE;
    private int cdiScale = DEFAULT_CDI_SCALE;
    private UUID fmsLink;
    private AttitudeIndicatorData.DisplayMode displayMode = AttitudeIndicatorData.DisplayMode.AUTO;
    private boolean terrain;

    public NavDisplayData() {}

    /** Whether the map shows the terrain (TAWS); it needs a Terrain Scanner on the network to draw anything. */
    public boolean terrain() { return terrain; }

    public void setTerrain(boolean value) { terrain = value; }

    public Mode mode() { return mode; }

    public void setMode(Mode value) { mode = value == null ? Mode.ROSE : value; }

    public Orientation orientation() { return orientation; }

    public void setOrientation(Orientation value) { orientation = value == null ? Orientation.HEADING_UP : value; }

    /** North at the top: only the map can; the rose always turns with the heading. */
    public boolean northUp() { return mode == Mode.ARC && orientation == Orientation.NORTH_UP; }

    public int range() { return range; }

    /** Sets a range; a value that is not one of {@link #RANGES} is ignored. Returns whether it was accepted. */
    public boolean setRange(int blocks) {
        if (!RANGES.contains(blocks)) return false;
        range = blocks;
        return true;
    }

    /** The next range of {@link #RANGES}, wrapping after the last. */
    public void cycleRange() {
        range = RANGES.get((RANGES.indexOf(range) + 1) % RANGES.size());
    }

    public int cdiScale() { return cdiScale; }

    /** Sets the blocks per dot; a value that is not one of {@link #CDI_SCALES} is ignored. Returns whether it was accepted. */
    public boolean setCdiScale(int blocksPerDot) {
        if (!CDI_SCALES.contains(blocksPerDot)) return false;
        cdiScale = blocksPerDot;
        return true;
    }

    /** Identity ({@code FmsModuleData#id}) of the FMS this display follows, or null to take the first one found. */
    public Optional<UUID> fmsLink() { return Optional.ofNullable(fmsLink); }

    public void setFmsLink(UUID id) { fmsLink = id; }

    public AttitudeIndicatorData.DisplayMode displayMode() { return displayMode; }

    public void setDisplayMode(AttitudeIndicatorData.DisplayMode value) {
        displayMode = value == null ? AttitudeIndicatorData.DisplayMode.AUTO : value;
    }

    public NavDisplayData copy() {
        NavDisplayData copy = new NavDisplayData();
        copy.mode = mode;
        copy.orientation = orientation;
        copy.range = range;
        copy.cdiScale = cdiScale;
        copy.fmsLink = fmsLink;
        copy.displayMode = displayMode;
        copy.terrain = terrain;
        return copy;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Mode", mode.id());
        tag.putString("Orientation", orientation.id());
        tag.putInt("Range", range);
        tag.putInt("CdiScale", cdiScale);
        if (fmsLink != null) tag.putUUID("FmsLink", fmsLink);
        tag.putString("DisplayMode", displayMode.id());
        tag.putBoolean("Terrain", terrain);
        return tag;
    }

    /** A missing, unknown or out-of-set value reads as that setting's default. */
    public static NavDisplayData load(CompoundTag tag) {
        NavDisplayData data = new NavDisplayData();
        if (tag.contains("Mode", Tag.TAG_STRING)) data.setMode(Mode.byId(tag.getString("Mode")).orElse(Mode.ROSE));
        if (tag.contains("Orientation", Tag.TAG_STRING)) {
            data.setOrientation(Orientation.byId(tag.getString("Orientation")).orElse(Orientation.HEADING_UP));
        }
        if (tag.contains("Range", Tag.TAG_INT)) data.setRange(tag.getInt("Range"));
        if (tag.contains("CdiScale", Tag.TAG_INT)) data.setCdiScale(tag.getInt("CdiScale"));
        if (tag.hasUUID("FmsLink")) data.fmsLink = tag.getUUID("FmsLink");
        if (tag.contains("DisplayMode", Tag.TAG_STRING)) {
            data.setDisplayMode(AttitudeIndicatorData.DisplayMode.byId(tag.getString("DisplayMode"))
                    .orElse(AttitudeIndicatorData.DisplayMode.AUTO));
        }
        data.terrain = tag.getBoolean("Terrain");
        return data;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof NavDisplayData data && mode == data.mode && orientation == data.orientation
                && range == data.range && cdiScale == data.cdiScale && Objects.equals(fmsLink, data.fmsLink)
                && displayMode == data.displayMode && terrain == data.terrain;
    }

    @Override
    public int hashCode() { return Objects.hash(mode, orientation, range, cdiScale, fmsLink, displayMode, terrain); }
}
