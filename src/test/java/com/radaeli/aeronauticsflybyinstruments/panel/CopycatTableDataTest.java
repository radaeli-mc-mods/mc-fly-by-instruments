package com.radaeli.aeronauticsflybyinstruments.panel;

import com.radaeli.aeronauticsflybyinstruments.block.CopycatPart;
import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import com.radaeli.aeronauticsflybyinstruments.block.ModularTableBaseBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.junit.jupiter.api.Test;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** What a Copycat Modular Table is dressed in: saved, synced, changed one part at a time, and given back. */
class CopycatTableDataTest {
    private static final HolderLookup.Provider REGISTRIES = HolderLookup.Provider.create(Stream.empty());
    private static final CopycatPart RIM = CopycatPart.RIM, TOP = CopycatPart.TOP;

    private static ModularTableBlockEntity copycat() {
        return new ModularTableBlockEntity(BlockPos.ZERO, ModBlocks.COPYCAT_MODULAR_TABLE.get().defaultBlockState());
    }

    private static ModularTableBlockEntity restore(CompoundTag tag) {
        var restored = copycat();
        restored.loadCustomOnly(tag, REGISTRIES);
        return restored;
    }

    private static ItemStack stack(net.minecraft.world.item.Item item) {
        return new ItemStack(item);
    }

    // --- The record -----------------------------------------------------------------------------

    @Test
    void emptyDataHasNoMaterialNorItems() {
        var data = CopycatTableData.EMPTY;
        assertTrue(data.isEmpty());
        assertNull(data.material(RIM));
        assertNull(data.material(TOP));
        assertTrue(data.items().isEmpty());
        assertTrue(data.rimItem().isEmpty() && data.topItem().isEmpty());
    }

    @Test
    void eachPartIsSetAndClearedIndependently() {
        var rim = CopycatTableData.EMPTY.with(RIM, Blocks.STONE.defaultBlockState(), stack(Items.STONE));
        assertEquals(Blocks.STONE.defaultBlockState(), rim.rimMaterial());
        assertNull(rim.topMaterial());
        var both = rim.with(TOP, Blocks.OAK_PLANKS.defaultBlockState(), stack(Items.OAK_PLANKS));
        assertEquals(Blocks.STONE.defaultBlockState(), both.rimMaterial(), "setting the top leaves the rim");
        assertEquals(Blocks.OAK_PLANKS.defaultBlockState(), both.material(TOP));
        assertEquals(2, both.items().size());
        var onlyTop = both.without(RIM);
        assertNull(onlyTop.rimMaterial());
        assertTrue(onlyTop.rimItem().isEmpty(), "no item without a material");
        assertEquals(Items.OAK_PLANKS, onlyTop.topItem().getItem());
        assertEquals(CopycatTableData.EMPTY, onlyTop.without(TOP));
        // The original is immutable.
        assertEquals(Blocks.STONE.defaultBlockState(), both.rimMaterial());
    }

    @Test
    void anItemNeverOutlivesItsMaterialAndStacksAreCopied() {
        var spent = stack(Items.STONE);
        var data = new CopycatTableData(null, spent, null, ItemStack.EMPTY);
        assertTrue(data.rimItem().isEmpty(), "an item with no material is dropped");
        var data2 = CopycatTableData.EMPTY.with(RIM, Blocks.STONE.defaultBlockState(), spent);
        spent.setCount(9);
        assertEquals(1, data2.rimItem().getCount(), "the record keeps its own copy");
        data2.rimItem().setCount(5);
        assertEquals(1, data2.rimItem().getCount(), "and hands out copies");
    }

    @Test
    void dataEqualityComparesMaterialsAndItems() {
        var a = CopycatTableData.EMPTY.with(RIM, Blocks.STONE.defaultBlockState(), stack(Items.STONE));
        var same = CopycatTableData.EMPTY.with(RIM, Blocks.STONE.defaultBlockState(), stack(Items.STONE));
        assertEquals(a, same);
        assertEquals(a.hashCode(), same.hashCode());
        assertNotEquals(a, a.with(RIM, Blocks.DIRT.defaultBlockState(), stack(Items.DIRT)));
        assertNotEquals(a, a.with(TOP, Blocks.STONE.defaultBlockState(), stack(Items.STONE)));
        assertNotEquals(a, new CopycatTableData(Blocks.STONE.defaultBlockState(), new ItemStack(Items.STONE, 2), null, ItemStack.EMPTY));
    }

    // --- NBT --------------------------------------------------------------------------------------

    @Test
    void rimAndTopAreSavedIndependentlyWithTheirItems() {
        var table = copycat();
        var oak = Blocks.OAK_LOG.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X);
        table.setCopycatMaterial(RIM, Blocks.IRON_BLOCK.defaultBlockState(), stack(Items.IRON_BLOCK));
        var tag = table.saveWithoutMetadata(REGISTRIES);
        assertTrue(tag.contains("CopycatRim") && tag.contains("CopycatRimItem"));
        assertFalse(tag.contains("CopycatTop") || tag.contains("CopycatTopItem"), "the top is bare: nothing written");
        table.setCopycatMaterial(TOP, oak, stack(Items.OAK_LOG));
        tag = table.saveWithoutMetadata(REGISTRIES);
        assertTrue(tag.contains("CopycatTop") && tag.contains("CopycatTopItem"));

        var restored = restore(tag);
        assertEquals(Blocks.IRON_BLOCK.defaultBlockState(), restored.copycat().rimMaterial());
        assertEquals(oak, restored.copycat().topMaterial(), "block state properties survive");
        assertEquals(Items.IRON_BLOCK, restored.copycat().rimItem().getItem());
        assertEquals(Items.OAK_LOG, restored.copycat().topItem().getItem());
        assertEquals(table.copycat(), restored.copycat());
    }

    @Test
    void theUpdateTagCarriesTheMaterialsToTheClient() {
        var table = copycat();
        table.setCopycatMaterial(TOP, Blocks.GRASS_BLOCK.defaultBlockState(), stack(Items.GRASS_BLOCK));
        var client = restore(table.getUpdateTag(REGISTRIES));
        assertNull(client.copycat().rimMaterial());
        assertEquals(Blocks.GRASS_BLOCK.defaultBlockState(), client.copycat().topMaterial());
        assertEquals(Items.GRASS_BLOCK, client.copycat().topItem().getItem());
    }

    @Test
    void aBareOrNormalTableWritesNothingAndOldSavesLoadBare() {
        var bare = copycat();
        var tag = bare.saveWithoutMetadata(REGISTRIES);
        for (var key : new String[]{"CopycatRim", "CopycatRimItem", "CopycatTop", "CopycatTopItem"}) assertFalse(tag.contains(key), key);
        var normal = new ModularTableBlockEntity(BlockPos.ZERO, ModBlocks.MODULAR_TABLE_BASE.get().defaultBlockState());
        assertTrue(normal.copycat().isEmpty());
        assertFalse(normal.saveWithoutMetadata(REGISTRIES).contains("CopycatRim"));
        // A table that was dressed and then loads a tag without materials is bare again.
        var dressed = copycat();
        dressed.setCopycatMaterial(RIM, Blocks.STONE.defaultBlockState(), stack(Items.STONE));
        dressed.loadCustomOnly(tag, REGISTRIES);
        assertTrue(dressed.copycat().isEmpty());
    }

    @Test
    void aBlockThatNoLongerExistsLeavesItsPartBare() {
        var table = copycat();
        table.setCopycatMaterial(RIM, Blocks.STONE.defaultBlockState(), stack(Items.STONE));
        table.setCopycatMaterial(TOP, Blocks.DIRT.defaultBlockState(), stack(Items.DIRT));
        var tag = table.saveWithoutMetadata(REGISTRIES);
        tag.getCompound("CopycatRim").putString("Name", "removed_mod:gone");
        var restored = restore(tag);
        assertNull(restored.copycat().rimMaterial());
        assertTrue(restored.copycat().rimItem().isEmpty());
        assertEquals(Blocks.DIRT.defaultBlockState(), restored.copycat().topMaterial(), "the other part is untouched");
    }

    // --- Changing and giving back -------------------------------------------------------------------

    @Test
    void settingAPartReturnsThePreviousItemAndClearingReturnsTheCurrentOne() {
        var table = copycat();
        assertTrue(table.setCopycatMaterial(RIM, Blocks.STONE.defaultBlockState(), stack(Items.STONE)).isEmpty(),
                "nothing to give back from a bare part");
        var previous = table.setCopycatMaterial(RIM, Blocks.DIRT.defaultBlockState(), stack(Items.DIRT));
        assertEquals(Items.STONE, previous.getItem(), "the replaced item comes back");
        assertEquals(Blocks.DIRT.defaultBlockState(), table.copycat().rimMaterial());
        assertTrue(table.clearCopycatMaterial(TOP).isEmpty(), "clearing a bare part gives nothing");
        var cleared = table.clearCopycatMaterial(RIM);
        assertEquals(Items.DIRT, cleared.getItem());
        assertTrue(table.copycat().isEmpty());
    }

    @Test
    void clearingOnePartKeepsTheOtherAndTheModules() {
        var table = copycat();
        assertTrue(table.placeLamp(0, 0));
        assertTrue(table.placeBuzzer(1, 0));
        table.setCopycatMaterial(RIM, Blocks.STONE.defaultBlockState(), stack(Items.STONE));
        table.setCopycatMaterial(TOP, Blocks.OAK_PLANKS.defaultBlockState(), stack(Items.OAK_PLANKS));
        assertEquals(Items.OAK_PLANKS, table.clearCopycatMaterial(TOP).getItem());
        assertEquals(2, table.grid().modules().size(), "the modules stay");
        assertEquals(Blocks.STONE.defaultBlockState(), table.copycat().rimMaterial(), "the other part stays");
        assertNull(table.copycat().topMaterial());
    }

    @Test
    void breakingDropsEveryModuleAndBothMaterialItems() {
        var table = copycat();
        assertTrue(table.placeLamp(0, 0));
        assertTrue(table.placeSwitch(1, 0));
        assertTrue(table.setModuleVariant(0, 0, "jewel"));
        table.setCopycatMaterial(RIM, Blocks.STONE.defaultBlockState(), stack(Items.STONE));
        table.setCopycatMaterial(TOP, Blocks.OAK_PLANKS.defaultBlockState(), stack(Items.OAK_PLANKS));
        var drops = new java.util.ArrayList<ItemStack>();
        drops.addAll(table.drainModuleStacks());
        drops.addAll(table.drainCopycatItems());
        assertEquals(4, drops.size(), drops.toString());
        assertTrue(drops.stream().anyMatch(drop -> drop.is(ModBlocks.LAMP_MODULE.get())
                && "jewel".equals(drop.get(ModBlocks.MODULE_VARIANT.get()))), "the lamp keeps its look");
        assertTrue(drops.stream().anyMatch(drop -> drop.is(ModBlocks.SWITCH_MODULE.get())));
        assertTrue(drops.stream().anyMatch(drop -> drop.is(Items.STONE)));
        assertTrue(drops.stream().anyMatch(drop -> drop.is(Items.OAK_PLANKS)));
        // A repeated teardown callback finds nothing left: no duplicated drops.
        assertTrue(table.drainModuleStacks().isEmpty());
        assertTrue(table.drainCopycatItems().isEmpty());
    }

    @Test
    void theModelDataCarriesOnlyTheDressedParts() {
        var table = copycat();
        assertNull(table.getModelData().get(com.radaeli.aeronauticsflybyinstruments.block.CopycatModelData.RIM_MATERIAL));
        table.setCopycatMaterial(TOP, Blocks.GLASS.defaultBlockState(), stack(Items.GLASS));
        var data = table.getModelData();
        assertNull(data.get(com.radaeli.aeronauticsflybyinstruments.block.CopycatModelData.RIM_MATERIAL));
        assertEquals(Blocks.GLASS.defaultBlockState(), data.get(com.radaeli.aeronauticsflybyinstruments.block.CopycatModelData.TOP_MATERIAL));
    }

    @Test
    void aCopycatBlockIsATableForEveryStructuralRule() {
        var block = ModBlocks.COPYCAT_MODULAR_TABLE.get();
        assertTrue(block instanceof ModularTableBaseBlock);
        var state = block.defaultBlockState().setValue(ModularTableBaseBlock.FACING, Direction.NORTH);
        var normal = ModBlocks.MODULAR_TABLE_BASE.get().defaultBlockState().setValue(ModularTableBaseBlock.FACING, Direction.NORTH);
        assertTrue(com.radaeli.aeronauticsflybyinstruments.block.TableConnections.joins(state, normal), "copycat joins a normal table");
        assertTrue(com.radaeli.aeronauticsflybyinstruments.block.TableConnections.joins(normal, state));
        assertFalse(com.radaeli.aeronauticsflybyinstruments.block.TableConnections.joins(state,
                normal.setValue(ModularTableBaseBlock.FACING, Direction.UP)), "same face only");
        assertEquals(ModBlocks.MODULAR_TABLE_ENTITY.get(), copycat().getType());
        assertTrue(ModBlocks.MODULAR_TABLE_ENTITY.get().isValid(state));
        assertTrue(ModBlocks.MODULAR_TABLE_ENTITY.get().isValid(normal));
    }
}
