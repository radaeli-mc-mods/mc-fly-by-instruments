package com.radaeli.aeronauticsflybyinstruments.gametest;

import com.mojang.authlib.GameProfile;
import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsNetworkManager;
import com.radaeli.aeronauticsflybyinstruments.avionics.NetworkStatus;
import com.radaeli.aeronauticsflybyinstruments.block.CopycatPart;
import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import com.radaeli.aeronauticsflybyinstruments.block.ModularTableBaseBlock;
import com.radaeli.aeronauticsflybyinstruments.block.TableHolderBlock;
import com.radaeli.aeronauticsflybyinstruments.integration.TablePeripheral;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemProbeBlock;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemProbeBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.wire.WireNodeBlock;
import com.radaeli.aeronauticsflybyinstruments.wire.WireNodeBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/**
 * Copycat Modular Table on real blocks (plan beta.6, 2.1-2.3): dressing the rim and the top with blocks, stripping one
 * part with the wrench without touching the modules, the drops when it is broken, a mixed copycat + normal row on a
 * Table Holder, and the acceptance case of the holder's network: one Wire Connector on the holder lights a lamp on a
 * table that has no wire of its own.
 */
@GameTestHolder("aeronautics_fly_by_instruments")
@PrefixGameTestTemplate(false)
public final class CopycatTableGameTests {
    // --- Fixtures --------------------------------------------------------------------------------

    private static FakePlayer newPlayer(GameTestHelper h, GameType mode) {
        var player = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "copycat-test-" + mode));
        player.setGameMode(mode);
        player.setPos(h.absolutePos(new BlockPos(3, 3, 5)).getCenter());
        player.getInventory().clearContent();
        return player;
    }

    private static ItemStack wrench() {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("create:wrench")));
    }

    private static BlockState copycat(Direction facing) {
        return ModBlocks.COPYCAT_MODULAR_TABLE.get().defaultBlockState().setValue(ModularTableBaseBlock.FACING, facing);
    }

    private static BlockState normal(Direction facing) {
        return ModBlocks.MODULAR_TABLE_BASE.get().defaultBlockState().setValue(ModularTableBaseBlock.FACING, facing);
    }

    /** One copycat table on stone, facing up, with a player of the given mode. */
    private record Fixture(GameTestHelper h, BlockPos pos, ModularTableBlockEntity table, FakePlayer player) {
        static Fixture of(GameTestHelper h, GameType mode) {
            BlockPos pos = h.absolutePos(new BlockPos(3, 3, 3));
            h.getLevel().setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
            h.getLevel().setBlockAndUpdate(pos, copycat(Direction.UP));
            return new Fixture(h, pos, (ModularTableBlockEntity) h.getLevel().getBlockEntity(pos), newPlayer(h, mode));
        }

        /** A click on the front face at a panel position (columns/rows 0-1 across the table). */
        BlockHitResult front(double x, double z) {
            return new BlockHitResult(Vec3.atLowerCornerOf(pos).add(PanelCoordinates.fromPanel(Direction.UP,
                    new Vec3(x, 4.0 / 16, z))), Direction.UP, pos, false);
        }

        /** A click on the table's side face (the rim, whatever the point). */
        BlockHitResult side() {
            return new BlockHitResult(Vec3.atLowerCornerOf(pos).add(.5, 2.0 / 16, 0), Direction.NORTH, pos, false);
        }

        BlockHitResult cell(int column, int row) {
            return new BlockHitResult(Vec3.atLowerCornerOf(pos).add(PanelCoordinates.fromPanel(Direction.UP,
                    new Vec3((column + .5) / 3, 5.0 / 16, (row + .5) / 3))), Direction.UP, pos, false);
        }

        void use(ItemStack held, BlockHitResult hit) {
            player.setItemInHand(InteractionHand.MAIN_HAND, held);
            player.gameMode.useItemOn(player, h.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        }

        int carried(Item item) {
            int count = 0;
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                var stack = player.getInventory().getItem(i);
                if (stack.is(item)) count += stack.getCount();
            }
            return count;
        }

        int lying(Item item) {
            return dropped(h, pos, item);
        }
    }

    private static int dropped(GameTestHelper h, BlockPos around, Item item) {
        int count = 0;
        for (var entity : h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(around).inflate(6))) {
            if (entity.getItem().is(item)) count += entity.getItem().getCount();
        }
        return count;
    }

    // --- Dressing and stripping ---------------------------------------------------------------------

    @GameTest(template = "empty")
    public static void twoMaterialsGoOnTheTopAndTheRimAndTheBlockIsNotPlaced(GameTestHelper h) {
        var f = Fixture.of(h, GameType.SURVIVAL);
        f.use(new ItemStack(Items.STONE_BRICKS), f.front(.5, .5));
        h.assertTrue(f.table.copycat().material(CopycatPart.TOP) == Blocks.STONE_BRICKS.defaultBlockState(),
                "the middle takes the block as top");
        h.assertTrue(f.table.copycat().material(CopycatPart.RIM) == null, "the rim is still bare");
        h.assertTrue(f.carried(Items.STONE_BRICKS) == 0, "the held stack was the only one");
        h.assertTrue(h.getLevel().getBlockState(f.pos.above()).isAir() && h.getLevel().getBlockState(f.pos.relative(Direction.NORTH)).isAir(),
                "the block was not placed against the table");
        // The edge strip of a table with no neighbour is rim.
        f.use(new ItemStack(Items.OAK_PLANKS), f.front(.5, .5 / 16));
        h.assertTrue(f.table.copycat().material(CopycatPart.RIM) == Blocks.OAK_PLANKS.defaultBlockState(), "the free edge takes the rim");
        h.assertTrue(f.table.copycat().material(CopycatPart.TOP) == Blocks.STONE_BRICKS.defaultBlockState(), "and leaves the top");
        // The sides are rim too, and a different block replaces the old one, giving it back.
        f.use(new ItemStack(Items.DIRT), f.side());
        h.assertTrue(f.table.copycat().material(CopycatPart.RIM) == Blocks.DIRT.defaultBlockState(), "a side click is the rim");
        h.assertTrue(f.carried(Items.OAK_PLANKS) == 1, "the replaced rim block came back");
        // The same block again costs nothing and changes nothing.
        var again = new ItemStack(Items.DIRT, 4);
        f.use(again, f.side());
        h.assertTrue(again.getCount() == 4 && f.carried(Items.DIRT) == 4, "same material: nothing spent, nothing given back");
        // The saved table round trips both parts and their items.
        var tag = f.table.saveWithoutMetadata(h.getLevel().registryAccess());
        h.assertTrue(tag.contains("CopycatRim") && tag.contains("CopycatTop") && tag.contains("CopycatRimItem")
                && tag.contains("CopycatTopItem"), "both parts are in the update tag");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void survivalSpendsOneBlockAndTheAdventurerSpendsNone(GameTestHelper h) {
        var f = Fixture.of(h, GameType.SURVIVAL);
        var stack = new ItemStack(Items.GLASS, 5);
        f.use(stack, f.front(.5, .5));
        h.assertTrue(stack.getCount() == 4, "one block spent, got " + stack.getCount());
        var adventure = newPlayer(h, GameType.ADVENTURE);
        var held = new ItemStack(Items.STONE, 3);
        adventure.setItemInHand(InteractionHand.MAIN_HAND, held);
        adventure.gameMode.useItemOn(adventure, h.getLevel(), held, InteractionHand.MAIN_HAND, f.front(.5, .5));
        h.assertTrue(f.table.copycat().material(CopycatPart.TOP) == Blocks.GLASS.defaultBlockState() && held.getCount() == 3,
                "adventure mode cannot dress the table");
        var creative = Fixture.of(h, GameType.CREATIVE);
        var infinite = new ItemStack(Items.STONE, 1);
        creative.use(infinite, creative.front(.5, .5));
        h.assertTrue(infinite.getCount() == 1 && creative.table.copycat().material(CopycatPart.TOP) == Blocks.STONE.defaultBlockState(),
                "creative applies without spending");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void refusedItemsFallThroughToTheirOwnUse(GameTestHelper h) {
        var f = Fixture.of(h, GameType.SURVIVAL);
        f.use(new ItemStack(Items.STONE_SLAB), f.front(.5, .5));
        f.use(new ItemStack(Items.CHEST), f.front(.5, .5));
        f.use(new ItemStack(ModBlocks.COPYCAT_MODULAR_TABLE_ITEM.get()), f.front(.5, .5));
        f.use(new ItemStack(Items.STICK), f.front(.5, .5));
        h.assertTrue(f.table.copycat().isEmpty(), "slabs, block entities, the table itself and sticks are no material");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aModuleUnderTheCursorAlwaysWinsOverTheMaterials(GameTestHelper h) {
        var f = Fixture.of(h, GameType.SURVIVAL);
        h.assertTrue(f.table.placeLamp(0, 0), "lamp");
        h.assertTrue(f.table.placeBuzzer(2, 2), "buzzer");
        var held = new ItemStack(Items.STONE, 4);
        f.use(held, f.cell(0, 0));
        h.assertTrue(f.table.copycat().isEmpty() && held.getCount() == 4, "a block pressed on a module dresses nothing");
        f.use(held, f.cell(2, 2));
        h.assertTrue(f.table.copycat().isEmpty() && held.getCount() == 4, "nor does it on the other module");
        f.use(held, f.cell(1, 1));
        h.assertTrue(f.table.copycat().material(CopycatPart.TOP) != null, "the free cell next to them does");
        // The wrench on a module removes the module and leaves the materials alone.
        f.use(wrench(), f.cell(0, 0));
        h.assertTrue(f.table.grid().at(0, 0).isEmpty() && f.carried(ModBlocks.LAMP_MODULE.get()) == 1, "the lamp came off");
        h.assertTrue(f.table.copycat().material(CopycatPart.TOP) != null, "and the top stayed dressed");
        h.assertTrue(f.table.grid().at(2, 2).isPresent(), "the other module stayed");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void theWrenchStripsOnlyTheAimedPartAndKeepsEveryModule(GameTestHelper h) {
        var f = Fixture.of(h, GameType.SURVIVAL);
        h.assertTrue(f.table.placeLamp(0, 0) && f.table.placeSwitch(2, 0), "modules");
        f.use(new ItemStack(Items.STONE_BRICKS), f.front(.5, .5));
        f.use(new ItemStack(Items.OAK_PLANKS), f.side());
        // Wrench on the middle strips the top and gives its block back.
        f.use(wrench(), f.cell(1, 1));
        h.assertTrue(f.table.copycat().material(CopycatPart.TOP) == null && f.carried(Items.STONE_BRICKS) == 1,
                "the top is bare and its block is back");
        h.assertTrue(f.table.copycat().material(CopycatPart.RIM) == Blocks.OAK_PLANKS.defaultBlockState(), "the rim is untouched");
        h.assertTrue(f.table.grid().modules().size() == 2, "both modules stayed");
        // Wrench on a bare part does nothing.
        f.use(wrench(), f.cell(1, 1));
        h.assertTrue(f.table.copycat().material(CopycatPart.RIM) != null && f.table.grid().modules().size() == 2,
                "stripping a bare part changes nothing");
        // Wrench on the side strips the rim.
        f.use(wrench(), f.side());
        h.assertTrue(f.table.copycat().isEmpty() && f.carried(Items.OAK_PLANKS) == 1, "the rim is bare and its block is back");
        h.assertTrue(f.table.grid().modules().size() == 2, "modules stayed through both");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void breakingDropsTheTableTheModulesAndBothBlocks(GameTestHelper h) {
        var f = Fixture.of(h, GameType.SURVIVAL);
        h.assertTrue(f.table.placeLamp(0, 0) && f.table.placeBuzzer(1, 0), "modules");
        h.assertTrue(f.table.setModuleVariant(0, 0, "jewel"), "variant");
        f.use(new ItemStack(Items.STONE_BRICKS), f.front(.5, .5));
        f.use(new ItemStack(Items.OAK_PLANKS), f.side());
        h.getLevel().destroyBlock(f.pos, true);
        h.assertTrue(f.lying(ModBlocks.COPYCAT_MODULAR_TABLE_ITEM.get()) == 1, "the table drops itself");
        h.assertTrue(f.lying(ModBlocks.MODULAR_TABLE_BASE_ITEM.get()) == 0, "and not a normal table");
        h.assertTrue(f.lying(ModBlocks.LAMP_MODULE.get()) == 1 && f.lying(ModBlocks.BUZZER_MODULE.get()) == 1, "both modules");
        h.assertTrue(f.lying(Items.STONE_BRICKS) == 1 && f.lying(Items.OAK_PLANKS) == 1, "and both material items");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aCreativePlayerBreakingItGetsNoBlocksBack(GameTestHelper h) {
        var f = Fixture.of(h, GameType.CREATIVE);
        f.use(new ItemStack(Items.STONE), f.front(.5, .5));
        f.use(new ItemStack(Items.DIRT), f.side());
        h.assertTrue(f.table.copycat().rimMaterial() != null && f.table.copycat().topMaterial() != null, "dressed");
        h.assertTrue(f.player.gameMode.destroyBlock(f.pos), "broken");
        h.assertTrue(f.lying(Items.STONE) == 0 && f.lying(Items.DIRT) == 0, "what creative spent was never real");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void pickingTheTableUpWithTheWrenchKeepsEverything(GameTestHelper h) {
        var f = Fixture.of(h, GameType.SURVIVAL);
        h.assertTrue(f.table.placeLamp(0, 0), "a module");
        f.use(new ItemStack(Items.STONE_BRICKS), f.front(.5, .5));
        f.use(new ItemStack(Items.OAK_PLANKS), f.side());
        f.player.setItemInHand(InteractionHand.MAIN_HAND, wrench());
        f.player.setShiftKeyDown(true);
        var state = h.getLevel().getBlockState(f.pos);
        ((ModularTableBaseBlock) state.getBlock()).onSneakWrenched(state,
                new UseOnContext(f.player, InteractionHand.MAIN_HAND, f.front(.5, .5)));
        h.assertTrue(h.getLevel().getBlockState(f.pos).isAir(), "picked up");
        h.assertTrue(f.carried(ModBlocks.COPYCAT_MODULAR_TABLE_ITEM.get()) == 1, "the table is in the inventory");
        h.assertTrue(f.lying(Items.STONE_BRICKS) == 1 && f.lying(Items.OAK_PLANKS) == 1, "both blocks are returned");
        h.assertTrue(f.lying(ModBlocks.LAMP_MODULE.get()) == 1, "and the module");
        h.succeed();
    }

    // --- Joined panels ---------------------------------------------------------------------------

    @GameTest(template = "empty")
    public static void theRimOfAJoinedEdgeIsTheTopAndOnlyFreeEdgesAreRim(GameTestHelper h) {
        BlockPos pos = h.absolutePos(new BlockPos(3, 3, 3));
        h.getLevel().setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        h.getLevel().setBlockAndUpdate(pos.below().east(), Blocks.STONE.defaultBlockState());
        h.getLevel().setBlockAndUpdate(pos, copycat(Direction.UP));
        h.getLevel().setBlockAndUpdate(pos.east(), normal(Direction.UP));
        var table = (ModularTableBlockEntity) h.getLevel().getBlockEntity(pos);
        // East strip (+x) is joined to the normal table; west and north are free.
        BlockHitResult eastStrip = new BlockHitResult(Vec3.atLowerCornerOf(pos).add(15.5 / 16, 4.0 / 16, .5), Direction.UP, pos, false);
        BlockHitResult westStrip = new BlockHitResult(Vec3.atLowerCornerOf(pos).add(.5 / 16, 4.0 / 16, .5), Direction.UP, pos, false);
        BlockHitResult northEastCorner = new BlockHitResult(Vec3.atLowerCornerOf(pos).add(15.5 / 16, 4.0 / 16, .5 / 16), Direction.UP, pos, false);
        h.assertTrue(com.radaeli.aeronauticsflybyinstruments.block.CopycatModularTableBlock.zone(table, eastStrip) == CopycatPart.TOP,
                "no rim where a table joins");
        h.assertTrue(com.radaeli.aeronauticsflybyinstruments.block.CopycatModularTableBlock.zone(table, westStrip) == CopycatPart.RIM, "free edge");
        h.assertTrue(com.radaeli.aeronauticsflybyinstruments.block.CopycatModularTableBlock.zone(table, northEastCorner) == CopycatPart.RIM,
                "a corner with one joined edge stays rim");
        // The normal table next door is not dressable: a block clicked on it is not taken.
        var player = newPlayer(h, GameType.SURVIVAL);
        var held = new ItemStack(Items.STONE, 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        var onNormal = new BlockHitResult(Vec3.atLowerCornerOf(pos.east()).add(.5, 4.0 / 16, .5), Direction.UP, pos.east(), false);
        player.gameMode.useItemOn(player, h.getLevel(), held, InteractionHand.MAIN_HAND, onNormal);
        h.assertTrue(((ModularTableBlockEntity) h.getLevel().getBlockEntity(pos.east())).copycat().isEmpty(), "a normal table takes no material");
        h.succeed();
    }

    /** T-T-T along the east axis around (3,3,3); {@code kinds}: 'c' copycat, 'n' normal; the centre is on the holder. */
    private record Row(GameTestHelper h, Direction facing, BlockPos holder, BlockPos[] tables, BlockPos[] supports) {
        ModularTableBlockEntity table(int i) {
            return (ModularTableBlockEntity) h.getLevel().getBlockEntity(tables[i]);
        }

        boolean standing(int i) {
            return h.getLevel().getBlockState(tables[i]).getBlock() instanceof ModularTableBaseBlock;
        }

        int items(Item item) {
            return dropped(h, tables[1], item);
        }
    }

    private static Row row(GameTestHelper h, Direction facing, String kinds, BlockState sideSupport) {
        var level = h.getLevel();
        BlockPos centre = h.absolutePos(new BlockPos(3, 3, 3));
        var tables = new BlockPos[3];
        var supports = new BlockPos[3];
        for (int i = 0; i < 3; i++) {
            tables[i] = centre.relative(Direction.EAST, i - 1);
            supports[i] = tables[i].relative(facing.getOpposite());
        }
        level.setBlockAndUpdate(supports[1], ModBlocks.TABLE_HOLDER.get().defaultBlockState().setValue(TableHolderBlock.FACING, facing));
        if (sideSupport != null) {
            level.setBlockAndUpdate(supports[0], sideSupport);
            level.setBlockAndUpdate(supports[2], sideSupport);
        }
        // The held table first, the rest hang from it.
        for (int i : new int[]{1, 0, 2}) {
            level.setBlockAndUpdate(tables[i], kinds.charAt(i) == 'c' ? copycat(facing) : normal(facing));
        }
        return new Row(h, facing, supports[1], tables, supports);
    }

    /** A lamp and a different pair of materials on every copycat of the row. */
    private static void dress(Row row, String kinds) {
        var rim = new Item[]{Items.STONE_BRICKS, Items.OAK_PLANKS, Items.DIRT};
        for (int i = 0; i < 3; i++) {
            row.h.assertTrue(row.table(i).placeLamp(0, 1), "lamp in table " + i);
            if (kinds.charAt(i) != 'c') continue;
            row.table(i).setCopycatMaterial(CopycatPart.RIM, ((net.minecraft.world.item.BlockItem) rim[i]).getBlock().defaultBlockState(),
                    new ItemStack(rim[i]));
            row.table(i).setCopycatMaterial(CopycatPart.TOP, Blocks.GLASS.defaultBlockState(), new ItemStack(Items.GLASS));
        }
    }

    private static void mixedOverAir(GameTestHelper h, Direction facing, String kinds) {
        var row = row(h, facing, kinds, null);
        for (int i = 0; i < 3; i++) h.assertTrue(row.standing(i), "table " + i + " stands on " + facing);
        dress(row, kinds);
        h.getLevel().destroyBlock(row.holder, true);
        for (int i = 0; i < 3; i++) h.assertTrue(!row.standing(i), "table " + i + " fell with the holder on " + facing);
        long copycats = kinds.chars().filter(c -> c == 'c').count();
        h.assertTrue(row.items(ModBlocks.COPYCAT_MODULAR_TABLE_ITEM.get()) == copycats, "copycat tables dropped as copycats: "
                + row.items(ModBlocks.COPYCAT_MODULAR_TABLE_ITEM.get()));
        h.assertTrue(row.items(ModBlocks.MODULAR_TABLE_BASE_ITEM.get()) == 3 - copycats, "normal tables dropped as normal ones");
        h.assertTrue(row.items(ModBlocks.LAMP_MODULE.get()) == 3, "all three lamps dropped");
        h.assertTrue(row.items(Items.GLASS) == copycats, "one top block per copycat");
        h.succeed();
    }

    private static void mixedBetweenStone(GameTestHelper h, Direction facing, String kinds) {
        var row = row(h, facing, kinds, Blocks.STONE.defaultBlockState());
        dress(row, kinds);
        h.getLevel().destroyBlock(row.holder, true);
        h.assertTrue(!row.standing(1), "the held table fell on " + facing);
        h.assertTrue(row.standing(0) && row.standing(2), "the tables over stone stay on " + facing);
        h.assertTrue(row.table(0).grid().modules().size() == 1 && row.table(2).grid().modules().size() == 1, "their lamps stay");
        h.assertTrue(row.items(ModBlocks.LAMP_MODULE.get()) == 1, "only the centre's lamp dropped");
        h.assertTrue(row.table(0).copycat().isEmpty() == (kinds.charAt(0) != 'c'), "the dressed table next to it keeps its materials");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void mixedRowOverAirFallsAsOneOnTheFloor(GameTestHelper h) { mixedOverAir(h, Direction.UP, "cnc"); }

    @GameTest(template = "empty")
    public static void mixedRowOverAirFallsAsOneOnAWall(GameTestHelper h) { mixedOverAir(h, Direction.NORTH, "ncn"); }

    @GameTest(template = "empty")
    public static void mixedRowOverAirFallsAsOneOnTheCeiling(GameTestHelper h) { mixedOverAir(h, Direction.DOWN, "ccn"); }

    @GameTest(template = "empty")
    public static void mixedRowBetweenStoneDropsOnlyTheCentreOnTheFloor(GameTestHelper h) { mixedBetweenStone(h, Direction.UP, "cnc"); }

    @GameTest(template = "empty")
    public static void mixedRowBetweenStoneDropsOnlyTheCentreOnAWall(GameTestHelper h) { mixedBetweenStone(h, Direction.NORTH, "ncn"); }

    @GameTest(template = "empty")
    public static void aCopycatOnTheHolderHoldsANormalRowToo(GameTestHelper h) {
        var row = row(h, Direction.UP, "ncn", null);
        h.assertTrue(row.standing(0) && row.standing(1) && row.standing(2), "a copycat on the holder carries the normal tables joined to it");
        h.assertTrue(TableHolderBlock.resolveMountedTable(h.getLevel(), row.holder) != null, "the holder sees the copycat on it");
        h.succeed();
    }

    // --- Network: one wire on the holder reaches a mixed panel ------------------------------------------

    /**
     * The acceptance case the beta left: a single Wire Connector on a Table Holder links T-T-T (copycat, normal,
     * copycat) to an Avionics Computer; a System Probe on a nearly empty tank raises a warning; a lamp on a table
     * with no wire of its own lights, and a CC:Tweaked computer on an end table reads the network.
     */
    private static void oneWireLightsALampOnAMixedPanel(GameTestHelper h, Direction facing) {
        var level = h.getLevel();
        var row = row(h, facing, "cnc", null);
        for (int i = 0; i < 3; i++) {
            h.assertTrue(row.table(i).placeLamp(0, 1), "lamp in table " + i);
            h.assertTrue(row.table(i).setIndication(0, 1, "system_warning"), "lamp follows systems warnings");
        }
        // A table of its own, with the same lamp and no cable: the control.
        BlockPos lonePos = h.absolutePos(new BlockPos(0, 3, 0));
        level.setBlockAndUpdate(lonePos.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(lonePos, copycat(Direction.UP));
        var lone = (ModularTableBlockEntity) level.getBlockEntity(lonePos);
        h.assertTrue(lone.placeLamp(0, 1) && lone.setIndication(0, 1, "system_warning"), "control lamp");

        // The cable: one connector on the holder, one on the computer, one wire between them.
        Direction face = facing.getAxis() == Direction.Axis.Y ? Direction.SOUTH : Direction.DOWN;
        BlockPos onHolder = row.holder.relative(face);
        BlockPos computer = h.absolutePos(new BlockPos(6, 2, 6)), onComputer = computer.north();
        level.setBlockAndUpdate(computer, ModBlocks.AVIONICS_COMPUTER.get().defaultBlockState());
        level.setBlockAndUpdate(onComputer, ModBlocks.WIRE_CONNECTOR.get().defaultBlockState().setValue(WireNodeBlock.FACING, Direction.NORTH));
        level.setBlockAndUpdate(onHolder, ModBlocks.WIRE_CONNECTOR.get().defaultBlockState().setValue(WireNodeBlock.FACING, face));
        // The sensor: a probe on a Create tank that is nearly empty (a warning), wired to the computer.
        BlockPos tank = h.absolutePos(new BlockPos(6, 2, 1)), probePos = tank.above();
        level.setBlockAndUpdate(tank, com.simibubi.create.AllBlocks.FLUID_TANK.getDefaultState());
        var handler = level.getCapability(Capabilities.FluidHandler.BLOCK, tank, Direction.UP);
        h.assertTrue(handler != null, "tank handler");
        handler.fill(new FluidStack(Fluids.WATER, Math.max(1, handler.getTankCapacity(0) / 100)), IFluidHandler.FluidAction.EXECUTE);
        level.setBlockAndUpdate(probePos, ModBlocks.SYSTEM_PROBE.get().defaultBlockState().setValue(SystemProbeBlock.FACING, Direction.UP));
        var probe = (SystemProbeBlockEntity) level.getBlockEntity(probePos);
        probe.sample();
        h.assertTrue(probe.reading().ok() && probe.severity() == 3, "the probe warns: " + probe.reading() + " severity " + probe.severity());

        var player = newPlayer(h, GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.AVIONICS_WIRE.get(), 32));
        for (BlockPos end : new BlockPos[]{onHolder, onComputer, probePos, onComputer}) {
            var hit = new BlockHitResult(Vec3.atCenterOf(end), Direction.UP, end, false);
            var result = player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
            h.assertTrue(result.consumesAction(), "wire click accepted at " + end);
        }
        h.assertTrue(((WireNodeBlockEntity) level.getBlockEntity(onHolder)).routes().size() == 1, "the wire ends on the holder");

        h.runAfterDelay(60, () -> {
            probe.sample();
            // No table has a wire of its own: only the holder does.
            h.assertTrue(AvionicsNetworkManager.snapshot(level, row.tables[0]).status() == NetworkStatus.CONNECTED,
                    "the panel carries the holder's cable to the end table");
            for (int i = 0; i < 3; i++) {
                var table = row.table(i);
                var lamp = table.grid().at(0, 1).orElseThrow();
                h.assertTrue(table.isModuleActive(lamp) && table.moduleSeverity(lamp) == 3,
                        "the lamp of table " + i + " (" + (i == 1 ? "normal" : "copycat") + ") lights through the holder, severity "
                                + table.moduleSeverity(lamp));
            }
            var loneLamp = lone.grid().at(0, 1).orElseThrow();
            h.assertTrue(!lone.isModuleActive(loneLamp), "a table with no cable stays dark");

            // A CC:Tweaked computer touching an end table reads the same network.
            var signals = new TablePeripheral(row.table(0)).getNetworkSignals();
            h.assertTrue(signals.stream().anyMatch(signal -> "system_probe".equals(signal.get("type"))),
                    "the end table's peripheral sees the probe: " + signals);
            h.assertTrue(signals.stream().anyMatch(signal -> signal.get("channel") instanceof String channel
                    && channel.startsWith("system.")), "and its system channels");
            h.assertTrue(new TablePeripheral(lone).getNetworkSignals().isEmpty(), "the isolated table reads nothing");
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void oneWireOnTheHolderLightsALampOnAMixedPanelOnTheFloor(GameTestHelper h) {
        oneWireLightsALampOnAMixedPanel(h, Direction.UP);
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void oneWireOnTheHolderLightsALampOnAMixedPanelOnAWall(GameTestHelper h) {
        oneWireLightsALampOnAMixedPanel(h, Direction.NORTH);
    }
}
