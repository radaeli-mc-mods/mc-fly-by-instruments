package com.radaeli.aeronauticsflybyinstruments.block;

import com.simibubi.create.AllTags;
import com.simibubi.create.content.decoration.copycat.CopycatBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.shapes.Shapes;
import org.jetbrains.annotations.Nullable;

/**
 * Which blocks a Copycat Modular Table takes as rim or top material: the rules of Create's copycats
 * ({@code CopycatBlock.getAcceptedBlockState}), so the same blocks work on both and the Create tags
 * ({@code create:copycat_allow}, {@code create:copycat_deny}) apply. Blocks only: a block item whose block is
 * not another copycat, not this mod's table or holder, not denied, with no block entity (unless allowed), not a stair and, when
 * a world is given, a full cube with collision.
 */
public final class CopycatMaterialRules {
    private CopycatMaterialRules() {}

    /**
     * The material the item would apply, or null when it is not accepted.
     *
     * @param level to check the block's shape in (Create does: slabs and the like are refused); null skips that check
     * @param face  the face clicked, which orients logs, pillars and the like as Create's copycats do; may be null
     */
    @Nullable
    public static BlockState accept(@Nullable BlockGetter level, @Nullable BlockPos pos, ItemStack stack,
                                    @Nullable Direction face) {
        if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem item)) return null;
        var block = item.getBlock();
        // Never another copycat, nor this mod's structural blocks (the holder's pedestal bounds fill a cube but are not one).
        if (block instanceof CopycatBlock || block instanceof ModularTableBaseBlock || block instanceof TableHolderBlock) return null;
        BlockState state = block.defaultBlockState();
        if (state.isAir()) return null;
        if (!AllTags.AllBlockTags.COPYCAT_ALLOW.matches(block)) {
            if (AllTags.AllBlockTags.COPYCAT_DENY.matches(block)) return null;
            if (block instanceof EntityBlock || block instanceof StairBlock) return null;
            if (level != null && pos != null) {
                var shape = state.getShape(level, pos);
                if (shape.isEmpty() || !shape.bounds().equals(Shapes.block().bounds())) return null;
                if (state.getCollisionShape(level, pos).isEmpty()) return null;
            }
        }
        return face == null ? state : oriented(state, face);
    }

    /** Whether the item is accepted at all (the shape check needs a world; see {@link #accept}). */
    public static boolean accepts(@Nullable BlockGetter level, @Nullable BlockPos pos, ItemStack stack) {
        return accept(level, pos, stack, null) != null;
    }

    /** The block's orientation properties turned to the clicked face, as Create's copycats do. */
    static BlockState oriented(BlockState state, Direction face) {
        var axis = face.getAxis();
        if (state.hasProperty(BlockStateProperties.FACING)) state = state.setValue(BlockStateProperties.FACING, face);
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING) && axis != Direction.Axis.Y) {
            state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, face);
        }
        if (state.hasProperty(BlockStateProperties.AXIS)) state = state.setValue(BlockStateProperties.AXIS, axis);
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_AXIS) && axis != Direction.Axis.Y) {
            state = state.setValue(BlockStateProperties.HORIZONTAL_AXIS, axis);
        }
        return state;
    }
}
