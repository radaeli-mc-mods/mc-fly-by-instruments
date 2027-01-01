package com.radaeli.aeronauticsflybyinstruments.io.command;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Values that stand in for the redstone a block reads on its own, for blocks with no setting to change: the mixins of
 * the accumulator, the inductor, the directional gearshift and the wheel mount ask here. Server thread only.
 */
public final class DirectOverrides {
    /** Put on a block by its mixin, so that a command whose mixin did not apply is not offered. */
    public interface Target {
    }

    private static final Map<Level, Map<BlockPos, Map<String, Double>>> LEVELS = new WeakHashMap<>();

    private DirectOverrides() {
    }

    @Nullable
    public static Double get(@Nullable Level level, BlockPos pos, String id) {
        if (level == null || level.isClientSide || LEVELS.isEmpty()) return null;
        var blocks = LEVELS.get(level);
        var values = blocks == null ? null : blocks.get(pos);
        return values == null ? null : values.get(id);
    }

    static void set(Level level, BlockPos pos, String id, double value) {
        LEVELS.computeIfAbsent(level, ignored -> new HashMap<>())
                .computeIfAbsent(pos.immutable(), ignored -> new HashMap<>()).put(id, value);
    }

    static void clear(Level level, BlockPos pos, String id) {
        var blocks = LEVELS.get(level);
        var values = blocks == null ? null : blocks.get(pos);
        if (values == null) return;
        values.remove(id);
        if (values.isEmpty()) blocks.remove(pos);
        if (blocks.isEmpty()) LEVELS.remove(level);
    }
}
