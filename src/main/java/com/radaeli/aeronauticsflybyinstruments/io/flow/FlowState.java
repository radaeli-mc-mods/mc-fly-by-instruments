package com.radaeli.aeronauticsflybyinstruments.io.flow;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** What a running flow remembers between ticks. Saved with the Manager, so a wait goes on after a reload. */
public final class FlowState {
    /** What one node remembers. */
    static final class Memory {
        final Map<String, Object> values = new HashMap<>();
        /** Not saved: what was averaged, by tick. */
        final Deque<double[]> samples = new ArrayDeque<>();
        /** Tick of the last change, for what works with elapsed time; not saved. */
        long at = -1;

        @Nullable
        Double number(String name) {
            return values.get(name) instanceof Double number ? number : null;
        }

        void put(String name, double value) {
            values.put(name, value);
        }
    }

    /** A step that goes on later. */
    static final class Wait {
        final String path;
        final String pin;
        int left;

        Wait(String path, String pin, int left) {
            this.path = path;
            this.pin = pin;
            this.left = left;
        }
    }

    /** A command the flow keeps giving. */
    static final class Held {
        final FlowDevice device;
        final String command;
        /** Node that gave it last. */
        String path;
        /** What to keep; null when only a pulse holds it. */
        @Nullable Object value;
        @Nullable Object pulse;
        int pulseLeft;
        String pulsePath = "";
        /** Ticks since its value stopped being known, or -1. */
        int unknown = -1;

        Held(FlowDevice device, String command, String path) {
            this.device = device;
            this.command = command;
            this.path = path;
        }

        /** The same, on a device that is somewhere else now. */
        Held on(FlowDevice moved) {
            var held = new Held(moved, command, path);
            held.value = value;
            held.pulse = pulse;
            held.pulseLeft = pulseLeft;
            held.pulsePath = pulsePath;
            held.unknown = unknown;
            return held;
        }

        @Nullable
        Object now() {
            return pulse != null ? pulse : value;
        }
    }

    final Map<String, Memory> nodes = new HashMap<>();
    final List<Wait> waits = new ArrayList<>();
    final Map<String, Held> held = new LinkedHashMap<>();

    Memory of(String path) {
        return nodes.computeIfAbsent(path, ignored -> new Memory());
    }

    static String key(FlowDevice device, String command) {
        BlockPos at = device.ref().offset();
        return device.ref().id() + "@" + at.getX() + "," + at.getY() + "," + at.getZ() + "/" + command;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        CompoundTag memories = new CompoundTag();
        nodes.forEach((path, memory) -> {
            if (memory.values.isEmpty()) return;
            CompoundTag one = new CompoundTag();
            memory.values.forEach((name, value) -> put(one, name, value));
            memories.put(path, one);
        });
        tag.put("Nodes", memories);
        ListTag waiting = new ListTag();
        for (Wait wait : waits) {
            CompoundTag one = new CompoundTag();
            one.putString("Node", wait.path);
            one.putString("Pin", wait.pin);
            one.putInt("Left", wait.left);
            waiting.add(one);
        }
        tag.put("Waits", waiting);
        ListTag commands = new ListTag();
        for (Held each : held.values()) {
            CompoundTag one = new CompoundTag();
            FlowDevice.CODEC.encodeStart(NbtOps.INSTANCE, each.device).result().ifPresent(device -> one.put("Device", device));
            one.putString("Command", each.command);
            one.putString("Node", each.path);
            if (each.value != null) put(one, "Value", each.value);
            if (each.pulse != null) {
                put(one, "Pulse", each.pulse);
                one.putInt("PulseLeft", each.pulseLeft);
                one.putString("PulseNode", each.pulsePath);
            }
            commands.add(one);
        }
        tag.put("Held", commands);
        return tag;
    }

    public static FlowState load(CompoundTag tag) {
        var state = new FlowState();
        CompoundTag memories = tag.getCompound("Nodes");
        for (String path : memories.getAllKeys()) {
            CompoundTag one = memories.getCompound(path);
            for (String name : one.getAllKeys()) {
                Object value = get(one, name);
                if (value != null) state.of(path).values.put(name, value);
            }
        }
        for (Tag each : tag.getList("Waits", Tag.TAG_COMPOUND)) {
            CompoundTag one = (CompoundTag) each;
            state.waits.add(new Wait(one.getString("Node"), one.getString("Pin"), one.getInt("Left")));
        }
        for (Tag each : tag.getList("Held", Tag.TAG_COMPOUND)) {
            CompoundTag one = (CompoundTag) each;
            FlowDevice.CODEC.parse(NbtOps.INSTANCE, one.get("Device")).result().ifPresent(device -> {
                var held = new Held(device, one.getString("Command"), one.getString("Node"));
                held.value = get(one, "Value");
                held.pulse = get(one, "Pulse");
                held.pulseLeft = one.getInt("PulseLeft");
                held.pulsePath = one.getString("PulseNode");
                state.held.put(key(device, held.command), held);
            });
        }
        return state;
    }

    public static void put(CompoundTag tag, String name, Object value) {
        if (value instanceof Double number) tag.putDouble(name, number);
        else if (value instanceof Boolean flag) tag.putBoolean(name, flag);
        else tag.putString(name, value.toString());
    }

    @Nullable
    public static Object get(CompoundTag tag, String name) {
        return switch (tag.getTagType(name)) {
            case Tag.TAG_DOUBLE -> (Object) tag.getDouble(name);
            case Tag.TAG_BYTE -> tag.getBoolean(name);
            case Tag.TAG_STRING -> tag.getString(name);
            default -> null;
        };
    }
}
