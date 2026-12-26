package com.radaeli.aeronauticsflybyinstruments.io;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

import java.util.Map;

/**
 * Where an I/O Port sits on one block, per state: the {@code io_mount} data map, generated from the block models by
 * {@code tools/io-mounts/generate.py}. A key names the properties that matter ("face=floor,facing=north", or empty),
 * its value has one entry per face in down, up, north, south, west, east order: "x" (not there), a depth in pixels,
 * or a depth and the direction of a 4 pixel shift ("4d").
 */
public record IoMountData(Map<String, String> states) {
    public static final Codec<IoMountData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(Codec.STRING, Codec.STRING).fieldOf("states").forGetter(IoMountData::states)
    ).apply(instance, IoMountData::new));

    /** The entry of {@code state} for {@code face}, or null when the table says nothing about that state. */
    public String entry(BlockState state, Direction face) {
        for (var row : states.entrySet()) {
            if (matches(state, row.getKey())) {
                String[] faces = row.getValue().split(" ");
                return faces.length == 6 ? faces[face.get3DDataValue()] : null;
            }
        }
        return null;
    }

    private static boolean matches(BlockState state, String key) {
        if (key.isEmpty()) return true;
        for (String part : key.split(",")) {
            int equals = part.indexOf('=');
            if (equals < 0) return false;
            Property<?> property = state.getBlock().getStateDefinition().getProperty(part.substring(0, equals));
            if (property == null || !valueName(state, property).equals(part.substring(equals + 1))) return false;
        }
        return true;
    }

    private static <T extends Comparable<T>> String valueName(BlockState state, Property<T> property) {
        return property.getName(state.getValue(property));
    }
}
