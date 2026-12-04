package com.radaeli.aeronauticsflybyinstruments.panel;

import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import com.radaeli.aeronauticsflybyinstruments.block.ModularTableBaseBlock;
import com.radaeli.aeronauticsflybyinstruments.sensor.SensorOutputConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class ModularTableInputModulesTest {
    private static final HolderLookup.Provider REGISTRIES = HolderLookup.Provider.create(Stream.empty());

    private static ModularTableBlockEntity table(Direction facing) {
        return new ModularTableBlockEntity(new BlockPos(5, 64, -3),
                ModBlocks.MODULAR_TABLE_BASE.get().defaultBlockState().setValue(ModularTableBaseBlock.FACING, facing));
    }

    @Test
    void inputModulesOccupyGridToggleStepPersistAndCleanUpOnRemoval() {
        var original = table(Direction.UP);
        assertTrue(original.placeSwitch(0, 0));
        assertTrue(original.placeButton(1, 0));
        assertTrue(original.placeDial(2, 0));
        assertFalse(original.placeLamp(0, 0));
        assertFalse(original.placeSwitch(1, 0));

        assertTrue(original.activateInputModule(0, 0, null));
        assertTrue(original.inputDataAt(0, 0).orElseThrow().switchOn());

        PanelInputData dialConfig = new PanelInputData();
        dialConfig.setDialAction(PanelInputData.DialAction.REDSTONE_LINK);
        dialConfig.setDialSteps(4);
        dialConfig.setFrequencies(new SensorOutputConfig.FrequencyPair(new ItemStack(Items.REDSTONE), new ItemStack(Items.GOLD_INGOT)));
        assertTrue(original.configureInputModule(2, 0, dialConfig));

        assertTrue(original.stepDialModule(2, 0, 1));
        assertTrue(original.stepDialModule(2, 0, 1));
        assertEquals(2, original.inputDataAt(2, 0).orElseThrow().dialValue());
        assertTrue(original.stepDialModule(2, 0, -1));
        assertTrue(original.stepDialModule(2, 0, -1));
        assertTrue(original.stepDialModule(2, 0, -1));
        assertEquals(0, original.inputDataAt(2, 0).orElseThrow().dialValue());
        assertTrue(original.activateInputModule(2, 0, null));
        assertEquals(1, original.inputDataAt(2, 0).orElseThrow().dialValue());

        // Press button (level == null -> gameTime 0 -> pressedUntil 6)
        assertTrue(original.activateInputModule(1, 0, null));
        var buttonModule = original.grid().at(1, 0).orElseThrow();
        assertTrue(original.isButtonPressed(buttonModule));

        CompoundTag saved = original.saveWithoutMetadata(REGISTRIES);
        assertFalse(saved.contains("ButtonPressRemaining"));
        CompoundTag update = original.getUpdateTag(REGISTRIES);
        assertTrue(update.contains("ButtonPressRemaining"));

        var restored = table(Direction.UP);
        restored.loadCustomOnly(saved, REGISTRIES);
        assertTrue(restored.inputDataAt(0, 0).orElseThrow().switchOn());
        assertEquals(1, restored.inputDataAt(2, 0).orElseThrow().dialValue());
        assertEquals(4, restored.inputDataAt(2, 0).orElseThrow().dialSteps());
        assertFalse(restored.isButtonPressed(restored.grid().at(1, 0).orElseThrow()));

        assertTrue(restored.removeModule(0, 0));
        assertTrue(restored.inputDataAt(0, 0).isEmpty());
        assertEquals(2, restored.drainModuleStacks().size());
        assertTrue(restored.inputDataAt(2, 0).isEmpty());
    }

    @Test
    void targetingResolvesAllInputModulesAcrossEveryFacing() {
        for (Direction facing : Direction.values()) {
            var table = table(facing);
            assertTrue(table.placeSwitch(0, 0));
            assertTrue(table.placeButton(1, 1));
            assertTrue(table.placeDial(2, 2));
            for (int cell = 0; cell < 3; cell++) {
                var hit = Vec3.atLowerCornerOf(table.getBlockPos()).add(PanelCoordinates.fromPanel(facing,
                        new Vec3((cell + 0.5) / 3, 5.0 / 16, (cell + 0.5) / 3)));
                var target = TableInteraction.target(table, facing, hit);
                assertNotNull(target.module(), facing + " cell " + cell);
                assertEquals(cell, target.column());
                assertEquals(cell, target.row());
            }
        }
    }
}
