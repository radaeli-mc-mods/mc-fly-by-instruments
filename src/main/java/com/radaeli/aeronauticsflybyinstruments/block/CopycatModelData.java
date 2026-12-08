package com.radaeli.aeronauticsflybyinstruments.block;

import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelProperty;

/**
 * Model data a Copycat Modular Table gives its model: the material of each part. Lives with the block, not the
 * client package, because the block entity (common code) supplies it.
 */
public final class CopycatModelData {
    public static final ModelProperty<BlockState> RIM_MATERIAL = new ModelProperty<>();
    public static final ModelProperty<BlockState> TOP_MATERIAL = new ModelProperty<>();

    private CopycatModelData() {}
}
