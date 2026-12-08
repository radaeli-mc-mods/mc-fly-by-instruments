package com.radaeli.aeronauticsflybyinstruments.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** A map of blocks for the structural rules of tables and holders: unset positions are air. Shared by block and network tests. */
public final class TableStructureWorld implements BlockGetter {
    public final Map<BlockPos, BlockState> blocks = new HashMap<>();
    public final Set<BlockPos> unloaded = new HashSet<>();

    public static BlockState table(Direction facing) {
        return ModBlocks.MODULAR_TABLE_BASE.get().defaultBlockState().setValue(ModularTableBaseBlock.FACING, facing);
    }

    public static BlockState holder(Direction facing) {
        return ModBlocks.TABLE_HOLDER.get().defaultBlockState().setValue(TableHolderBlock.FACING, facing);
    }

    public static BlockState stone() {
        return Blocks.STONE.defaultBlockState();
    }

    public TableStructureWorld set(BlockPos pos, BlockState state) {
        blocks.put(pos, state);
        return this;
    }

    public boolean loaded(BlockPos pos) {
        return !unloaded.contains(pos);
    }

    /** Whether the table at {@code pos} survives, as the block asks it. */
    public boolean survives(BlockPos pos) {
        return TableSupport.canSurvive(getBlockState(pos), pos, this, this::loaded);
    }

    /**
     * Removes tables that no longer survive until the structure is stable, like the chain of {@code updateShape} calls
     * a broken block starts: only the tables that watch the side that changed are asked. Returns what fell.
     */
    public List<BlockPos> settle(BlockPos changed) {
        var fallen = new java.util.ArrayList<BlockPos>();
        var queue = new java.util.ArrayDeque<BlockPos>();
        queue.add(changed);
        while (!queue.isEmpty()) {
            BlockPos source = queue.poll();
            for (Direction side : Direction.values()) {
                BlockPos pos = source.relative(side);
                BlockState state = getBlockState(pos);
                if (!(state.getBlock() instanceof ModularTableBaseBlock)) continue;
                // The table sees the changed block on the side facing the source.
                if (!TableSupport.watches(state.getValue(ModularTableBaseBlock.FACING), side.getOpposite())) continue;
                if (survives(pos)) continue;
                blocks.remove(pos);
                fallen.add(pos);
                queue.add(pos);
            }
        }
        return fallen;
    }

    @Nullable @Override public BlockEntity getBlockEntity(BlockPos pos) { return null; }
    @Override public BlockState getBlockState(BlockPos pos) { return blocks.getOrDefault(pos, Blocks.AIR.defaultBlockState()); }
    @Override public FluidState getFluidState(BlockPos pos) { return Fluids.EMPTY.defaultFluidState(); }
    @Override public int getHeight() { return 384; }
    @Override public int getMinBuildHeight() { return -64; }
}
