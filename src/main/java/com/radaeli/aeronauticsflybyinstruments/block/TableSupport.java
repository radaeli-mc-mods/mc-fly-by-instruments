package com.radaeli.aeronauticsflybyinstruments.block;

import com.radaeli.aeronauticsflybyinstruments.panel.TablePanel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Structural rules of a modular table, free of the world so they can be tested with a block map:
 * <ul>
 *   <li><b>direct support</b>: an Avionics Computer, a Table Holder with the table's {@code FACING}, or any block
 *   with a sturdy face toward the table;</li>
 *   <li><b>cantilever</b>: a table without direct support survives while a table joined to it in its plane (any
 *   number of tables away) rests on a Table Holder. The search is bounded by {@link TablePanel#MAX_TABLES}.</li>
 * </ul>
 * The table being checked may not be in the world yet (placement), so its own state and position are passed in and the
 * search never reads them back from the level. Whatever cannot be known counts as supported: a chunk that is not loaded
 * at the frontier, and a surface larger than the search cap.
 */
public final class TableSupport {
    private TableSupport() {}

    public static boolean canSurvive(BlockState table, BlockPos pos, BlockGetter level, Predicate<BlockPos> loaded) {
        return directSupport(table, pos, level) || cantileverSupport(table, pos, level, loaded);
    }

    /** Support of this table alone: computer, holder with the same {@code FACING}, or a sturdy face. */
    public static boolean directSupport(BlockState table, BlockPos pos, BlockGetter level) {
        Direction facing = table.getValue(ModularTableBaseBlock.FACING);
        BlockPos supportPos = ModularTableBaseBlock.support(table, pos);
        BlockState support = level.getBlockState(supportPos);
        // Any face of the Avionics Computer, recessed sides included: the table docks to it (one network device).
        return support.is(ModBlocks.AVIONICS_COMPUTER.get()) || heldByHolder(table, support)
                || support.isFaceSturdy(level, supportPos, facing);
    }

    /**
     * Whether a change of the neighbour on side {@code changed} can alter the survival of a table facing
     * {@code facing}: the block under it, or any neighbour in its plane (a joined table that went may have been its
     * cantilever root). Neighbours in front of the table never matter.
     */
    public static boolean watches(Direction facing, Direction changed) {
        return changed == facing.getOpposite() || changed.getAxis() != facing.getAxis();
    }

    /** Whether {@code support} is a Table Holder pointing at a table with the same {@code FACING}. */
    public static boolean heldByHolder(BlockState table, BlockState support) {
        return support.getBlock() instanceof TableHolderBlock
                && support.getValue(TableHolderBlock.FACING) == table.getValue(ModularTableBaseBlock.FACING);
    }

    /**
     * Whether some table joined to this one in its plane (through any chain of joined tables) is held by a Table
     * Holder. The table itself is not asked: it has no direct support when this is called.
     */
    public static boolean cantileverSupport(BlockState table, BlockPos pos, BlockGetter level,
                                            Predicate<BlockPos> loaded) {
        Direction facing = table.getValue(ModularTableBaseBlock.FACING);
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        seen.add(pos);
        queue.add(pos);
        int members = 1;
        while (!queue.isEmpty()) {
            BlockPos current = queue.poll();
            for (Direction direction : Direction.values()) {
                if (direction.getAxis() == facing.getAxis()) continue;
                BlockPos next = current.relative(direction);
                if (!seen.add(next)) continue;
                // Past a chunk that is not loaded nothing is known: keep the table.
                if (!loaded.test(next)) return true;
                BlockState nextState = level.getBlockState(next);
                if (!TableConnections.joins(table, nextState)) continue;
                BlockPos supportPos = ModularTableBaseBlock.support(nextState, next);
                if (!loaded.test(supportPos) || heldByHolder(nextState, level.getBlockState(supportPos))) return true;
                if (++members > TablePanel.MAX_TABLES) return true;
                queue.add(next);
            }
        }
        return false;
    }
}
