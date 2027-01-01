package com.radaeli.aeronauticsflybyinstruments.panel;

import com.radaeli.aeronauticsflybyinstruments.io.command.CommandOwner;
import com.radaeli.aeronauticsflybyinstruments.io.command.OutputArbiter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * What flows and autopilots show on the lamps and buzzers of one table, over what each was set to indicate. A command
 * lasts while it is renewed; then the module goes back to its own indication. Sent to the clients, never saved.
 */
public final class ModuleCommands {
    /** A lamp: on or off. */
    public static final String LIT = "lit";
    /** A lamp: {@code amber} or {@code red}. */
    public static final String COLOR = "color";
    /** A lamp: {@code solid}, {@code slow} or {@code fast}. */
    public static final String BLINK = "blink";
    /** A buzzer: on or off. */
    public static final String SOUND = "sound";
    /** A buzzer: {@code caution} or {@code warning}. */
    public static final String TONE = "tone";

    private record Key(int cell, String id) {
    }

    private static final class Held {
        private final OutputArbiter arbiter = new OutputArbiter();
        private Object value;
    }

    private final Map<Key, Held> held = new HashMap<>();
    private boolean changed;

    /** False when someone else has it and does not give way. */
    public boolean send(int cell, String id, Object value, CommandOwner who, long now) {
        Held output = held.computeIfAbsent(new Key(cell, id), ignored -> new Held());
        if (!output.arbiter.claim(who, value, now)) return false;
        set(output, value);
        return true;
    }

    public void release(int cell, String id, CommandOwner who, long now) {
        Key key = new Key(cell, id);
        Held output = held.get(key);
        if (output != null && output.arbiter.release(who)) letGo(key, output, now);
    }

    @Nullable
    public CommandOwner owner(int cell, String id) {
        Held output = held.get(new Key(cell, id));
        return output == null ? null : output.arbiter.owner();
    }

    /** What the module was told, or null while it follows its own indication. */
    @Nullable
    public Object value(int cell, String id) {
        Held output = held.get(new Key(cell, id));
        return output == null ? null : output.value;
    }

    /** Ends what is no longer renewed. */
    void tick(long now) {
        for (Key key : held.keySet().toArray(Key[]::new)) {
            Held output = held.get(key);
            if (output.arbiter.expire(now)) letGo(key, output, now);
        }
    }

    private void letGo(Key key, Held output, long now) {
        var next = output.arbiter.next(now);
        if (next != null && output.arbiter.claim(next.owner(), next.value(), now)) {
            set(output, next.value());
            return;
        }
        held.remove(key);
        changed = true;
    }

    private void set(Held output, Object value) {
        if (value.equals(output.value)) return;
        output.value = value;
        changed = true;
    }

    /** True once after something the clients show has changed. */
    boolean takeChanged() {
        boolean result = changed;
        changed = false;
        return result;
    }

    void clear(int cell) {
        held.keySet().removeIf(key -> key.cell() == cell);
    }

    void clear() {
        held.clear();
    }

    ListTag save() {
        ListTag list = new ListTag();
        held.forEach((key, output) -> {
            CompoundTag entry = new CompoundTag();
            entry.putInt("Cell", key.cell());
            entry.putString("Id", key.id());
            if (output.value instanceof Boolean flag) entry.putBoolean("On", flag);
            else entry.putString("Word", String.valueOf(output.value));
            list.add(entry);
        });
        return list;
    }

    /** On the client, which only shows them. */
    void load(ListTag list) {
        held.clear();
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            Held output = new Held();
            output.value = entry.contains("Word", Tag.TAG_STRING) ? entry.getString("Word") : (Object) entry.getBoolean("On");
            held.put(new Key(entry.getInt("Cell"), entry.getString("Id")), output);
        }
    }
}
