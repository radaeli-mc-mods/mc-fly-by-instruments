package com.radaeli.aeronauticsflybyinstruments.io.catalog;

import net.minecraft.world.level.block.entity.SculkSensorBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;

import java.util.Collections;

/**
 * What a blockstate shows on any block (vanilla or not): powered, open, lit and the like, and the levels of vanilla's
 * containers, hives, anchors, note blocks and sensors.
 */
final class VanillaReaders {
    private VanillaReaders() {
    }

    static void read(IoContext context, IoSink sink) {
        BlockState state = context.state();
        flag(state, sink, BlockStateProperties.POWERED, "powered");
        flag(state, sink, BlockStateProperties.OPEN, "open");
        flag(state, sink, BlockStateProperties.EXTENDED, "extended");
        flag(state, sink, BlockStateProperties.LIT, "lit");
        flag(state, sink, BlockStateProperties.INVERTED, "inverted");
        flag(state, sink, BlockStateProperties.ENABLED, "enabled");
        flag(state, sink, BlockStateProperties.LOCKED, "locked");
        flag(state, sink, BlockStateProperties.HAS_RECORD, "playing");
        number(state, sink, BlockStateProperties.DELAY, "delay");
        number(state, sink, BlockStateProperties.LEVEL_COMPOSTER, "level");
        number(state, sink, BlockStateProperties.LEVEL_CAULDRON, "level");
        number(state, sink, BlockStateProperties.LEVEL_HONEY, "honey");
        number(state, sink, BlockStateProperties.RESPAWN_ANCHOR_CHARGES, "charges");
        number(state, sink, BlockStateProperties.NOTE, "note");
        number(state, sink, BlockStateProperties.POWER, "power");
        text(state, sink, BlockStateProperties.MODE_COMPARATOR, "mode");
        text(state, sink, BlockStateProperties.SCULK_SENSOR_PHASE, "phase");
        if (context.entity() instanceof SculkSensorBlockEntity sensor) {
            sink.number("frequency", "", sensor::getLastVibrationFrequency);
        }
    }

    private static void flag(BlockState state, IoSink sink, BooleanProperty property, String channel) {
        if (state.hasProperty(property)) sink.flag(channel, () -> state.getValue(property));
    }

    private static void number(BlockState state, IoSink sink, IntegerProperty property, String channel) {
        if (!state.hasProperty(property)) return;
        var values = property.getPossibleValues();
        sink.number(channel, "", new ValueRange(Collections.min(values), Collections.max(values)), () -> state.getValue(property));
    }

    private static <T extends Comparable<T>> void text(BlockState state, IoSink sink, Property<T> property, String channel) {
        if (!state.hasProperty(property)) return;
        var options = property.getPossibleValues().stream().map(property::getName).toList();
        sink.option(channel, options, () -> property.getName(state.getValue(property)));
    }
}
