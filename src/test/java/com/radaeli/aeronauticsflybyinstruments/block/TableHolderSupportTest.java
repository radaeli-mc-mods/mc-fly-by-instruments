package com.radaeli.aeronauticsflybyinstruments.block;

import com.radaeli.aeronauticsflybyinstruments.panel.TablePanel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static com.radaeli.aeronauticsflybyinstruments.block.TableStructureWorld.holder;
import static com.radaeli.aeronauticsflybyinstruments.block.TableStructureWorld.stone;
import static com.radaeli.aeronauticsflybyinstruments.block.TableStructureWorld.table;
import static org.junit.jupiter.api.Assertions.*;

/** Table Holder structure rules (plan beta.6, 3.2) on a map of blocks: direct support, cantilever, cascade. */
class TableHolderSupportTest {
    /** The row axis of a panel on a face: any direction in the table's plane. */
    private static Direction along(Direction facing) {
        return facing.getAxis() == Direction.Axis.Y ? Direction.EAST : Direction.UP;
    }

    /** A T-T-T row on a facing, centred on the origin's neighbour; {@code under(i)} is each table's support. */
    private record Row(TableStructureWorld world, Direction facing, BlockPos[] tables, BlockPos[] supports) {
        static Row build(Direction facing, boolean holderUnderCentre) {
            var world = new TableStructureWorld();
            var along = along(facing);
            var origin = BlockPos.ZERO.relative(facing);
            var tables = new BlockPos[3];
            var supports = new BlockPos[3];
            for (int i = 0; i < 3; i++) {
                tables[i] = origin.relative(along, i - 1);
                supports[i] = tables[i].relative(facing.getOpposite());
                world.set(tables[i], table(facing));
            }
            if (holderUnderCentre) world.set(supports[1], holder(facing));
            return new Row(world, facing, tables, supports);
        }

        Row withSideSupports(BlockState state) {
            world.set(supports[0], state).set(supports[2], state);
            return this;
        }
    }

    @Test
    void aHolderWithTheTablesFacingHoldsItWithNoSolidBlock() {
        for (Direction facing : Direction.values()) {
            var world = new TableStructureWorld();
            var pos = BlockPos.ZERO;
            world.set(pos, table(facing)).set(pos.relative(facing.getOpposite()), holder(facing));
            assertTrue(world.survives(pos), "held " + facing);
            assertTrue(TableSupport.directSupport(world.getBlockState(pos), pos, world), "direct " + facing);
        }
    }

    @Test
    void aHolderPointingSidewaysOrNothingAtAllDoesNotHoldTheTable() {
        var pos = BlockPos.ZERO;
        for (Direction facing : Direction.values()) {
            var support = pos.relative(facing.getOpposite());
            for (Direction other : Direction.values()) {
                if (other == facing) continue;
                var world = new TableStructureWorld().set(pos, table(facing)).set(support, holder(other));
                // Pointing away, the holder's full foot is a sturdy face like any block's; sideways, a side of it is not.
                assertEquals(other == facing.getOpposite(), world.survives(pos), facing + " table on a holder facing " + other);
            }
            assertFalse(new TableStructureWorld().set(pos, table(facing)).survives(pos), "air under " + facing);
        }
    }

    @Test
    void aComputerAndAnySturdyFaceStillSupportATable() {
        for (Direction facing : Direction.values()) {
            var pos = BlockPos.ZERO;
            var support = pos.relative(facing.getOpposite());
            assertTrue(new TableStructureWorld().set(pos, table(facing)).set(support, stone()).survives(pos), "stone " + facing);
            assertTrue(new TableStructureWorld().set(pos, table(facing))
                    .set(support, ModBlocks.AVIONICS_COMPUTER.get().defaultBlockState()).survives(pos), "computer " + facing);
            assertFalse(new TableStructureWorld().set(pos, table(facing))
                    .set(support, Blocks.GLASS_PANE.defaultBlockState()).survives(pos), "a thin block is no support");
        }
    }

    @Test
    void tablesJoinedToAHeldTableHangFromItOverAirOnEveryFace() {
        for (Direction facing : Direction.values()) {
            var row = Row.build(facing, true);
            for (int i = 0; i < 3; i++) assertTrue(row.world.survives(row.tables[i]), facing + " table " + i);
            assertFalse(TableSupport.directSupport(row.world.getBlockState(row.tables[0]), row.tables[0], row.world),
                    "the end table has no direct support: it hangs");
        }
    }

    @Test
    void theCantileverReachesThroughAChainOfJoinedTables() {
        var world = new TableStructureWorld();
        var facing = Direction.UP;
        // Holder under the first of five tables; the last one is four tables away.
        for (int i = 0; i < 5; i++) world.set(new BlockPos(i, 1, 0), table(facing));
        world.set(new BlockPos(0, 0, 0), holder(facing));
        assertTrue(world.survives(new BlockPos(4, 1, 0)));
        // A gap cuts the chain.
        world.blocks.remove(new BlockPos(2, 1, 0));
        assertTrue(world.survives(new BlockPos(1, 1, 0)));
        assertFalse(world.survives(new BlockPos(3, 1, 0)));
        assertFalse(world.survives(new BlockPos(4, 1, 0)));
    }

    @Test
    void aTableFacingAnotherWayIsNotPartOfTheChain() {
        var world = new TableStructureWorld();
        world.set(new BlockPos(0, 1, 0), table(Direction.UP)).set(new BlockPos(0, 0, 0), holder(Direction.UP));
        world.set(new BlockPos(1, 1, 0), table(Direction.DOWN));
        assertFalse(world.survives(new BlockPos(1, 1, 0)), "joins only tables on the same face");
    }

    @Test
    void theSearchSeesTheTableBeingPlacedEvenThoughTheWorldDoesNotHaveItYet() {
        for (Direction facing : Direction.values()) {
            var row = Row.build(facing, true);
            var along = along(facing);
            var extension = row.tables[2].relative(along);
            // Not in the world: placement asks with the state it is about to write.
            assertEquals(net.minecraft.world.level.block.Blocks.AIR, row.world.getBlockState(extension).getBlock());
            assertTrue(TableSupport.canSurvive(table(facing), extension, row.world, row.world::loaded),
                    "extends the row over air on " + facing);
            // The same position far from any table is refused.
            assertFalse(TableSupport.canSurvive(table(facing), extension.relative(along, 5), row.world, row.world::loaded));
        }
    }

    @Test
    void placingNextToATableThatHangsFromNothingIsRefused() {
        var world = new TableStructureWorld();
        world.set(new BlockPos(0, 1, 0), table(Direction.UP));
        assertFalse(TableSupport.canSurvive(table(Direction.UP), new BlockPos(1, 1, 0), world, world::loaded));
    }

    @Test
    void breakingTheHolderOverAirDropsTheWholePanelOnEveryFace() {
        for (Direction facing : Direction.values()) {
            var row = Row.build(facing, true);
            row.world.blocks.remove(row.supports[1]);
            var fallen = row.world.settle(row.supports[1]);
            assertEquals(Set.of(row.tables[0], row.tables[1], row.tables[2]), Set.copyOf(fallen), "panel falls " + facing);
            assertEquals(3, fallen.size());
            // The centre goes first: its neighbours fall because it did, one after another.
            assertEquals(row.tables[1], fallen.getFirst(), facing.toString());
        }
    }

    @Test
    void breakingTheHolderBetweenSolidBlocksDropsOnlyTheCentreTable() {
        for (Direction facing : Direction.values()) {
            var row = Row.build(facing, true).withSideSupports(stone());
            assertTrue(row.world.survives(row.tables[1]));
            row.world.blocks.remove(row.supports[1]);
            var fallen = row.world.settle(row.supports[1]);
            assertEquals(List.of(row.tables[1]), fallen, "only the held table falls " + facing);
            assertTrue(row.world.survives(row.tables[0]) && row.world.survives(row.tables[2]), "the sides stay " + facing);
        }
    }

    @Test
    void aTableWithItsOwnSupportKeepsHangingTablesUpEvenWithoutTheHolderMiddle() {
        var row = Row.build(Direction.UP, true).withSideSupports(stone());
        // Remove the holder, then stone also leaves under the right table: the left one holds nothing anyone depends on.
        row.world.blocks.remove(row.supports[1]);
        row.world.settle(row.supports[1]);
        assertTrue(row.world.survives(row.tables[0]));
    }

    @Test
    void anotherHolderUnderANeighbourKeepsTheCentreUp() {
        var row = Row.build(Direction.UP, true);
        row.world.set(row.supports[2], holder(Direction.UP));
        row.world.blocks.remove(row.supports[1]);
        assertTrue(row.world.settle(row.supports[1]).isEmpty(), "the second holder carries the whole row");
        assertTrue(row.world.survives(row.tables[1]) && row.world.survives(row.tables[0]));
    }

    @Test
    void anUnloadedChunkAtTheFrontierKeepsTheTable() {
        var world = new TableStructureWorld();
        var facing = Direction.UP;
        var pos = new BlockPos(0, 1, 0);
        world.set(pos, table(facing));
        assertFalse(world.survives(pos));
        world.unloaded.add(pos.east());
        assertTrue(world.survives(pos), "what lies in the next chunk is unknown, so nothing is broken");
        world.unloaded.clear();
        world.set(pos.east(), table(facing));
        world.unloaded.add(pos.east().east());
        assertTrue(world.survives(pos), "the frontier of the joined tables is unloaded");
    }

    @Test
    void theSearchIsBoundedByTheTableCap() {
        var world = new TableStructureWorld();
        for (int i = 0; i <= TablePanel.MAX_TABLES + 10; i++) world.set(new BlockPos(i, 1, 0), table(Direction.UP));
        // Too many tables to prove a hanging row unsupported: it is kept rather than torn down on a guess.
        assertTrue(world.survives(new BlockPos(0, 1, 0)));
    }

    @Test
    void onlyTheSupportAndTheSidesInThePlaneTriggerARevalidation() {
        for (Direction facing : Direction.values()) {
            for (Direction changed : Direction.values()) {
                boolean expected = changed == facing.getOpposite() || changed.getAxis() != facing.getAxis();
                assertEquals(expected, TableSupport.watches(facing, changed), facing + " / " + changed);
            }
            assertFalse(TableSupport.watches(facing, facing), "whatever lies over the table never matters");
        }
    }

    @Test
    void theHolderPointsAtTheTableWhenPlacedUnderItAndOutOfTheClickedFaceOtherwise() {
        // Placement facing of the holder: held tables go straight above, below or in front of the clicked face.
        for (Direction facing : Direction.values()) {
            // Back face of a table (the face opposite its own): the holder goes under it and points at it.
            assertEquals(facing, TableHolderBlock.placementFacing(facing.getOpposite(), table(facing)), "under " + facing);
            // Anywhere else the foot lands on the clicked face and the table goes out from it.
            assertEquals(facing, TableHolderBlock.placementFacing(facing, stone()), "on stone " + facing);
            assertEquals(facing, TableHolderBlock.placementFacing(facing, table(facing)), "on the front of a table");
        }
    }

    @Test
    void sneakingTurnsTheHolderTowardThePlayer() {
        for (Direction looking : Direction.Plane.HORIZONTAL) {
            for (Direction clicked : Direction.values()) {
                assertEquals(looking.getOpposite(), TableHolderBlock.placementFacing(clicked, stone(), true, looking));
                assertEquals(clicked, TableHolderBlock.placementFacing(clicked, stone(), false, looking));
                assertEquals(clicked.getOpposite(), TableHolderBlock.placementFacing(clicked,
                        table(clicked.getOpposite()), true, looking), "under a table it still holds that table");
            }
        }
    }
}
