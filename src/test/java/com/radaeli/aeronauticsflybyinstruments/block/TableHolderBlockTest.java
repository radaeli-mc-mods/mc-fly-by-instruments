package com.radaeli.aeronauticsflybyinstruments.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.junit.jupiter.api.Test;

import static com.radaeli.aeronauticsflybyinstruments.block.TableStructureWorld.holder;
import static org.junit.jupiter.api.Assertions.*;

/** Shape, sockets and wrench turn of the Table Holder against the asset contract (blockbench/table-holder/README.md). */
class TableHolderBlockTest {
    private static VoxelShape expected(int[]... boxes) {
        VoxelShape shape = Shapes.empty();
        for (int[] b : boxes) shape = Shapes.or(shape, net.minecraft.world.level.block.Block.box(b[0], b[1], b[2], b[3], b[4], b[5]));
        return shape;
    }

    @Test
    void shapeIsTheUnionOfTheThreePartsInEveryFacingAsTheReadmeTabulates() {
        var readme = java.util.Map.of(
                Direction.UP, expected(new int[]{0, 0, 0, 16, 8, 16}, new int[]{4, 8, 4, 12, 13, 12}, new int[]{2, 13, 2, 14, 16, 14}),
                Direction.DOWN, expected(new int[]{0, 8, 0, 16, 16, 16}, new int[]{4, 3, 4, 12, 8, 12}, new int[]{2, 0, 2, 14, 3, 14}),
                Direction.NORTH, expected(new int[]{0, 0, 8, 16, 16, 16}, new int[]{4, 4, 3, 12, 12, 8}, new int[]{2, 2, 0, 14, 14, 3}),
                Direction.SOUTH, expected(new int[]{0, 0, 0, 16, 16, 8}, new int[]{4, 4, 8, 12, 12, 13}, new int[]{2, 2, 13, 14, 14, 16}),
                Direction.WEST, expected(new int[]{8, 0, 0, 16, 16, 16}, new int[]{3, 4, 4, 8, 12, 12}, new int[]{0, 2, 2, 3, 14, 14}),
                Direction.EAST, expected(new int[]{0, 0, 0, 8, 16, 16}, new int[]{8, 4, 4, 13, 12, 12}, new int[]{13, 2, 2, 16, 14, 14}));
        for (Direction facing : Direction.values()) {
            var state = holder(facing);
            var outline = state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
            assertFalse(Shapes.joinIsNotEmpty(outline, readme.get(facing), net.minecraft.world.phys.shapes.BooleanOp.NOT_SAME),
                    "outline " + facing);
            assertFalse(Shapes.joinIsNotEmpty(
                    state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, CollisionContext.empty()), outline,
                    net.minecraft.world.phys.shapes.BooleanOp.NOT_SAME), "collision equals the outline " + facing);
        }
    }

    @Test
    void theFlangeFaceIsNotSturdyButTheFootFaceIs() {
        for (Direction facing : Direction.values()) {
            var state = holder(facing);
            assertFalse(state.isFaceSturdy(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, facing), "flange " + facing);
            assertTrue(state.isFaceSturdy(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, facing.getOpposite()), "foot " + facing);
        }
    }

    @Test
    void socketsFollowTheReadmeInEveryFacing() {
        var block = holder(Direction.UP).getBlock();
        assertTrue(block instanceof CableSocketProvider);
        for (Direction facing : Direction.values()) {
            var state = holder(facing);
            for (Direction face : Direction.values()) {
                var socket = ((CableSocketProvider) block).cableSocket(state, face).scale(16);
                double[] expected = TableHolderAssetsTest.socket(facing, face);
                assertArrayEquals(expected, new double[]{socket.x, socket.y, socket.z}, 1e-9, facing + "/" + face);
            }
        }
        // README rows, spelled out: facing up the side sockets are 4 px up; facing down they are 12.
        assertEquals(4 / 16.0, ((CableSocketProvider) block).cableSocket(holder(Direction.UP), Direction.NORTH).y, 1e-9);
        assertEquals(12 / 16.0, ((CableSocketProvider) block).cableSocket(holder(Direction.DOWN), Direction.EAST).y, 1e-9);
        assertEquals(12 / 16.0, ((CableSocketProvider) block).cableSocket(holder(Direction.NORTH), Direction.UP).z, 1e-9);
    }

    @Test
    void theWrenchTurnsAroundTheClickedFaceAndFlipsOnItsOwnAxis() {
        var block = (TableHolderBlock) holder(Direction.UP).getBlock();
        // Clicking a side face turns the facing about that axis; four turns come back.
        var state = holder(Direction.UP);
        for (int i = 0; i < 4; i++) {
            var next = block.getRotatedBlockState(state, Direction.NORTH);
            assertNotEquals(state.getValue(TableHolderBlock.FACING), next.getValue(TableHolderBlock.FACING));
            assertNotEquals(Direction.Axis.Z, next.getValue(TableHolderBlock.FACING).getAxis(), "stays in the plane of the turn");
            state = next;
        }
        assertEquals(Direction.UP, state.getValue(TableHolderBlock.FACING));
        assertEquals(Direction.DOWN, block.getRotatedBlockState(holder(Direction.UP), Direction.UP).getValue(TableHolderBlock.FACING));
        assertEquals(Direction.EAST, block.getRotatedBlockState(holder(Direction.WEST), Direction.WEST).getValue(TableHolderBlock.FACING));
    }

    @Test
    void structureRotationAndMirrorTurnTheFacing() {
        for (Direction facing : Direction.values()) {
            assertEquals(Rotation.CLOCKWISE_90.rotate(facing),
                    holder(facing).rotate(Rotation.CLOCKWISE_90).getValue(TableHolderBlock.FACING));
        }
    }

    @Test
    void itIsAnOrdinaryUnrelatedBlockToTheNetwork() {
        // Not an endpoint: it has no block entity at all.
        assertFalse(holder(Direction.UP).hasBlockEntity());
        assertEquals(Direction.UP, ModBlocks.TABLE_HOLDER.get().defaultBlockState().getValue(TableHolderBlock.FACING));
    }
}
