package com.radaeli.aeronauticsflybyinstruments.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Which blocks the Copycat Modular Table takes as material: Create's copycat rules. */
class CopycatMaterialRulesTest {
    private static final BlockPos POS = BlockPos.ZERO;

    private static boolean accepts(net.minecraft.world.item.Item item) {
        return CopycatMaterialRules.accepts(new TableStructureWorld(), POS, new ItemStack(item));
    }

    @Test
    void fullBlocksAreAccepted() {
        for (var item : new net.minecraft.world.item.Item[]{Items.STONE, Items.OAK_PLANKS, Items.GRASS_BLOCK, Items.OAK_LEAVES,
                Items.GLASS, Items.IRON_BLOCK, Items.OAK_LOG, Items.WHITE_CONCRETE}) {
            assertTrue(accepts(item), String.valueOf(item));
        }
    }

    @Test
    void airAndNonBlocksAreRefused() {
        assertFalse(CopycatMaterialRules.accepts(null, null, ItemStack.EMPTY));
        assertFalse(CopycatMaterialRules.accepts(null, null, new ItemStack(Items.AIR)));
        assertFalse(CopycatMaterialRules.accepts(null, null, new ItemStack(Items.STICK)));
        assertFalse(CopycatMaterialRules.accepts(null, null, new ItemStack(Items.DIAMOND_PICKAXE)));
    }

    @Test
    void blockEntitiesStairsAndPartialShapesAreRefused() {
        assertFalse(accepts(Items.CHEST), "block entity");
        assertFalse(accepts(Items.FURNACE), "block entity");
        assertFalse(accepts(Items.OAK_STAIRS), "stairs");
        assertFalse(accepts(Items.STONE_SLAB), "not a full cube");
        assertFalse(accepts(Items.OAK_FENCE), "not a full cube");
        assertFalse(accepts(Items.TORCH), "no collision, not a cube");
        // Without a world there is no shape to ask: only the item class and the block entity rules apply.
        assertTrue(CopycatMaterialRules.accepts(null, null, new ItemStack(Items.STONE_SLAB)));
    }

    @Test
    void theTableItselfAndItsFamilyAreRefused() {
        assertFalse(accepts(ModBlocks.MODULAR_TABLE_BASE_ITEM.get()));
        assertFalse(accepts(ModBlocks.COPYCAT_MODULAR_TABLE_ITEM.get()), "the table does not dress itself");
        assertFalse(accepts(ModBlocks.TABLE_HOLDER_ITEM.get()));
        assertFalse(accepts(ModBlocks.AVIONICS_COMPUTER_ITEM.get()), "block entity");
        assertFalse(accepts(ModBlocks.WIRE_CONNECTOR_ITEM.get()));
        // Modules are plain items.
        assertFalse(accepts(ModBlocks.LAMP_MODULE.get()));
    }

    @Test
    void theMaterialTurnsToTheClickedFace() {
        var log = CopycatMaterialRules.accept(null, null, new ItemStack(Items.OAK_LOG), Direction.EAST);
        assertEquals(Direction.Axis.X, log.getValue(BlockStateProperties.AXIS));
        var up = CopycatMaterialRules.accept(null, null, new ItemStack(Items.OAK_LOG), Direction.UP);
        assertEquals(Direction.Axis.Y, up.getValue(BlockStateProperties.AXIS));
        var plain = CopycatMaterialRules.accept(null, null, new ItemStack(Items.STONE), Direction.NORTH);
        assertEquals(Blocks.STONE.defaultBlockState(), plain);
    }
}
