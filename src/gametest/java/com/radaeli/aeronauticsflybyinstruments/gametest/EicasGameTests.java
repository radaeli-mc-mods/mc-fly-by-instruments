package com.radaeli.aeronauticsflybyinstruments.gametest;

import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import com.radaeli.aeronauticsflybyinstruments.block.ModularTableBaseBlock;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelInputData;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** EICAS screens driven by the cockpit input modules on a real table: the Pushbutton and the Dial Knob change page. */
@GameTestHolder("aeronautics_fly_by_instruments")
@PrefixGameTestTemplate(false)
public final class EicasGameTests {
    private static final BlockPos TABLE = new BlockPos(2, 3, 2);

    /** A table with an EICAS tile at 0,0 whose screen has three pages. */
    private static ModularTableBlockEntity table(GameTestHelper h) {
        BlockPos pos = h.absolutePos(TABLE);
        h.getLevel().setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        h.getLevel().setBlockAndUpdate(pos, ModBlocks.MODULAR_TABLE_BASE.get().defaultBlockState()
                .setValue(ModularTableBaseBlock.FACING, Direction.UP));
        var table = (ModularTableBlockEntity) h.getLevel().getBlockEntity(pos);
        h.assertTrue(table.placeSpanning(PanelCoordinates.EICAS_TILE, 0, 0, 1, 1, null), "tile placed");
        var page = new EicasScreenData.Page("", List.of());
        table.applyEicasEdit(0, 0, new EicasScreenData(EicasScreenData.VERSION, 0, List.of(page, page, page), 0, false,
                EicasScreenData.DisplayMode.AUTO));
        return table;
    }

    private static int page(ModularTableBlockEntity table) {
        return table.eicasDataAt(0, 0).orElseThrow().activePage();
    }

    @GameTest(template = "empty")
    public static void pushbuttonTakesTheScreenToTheNextPageAndWraps(GameTestHelper h) {
        var table = table(h);
        h.assertTrue(table.placeButton(2, 2), "button placed");
        var data = table.inputDataAt(2, 2).orElseThrow();
        data.setButtonAction(PanelInputData.ButtonAction.EICAS_PAGE);
        h.assertTrue(table.configureInputModule(2, 2, data), "configured");
        for (int expected : new int[]{1, 2, 0}) {
            table.activateInputModule(2, 2, null);
            h.assertTrue(page(table) == expected, "page " + expected + ", got " + page(table));
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void dialSelectsThePageByPositionAndIgnoresMissingPages(GameTestHelper h) {
        var table = table(h);
        h.assertTrue(table.placeDial(2, 2), "dial placed");
        var data = table.inputDataAt(2, 2).orElseThrow();
        data.setDialAction(PanelInputData.DialAction.EICAS_PAGE);
        h.assertTrue(table.configureInputModule(2, 2, data), "configured");
        table.stepDialModule(2, 2, 1);
        h.assertTrue(page(table) == 1, "position 1 shows the second page, got " + page(table));
        table.stepDialModule(2, 2, 1);
        h.assertTrue(page(table) == 2, "position 2 shows the third page");
        table.stepDialModule(2, 2, 1);
        h.assertTrue(page(table) == 2, "position 3 has no page: the screen stays");
        for (int back = 0; back < 3; back++) table.stepDialModule(2, 2, -1);
        h.assertTrue(page(table) == 0, "back to the first page");
        h.succeed();
    }
}
