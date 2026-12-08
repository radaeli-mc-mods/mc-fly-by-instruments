package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.block.CopycatPart;
import com.radaeli.aeronauticsflybyinstruments.block.TableConnections;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import org.jetbrains.annotations.Nullable;

/**
 * The level as a material block of a Copycat Modular Table sees it, for the material's own model data (Create's
 * connected textures, glass that joins): the table itself and every joined table whose same part wears the same
 * material read as that material; everything else reads as air, so a casing top connects across a row of tables and
 * never into an unrelated casing block beside them. Same idea as Create's copycats and Aeroworks' copycat desk.
 */
record CopycatMaterialView(BlockAndTintGetter world, BlockPos pos, CopycatPart part, BlockState material, int mask)
        implements BlockAndTintGetter {

    @Override
    public BlockState getBlockState(BlockPos at) {
        if (at.equals(pos)) return material;
        int dx = at.getX() - pos.getX(), dy = at.getY() - pos.getY(), dz = at.getZ() - pos.getZ();
        if (Math.abs(dx) > 1 || Math.abs(dy) > 1 || Math.abs(dz) > 1) return Blocks.AIR.defaultBlockState();
        // The mask only holds neighbours in the table's plane: anything in front or behind is never joined.
        if (!TableConnections.joined(mask, dx, dy, dz)) return Blocks.AIR.defaultBlockState();
        return world.getBlockEntity(at) instanceof ModularTableBlockEntity table
                && material.equals(table.copycat().material(part)) ? material : Blocks.AIR.defaultBlockState();
    }

    @Override
    public FluidState getFluidState(BlockPos at) {
        return Fluids.EMPTY.defaultFluidState();
    }

    @Nullable
    @Override
    public BlockEntity getBlockEntity(BlockPos at) {
        return world.getBlockEntity(at);
    }

    @Override
    public float getShade(Direction direction, boolean shade) {
        return world.getShade(direction, shade);
    }

    @Override
    public LevelLightEngine getLightEngine() {
        return world.getLightEngine();
    }

    @Override
    public int getBlockTint(BlockPos at, ColorResolver resolver) {
        return world.getBlockTint(at, resolver);
    }

    @Override
    public int getHeight() {
        return world.getHeight();
    }

    @Override
    public int getMinBuildHeight() {
        return world.getMinBuildHeight();
    }
}
