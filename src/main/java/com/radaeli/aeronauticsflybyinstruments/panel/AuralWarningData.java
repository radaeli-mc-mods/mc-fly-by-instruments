package com.radaeli.aeronauticsflybyinstruments.panel;

import com.radaeli.aeronauticsflybyinstruments.sound.Callout;
import com.radaeli.aeronauticsflybyinstruments.sound.CalloutSettings;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

import java.util.Set;
import java.util.TreeSet;

/**
 * What the player set on one Aural Warning Module: volume and range (as the Buzzer, but with the range chosen apart),
 * the altitude marks it calls, the minimums (typed in, from Lua, or followed from a Dial Knob set to Minimums on the
 * same panel) and the alert groups it speaks. Every setting missing from a save keeps its default.
 */
public final class AuralWarningData {
    public static final int MIN_RANGE = 8;
    public static final int MAX_RANGE = 64;
    public static final int DEFAULT_RANGE = 24;
    public static final int RANGE_STEP = 4;
    public static final int VOLUME_STEP = 10;
    /** Highest minimums a player may set, in blocks above ground (the Radar Altimeter reads up to 128). */
    public static final int MAX_MINIMUMS = 100;
    public static final int MINIMUMS_STEP = 5;
    /** Blocks per position of a Dial Knob set to Minimums (its 16 positions cover 0 to 75 blocks). */
    public static final int DIAL_BLOCKS_PER_STEP = 5;

    private int volume = 100;
    private int range = DEFAULT_RANGE;
    private final TreeSet<Integer> marks = new TreeSet<>(CalloutSettings.DEFAULT_MARKS);
    private int minimums;
    private boolean minimumsFromDial;
    private boolean gpws = true;
    private boolean bankAngle = true;
    private boolean systemsChime = true;

    public int volume() { return volume; }
    public int range() { return range; }
    public Set<Integer> marks() { return Set.copyOf(marks); }
    public boolean mark(int mark) { return marks.contains(mark); }
    public int minimums() { return minimums; }
    public boolean minimumsFromDial() { return minimumsFromDial; }
    public boolean gpws() { return gpws; }
    public boolean bankAngle() { return bankAngle; }
    public boolean systemsChime() { return systemsChime; }

    public void setVolume(int value) { volume = Math.clamp(value, 0, 100); }
    public void setRange(int value) { range = Math.clamp(value, MIN_RANGE, MAX_RANGE); }
    public void setMinimums(int value) { minimums = Math.clamp(value, 0, MAX_MINIMUMS); }
    public void setMinimumsFromDial(boolean value) { minimumsFromDial = value; }
    public void setGpws(boolean value) { gpws = value; }
    public void setBankAngle(boolean value) { bankAngle = value; }
    public void setSystemsChime(boolean value) { systemsChime = value; }

    /** Turns one mark of {@link Callout#ALTITUDE_MARKS} on or off; false for any other height. */
    public boolean setMark(int mark, boolean enabled) {
        if (!Callout.ALTITUDE_MARKS.contains(mark)) return false;
        if (enabled) marks.add(mark); else marks.remove(mark);
        return true;
    }

    /** Height of a Minimums dial position. */
    public static int dialMinimums(int dialValue) {
        return Math.max(0, dialValue) * DIAL_BLOCKS_PER_STEP;
    }

    /** What the engine needs from this module, with the minimums already resolved (dial or typed). */
    public CalloutSettings settings(int effectiveMinimums) {
        return new CalloutSettings(marks, effectiveMinimums, gpws, bankAngle, systemsChime);
    }

    public AuralWarningData copy() {
        AuralWarningData copy = new AuralWarningData();
        copy.volume = volume;
        copy.range = range;
        copy.marks.clear();
        copy.marks.addAll(marks);
        copy.minimums = minimums;
        copy.minimumsFromDial = minimumsFromDial;
        copy.gpws = gpws;
        copy.bankAngle = bankAngle;
        copy.systemsChime = systemsChime;
        return copy;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Volume", volume);
        tag.putInt("Range", range);
        tag.putIntArray("Marks", marks.stream().mapToInt(Integer::intValue).toArray());
        tag.putInt("Minimums", minimums);
        tag.putBoolean("MinimumsDial", minimumsFromDial);
        tag.putBoolean("Gpws", gpws);
        tag.putBoolean("BankAngle", bankAngle);
        tag.putBoolean("SystemsChime", systemsChime);
        return tag;
    }

    /** Missing or out-of-range values read as their defaults (older saves had no Aural Warning Module at all). */
    public static AuralWarningData load(CompoundTag tag) {
        AuralWarningData data = new AuralWarningData();
        if (tag.contains("Volume", Tag.TAG_INT)) data.setVolume(tag.getInt("Volume"));
        if (tag.contains("Range", Tag.TAG_INT)) data.setRange(tag.getInt("Range"));
        if (tag.contains("Marks", Tag.TAG_INT_ARRAY)) {
            data.marks.clear();
            for (int mark : tag.getIntArray("Marks")) data.setMark(mark, true);
        }
        if (tag.contains("Minimums", Tag.TAG_INT)) data.setMinimums(tag.getInt("Minimums"));
        if (tag.contains("MinimumsDial", Tag.TAG_BYTE)) data.minimumsFromDial = tag.getBoolean("MinimumsDial");
        if (tag.contains("Gpws", Tag.TAG_BYTE)) data.gpws = tag.getBoolean("Gpws");
        if (tag.contains("BankAngle", Tag.TAG_BYTE)) data.bankAngle = tag.getBoolean("BankAngle");
        if (tag.contains("SystemsChime", Tag.TAG_BYTE)) data.systemsChime = tag.getBoolean("SystemsChime");
        return data;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof AuralWarningData data && volume == data.volume && range == data.range
                && marks.equals(data.marks) && minimums == data.minimums
                && minimumsFromDial == data.minimumsFromDial && gpws == data.gpws && bankAngle == data.bankAngle
                && systemsChime == data.systemsChime;
    }

    @Override
    public int hashCode() {
        return java.util.Objects.hash(volume, range, marks, minimums, minimumsFromDial, gpws, bankAngle,
                systemsChime);
    }
}
