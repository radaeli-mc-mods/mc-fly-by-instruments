package com.radaeli.aeronauticsflybyinstruments.io.device;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** A device in the world: its block entity where it stands. */
public record DeviceContext(Level level, BlockPos pos, BlockState state, BlockEntity entity) {
    /** Null while the chunk is not loaded or the block has no block entity. Never loads a chunk. */
    @Nullable
    public static DeviceContext at(Level level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) return null;
        BlockEntity entity = level.getBlockEntity(pos);
        return entity == null || entity.isRemoved() ? null : new DeviceContext(level, pos, entity.getBlockState(), entity);
    }

    public long now() {
        return level.getGameTime();
    }
}
