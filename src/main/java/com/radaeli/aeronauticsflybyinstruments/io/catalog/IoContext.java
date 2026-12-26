package com.radaeli.aeronauticsflybyinstruments.io.catalog;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** The block a port reads: its position, state and block entity, and the face of it the port is on. */
public record IoContext(Level level, BlockPos pos, BlockState state, @Nullable BlockEntity entity, Direction face) {
    /** Where the port itself is. */
    public BlockPos portPos() {
        return pos.relative(face);
    }
}
