package com.radaeli.aeronauticsflybyinstruments.gametest;

import com.mojang.authlib.GameProfile;
import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsNetworkManager;
import com.radaeli.aeronauticsflybyinstruments.avionics.NetworkStatus;
import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import com.radaeli.aeronauticsflybyinstruments.block.ModularTableBaseBlock;
import com.radaeli.aeronauticsflybyinstruments.block.TableHolderBlock;
import com.radaeli.aeronauticsflybyinstruments.network.WireNetwork;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.panel.TablePanel;
import com.radaeli.aeronauticsflybyinstruments.wire.WireNodeBlock;
import com.radaeli.aeronauticsflybyinstruments.wire.WireNodeBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/**
 * Table Holder on real blocks (plan beta.6, 3.2 and 3.3): a T-T-T row over AIR-H-AIR or STONE-H-STONE on the floor, a
 * wall and the ceiling falls as the plan says when the holder is broken, with clean drops, and one Wire Connector on
 * the holder puts all three tables on the network of an Avionics Computer.
 */
@GameTestHolder("aeronautics_fly_by_instruments")
@PrefixGameTestTemplate(false)
public final class TableHolderGameTests {
    /** Three tables in a row (east to west order does not matter) and what holds each one. */
    private record Row(GameTestHelper h, Direction facing, BlockPos holder, BlockPos[] tables, BlockPos[] supports) {
        ModularTableBlockEntity table(int i) {
            return (ModularTableBlockEntity) h.getLevel().getBlockEntity(tables[i]);
        }

        boolean standing(int i) {
            return h.getLevel().getBlockState(tables[i]).getBlock() instanceof ModularTableBaseBlock;
        }

        /** Items of one kind lying around the row, with the visual variant (null: none, "*": any). */
        int items(net.minecraft.world.item.Item item, String variant) {
            var box = new AABB(Vec3.atLowerCornerOf(tables[0]), Vec3.atLowerCornerOf(tables[2])).inflate(4);
            int count = 0;
            for (var entity : h.getLevel().getEntitiesOfClass(ItemEntity.class, box)) {
                var stack = entity.getItem();
                if (!stack.is(item)) continue;
                var look = stack.get(ModBlocks.MODULE_VARIANT.get());
                if (variant == null ? look == null : variant.equals("*") || variant.equals(look)) count += stack.getCount();
            }
            return count;
        }
    }

    /** T-T-T along the east axis around (3,3,3) on {@code facing}; the centre table is on the holder. */
    private static Row row(GameTestHelper h, Direction facing, BlockState sideSupport) {
        var level = h.getLevel();
        BlockPos centre = h.absolutePos(new BlockPos(3, 3, 3));
        var tables = new BlockPos[3];
        var supports = new BlockPos[3];
        for (int i = 0; i < 3; i++) {
            tables[i] = centre.relative(Direction.EAST, i - 1);
            supports[i] = tables[i].relative(facing.getOpposite());
        }
        level.setBlockAndUpdate(supports[1], ModBlocks.TABLE_HOLDER.get().defaultBlockState()
                .setValue(TableHolderBlock.FACING, facing));
        if (sideSupport != null) {
            level.setBlockAndUpdate(supports[0], sideSupport);
            level.setBlockAndUpdate(supports[2], sideSupport);
        }
        var table = ModBlocks.MODULAR_TABLE_BASE.get().defaultBlockState().setValue(ModularTableBaseBlock.FACING, facing);
        // The held table first, the rest hang from it.
        level.setBlockAndUpdate(tables[1], table);
        level.setBlockAndUpdate(tables[0], table);
        level.setBlockAndUpdate(tables[2], table);
        return new Row(h, facing, supports[1], tables, supports);
    }

    /** A lamp in every table (the left one in the jewel look) and a long lamp running from the centre into the right table. */
    private static void fit(Row row) {
        for (int i = 0; i < 3; i++) row.h.assertTrue(row.table(i).placeLamp(0, 1), "lamp in table " + i);
        row.h.assertTrue(row.table(0).setModuleVariant(0, 1, "jewel"), "jewel look");
        row.h.assertTrue(row.table(1).placeSpanning("lamp_2x1", 2, 0, 2, 1, null), "long lamp across two tables");
        row.h.assertTrue(row.table(1).setModuleVariant(2, 0, "annunciator"), "annunciator look");
    }

    /** On the floor in front of the player: upright when standing, turned to the player when sneaking. */
    @GameTest(template = "empty")
    public static void sneakingPlacesTheHolderFacingThePlayer(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos floor = h.absolutePos(new BlockPos(3, 1, 3));
        level.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "holder-test"));
        player.setGameMode(GameType.CREATIVE);
        player.setPos(Vec3.atBottomCenterOf(floor.offset(0, 1, 2)));
        player.setYRot(Direction.NORTH.toYRot());
        player.setXRot(40);
        for (boolean sneaking : new boolean[]{false, true}) {
            player.setShiftKeyDown(sneaking);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.TABLE_HOLDER.get()));
            player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(floor).add(0, .5, 0), Direction.UP, floor, false));
            var placed = level.getBlockState(floor.above());
            h.assertTrue(placed.is(ModBlocks.TABLE_HOLDER.get()), "holder placed");
            h.assertTrue(placed.getValue(TableHolderBlock.FACING) == (sneaking ? Direction.SOUTH : Direction.UP),
                    "sneaking " + sneaking + ": " + placed);
            level.removeBlock(floor.above(), false);
        }
        player.setShiftKeyDown(false);
        h.succeed();
    }

    /** Every block of the mod has a weight of its own on a Sable aircraft. */
    @GameTest(template = "empty")
    public static void everyBlockHasAWeight(GameTestHelper h) {
        var tags = new java.util.LinkedHashMap<String, Double>();
        tags.put("normal", 1.0);
        tags.put("light", .5);
        tags.put("super_light", .25);
        for (var block : net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
            var id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block);
            if (!id.getNamespace().equals("aeronautics_fly_by_instruments")) continue;
            var state = block.defaultBlockState();
            var weights = tags.entrySet().stream().filter(tag -> state.is(net.minecraft.tags.TagKey.create(
                    net.minecraft.core.registries.Registries.BLOCK,
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("sable", tag.getKey())))).toList();
            h.assertTrue(weights.size() == 1, id + " has one weight tag: " + weights);
            double mass = dev.ryanhcode.sable.physics.config.block_properties.PhysicsBlockPropertyHelper
                    .getMass(h.getLevel(), h.absolutePos(BlockPos.ZERO), state);
            h.assertTrue(Math.abs(mass - weights.getFirst().getValue()) < 1e-6, id + " weighs " + mass);
        }
        h.succeed();
    }

    private static void overAir(GameTestHelper h, Direction facing) {
        var row = row(h, facing, null);
        for (int i = 0; i < 3; i++) h.assertTrue(row.standing(i), "table " + i + " stands on " + facing);
        fit(row);
        h.getLevel().destroyBlock(row.holder, true);
        for (int i = 0; i < 3; i++) h.assertTrue(!row.standing(i), "table " + i + " fell with the holder on " + facing);
        h.assertTrue(row.items(ModBlocks.MODULAR_TABLE_BASE_ITEM.get(), "*") == 3, "three tables dropped");
        h.assertTrue(row.items(ModBlocks.LAMP_MODULE.get(), null) == 2, "two plain lamps dropped, got "
                + row.items(ModBlocks.LAMP_MODULE.get(), null));
        h.assertTrue(row.items(ModBlocks.LAMP_MODULE.get(), "jewel") == 1, "the jewel lamp keeps its look");
        h.assertTrue(row.items(ModBlocks.LAMP_MODULE_2X1.get(), "annunciator") == 1,
                "the long lamp that crossed two tables is dropped once, with its look");
        h.assertTrue(row.items(ModBlocks.LAMP_MODULE_2X1.get(), "*") == 1, "and only once");
        h.succeed();
    }

    private static void betweenStone(GameTestHelper h, Direction facing) {
        var row = row(h, facing, Blocks.STONE.defaultBlockState());
        for (int i = 0; i < 3; i++) h.assertTrue(row.standing(i), "table " + i + " stands on " + facing);
        fit(row);
        h.getLevel().destroyBlock(row.holder, true);
        h.assertTrue(!row.standing(1), "the held table fell on " + facing);
        h.assertTrue(row.standing(0) && row.standing(2), "the tables over stone stay on " + facing);
        h.assertTrue(row.items(ModBlocks.MODULAR_TABLE_BASE_ITEM.get(), "*") == 1, "only the centre table dropped");
        // The long lamp lost the cells it covered in the right table: it drops, the others stay.
        h.assertTrue(row.items(ModBlocks.LAMP_MODULE.get(), "*") == 1, "the lamp of the centre table dropped");
        h.assertTrue(row.items(ModBlocks.LAMP_MODULE_2X1.get(), "annunciator") == 1, "the long lamp dropped with its look");
        h.assertTrue(row.table(0).grid().modules().size() == 1 && row.table(2).grid().modules().size() == 1,
                "the side tables keep their own lamps");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void holderOverAirDropsTheWholePanelOnTheFloor(GameTestHelper h) { overAir(h, Direction.UP); }

    @GameTest(template = "empty")
    public static void holderOverAirDropsTheWholePanelOnAWall(GameTestHelper h) { overAir(h, Direction.NORTH); }

    @GameTest(template = "empty")
    public static void holderOverAirDropsTheWholePanelOnTheCeiling(GameTestHelper h) { overAir(h, Direction.DOWN); }

    @GameTest(template = "empty")
    public static void holderBetweenStoneDropsOnlyTheCentreOnTheFloor(GameTestHelper h) { betweenStone(h, Direction.UP); }

    @GameTest(template = "empty")
    public static void holderBetweenStoneDropsOnlyTheCentreOnAWall(GameTestHelper h) { betweenStone(h, Direction.NORTH); }

    @GameTest(template = "empty")
    public static void holderBetweenStoneDropsOnlyTheCentreOnTheCeiling(GameTestHelper h) { betweenStone(h, Direction.DOWN); }

    @GameTest(template = "empty")
    public static void rotatingTheHolderWithTheWrenchDropsTheTableItNoLongerHolds(GameTestHelper h) {
        var row = row(h, Direction.UP, null);
        var player = player(h);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM
                .get(net.minecraft.resources.ResourceLocation.parse("create:wrench"))));
        // Clicking a side face turns the pedestal out from under the table.
        var hit = new BlockHitResult(Vec3.atCenterOf(row.holder), Direction.NORTH, row.holder, false);
        ((TableHolderBlock) h.getLevel().getBlockState(row.holder).getBlock()).onWrenched(
                h.getLevel().getBlockState(row.holder), new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        h.assertTrue(h.getLevel().getBlockState(row.holder).getValue(TableHolderBlock.FACING) != Direction.UP, "turned");
        h.assertTrue(!row.standing(0) && !row.standing(1) && !row.standing(2), "nothing holds the panel any more");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void extendingFromTheSideEdgeOverAirKeepsTheFaceAndHangs(GameTestHelper h) {
        var row = row(h, Direction.UP, null);
        var player = player(h);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.MODULAR_TABLE_BASE_ITEM.get(), 4));
        // The side edge of the right table, from the east.
        var edge = row.tables[2];
        var hit = new BlockHitResult(Vec3.atCenterOf(edge).add(.5, -.3, 0), Direction.EAST, edge, false);
        var result = player.gameMode.useItemOn(player, h.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        BlockPos placed = edge.east();
        h.assertTrue(result.consumesAction(), "the click was accepted");
        h.assertTrue(h.getLevel().getBlockState(placed).getBlock() instanceof ModularTableBaseBlock table
                && h.getLevel().getBlockState(placed).getValue(ModularTableBaseBlock.FACING) == Direction.UP,
                "the new table keeps the face of the one clicked");
        // Two tables out: still joined to the held one.
        var far = new BlockHitResult(Vec3.atCenterOf(placed).add(.5, -.3, 0), Direction.EAST, placed, false);
        player.gameMode.useItemOn(player, h.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, far);
        h.assertTrue(h.getLevel().getBlockState(placed.east()).getBlock() instanceof ModularTableBaseBlock,
                "and again, still hanging from the holder");
        // A table beside nothing that hangs is not placed over air.
        var lone = h.absolutePos(new BlockPos(6, 6, 6));
        h.getLevel().setBlockAndUpdate(lone.below(), Blocks.STONE.defaultBlockState());
        var onStone = new BlockHitResult(Vec3.atCenterOf(lone.below()).add(0, .5, 0), Direction.UP, lone.below(), false);
        player.gameMode.useItemOn(player, h.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, onStone);
        h.assertTrue(h.getLevel().getBlockState(lone).getBlock() instanceof ModularTableBaseBlock, "tables still go on solid blocks");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void theHolderGoesUnderAHangingTableAndPointsAtIt(GameTestHelper h) {
        var row = row(h, Direction.UP, null);
        var player = player(h);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.TABLE_HOLDER_ITEM.get(), 4));
        // The underside of the left table, which has nothing under it.
        var hit = new BlockHitResult(Vec3.atCenterOf(row.tables[0]).add(0, -.5, 0), Direction.DOWN, row.tables[0], false);
        player.gameMode.useItemOn(player, h.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        var placed = h.getLevel().getBlockState(row.supports[0]);
        h.assertTrue(placed.is(ModBlocks.TABLE_HOLDER.get()) && placed.getValue(TableHolderBlock.FACING) == Direction.UP,
                "the new holder carries the table above it");
        h.assertTrue(TableHolderBlock.resolveMountedTable(h.getLevel(), row.supports[0]) != null, "and holds it");
        // The first holder is not alone now: the second one carries the whole row, the centre table included.
        h.getLevel().destroyBlock(row.holder, true);
        h.assertTrue(row.standing(0) && row.standing(1) && row.standing(2), "the panel hangs from the second holder");
        h.getLevel().destroyBlock(row.supports[0], true);
        h.assertTrue(!row.standing(0) && !row.standing(1) && !row.standing(2), "and falls with it");
        h.succeed();
    }

    // --- Network ---------------------------------------------------------------------------

    /** A cable from a connector on the holder to a connector on an Avionics Computer, as a player lays it. */
    private static BlockPos[] wire(GameTestHelper h, Row row, FakePlayer player) {
        var level = h.getLevel();
        Direction face = row.facing.getAxis() == Direction.Axis.Y ? Direction.SOUTH : Direction.DOWN;
        BlockPos onHolder = row.holder.relative(face);
        BlockPos computer = h.absolutePos(new BlockPos(6, 2, 6)), onComputer = computer.north();
        level.setBlockAndUpdate(computer, ModBlocks.AVIONICS_COMPUTER.get().defaultBlockState());
        level.setBlockAndUpdate(onComputer, ModBlocks.WIRE_CONNECTOR.get().defaultBlockState()
                .setValue(WireNodeBlock.FACING, Direction.NORTH));
        level.setBlockAndUpdate(onHolder, ModBlocks.WIRE_CONNECTOR.get().defaultBlockState()
                .setValue(WireNodeBlock.FACING, face));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.AVIONICS_WIRE.get(), 16));
        for (BlockPos end : new BlockPos[]{onHolder, onComputer}) {
            var hit = new BlockHitResult(Vec3.atCenterOf(end), Direction.UP, end, false);
            var result = player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
            h.assertTrue(result.consumesAction(), "wire click accepted at " + end);
        }
        h.assertTrue(((WireNodeBlockEntity) level.getBlockEntity(onHolder)).routes().size() == 1, "the wire ends on the holder");
        return new BlockPos[]{onHolder, computer};
    }

    private static void oneWireFeedsThePanel(GameTestHelper h, Direction facing) {
        var level = h.getLevel();
        var row = row(h, facing, null);
        fit(row);
        var player = player(h);
        var wired = wire(h, row, player);
        h.runAfterDelay(3, () -> {
            for (int i = 0; i < 3; i++) {
                var table = row.table(i);
                var source = ModularTableBlockEntity.connectedSource(level, TablePanel.of(table));
                h.assertTrue(source.topology().status() == NetworkStatus.CONNECTED, "table " + i + " panel is connected on " + facing);
                h.assertTrue(source.topology().devices().stream().anyMatch(device -> device.type().equals("avionics_computer")),
                        "table " + i + " sees the computer");
                h.assertTrue(source.topology().endpointCount() == 1,
                        "the computer is the only device: the holder is none, got " + source.topology().endpointCount());
            }
            h.assertTrue(AvionicsNetworkManager.snapshot(level, row.tables[1]).status() == NetworkStatus.CONNECTED,
                    "the held table finds the network itself");
            h.assertTrue(AvionicsNetworkManager.snapshot(level, row.tables[0]).status() == NetworkStatus.CONNECTED,
                    "an end table has no cable of its own: the panel carries the network to it");

            var fromComputer = AvionicsNetworkManager.snapshot(level, wired[1]);
            h.assertTrue(fromComputer.devices().stream().filter(device -> device.type().equals("modular_table")).count() == 1,
                    "the computer sees the table on the holder: " + fromComputer.devices());
            var panelDevices = AvionicsNetworkManager.withJoinedTables(level, wired[1], fromComputer.devices()).stream()
                    .filter(device -> device.type().equals("modular_table")).count();
            h.assertTrue(panelDevices == 3, "one wire on the holder reaches all three tables, got " + panelDevices);

            var node = (WireNodeBlockEntity) level.getBlockEntity(wired[0]);
            h.assertTrue(WireNetwork.hostIsDevice(level, node), "the Wiring View marks a holder with a table as connected");
            var onHolder = AvionicsNetworkManager.connectorSnapshot(level, wired[0]);
            h.assertTrue(onHolder.status() == NetworkStatus.CONNECTED && onHolder.endpointCount() == 2,
                    "the connector sees the computer and the table, not the holder: " + onHolder.endpointCount());

            // Without the tables the holder is a mount with nothing on it: no device, nothing connected.
            for (var pos : row.tables) level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            h.runAfterDelay(3, () -> {
                h.assertTrue(!WireNetwork.hostIsDevice(level, node), "an empty holder is not a device");
                h.assertTrue(AvionicsNetworkManager.connectorSnapshot(level, wired[0]).endpointCount() == 1,
                        "only the computer is left on the network of the empty holder");
                h.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void oneWireOnTheHolderFeedsTheWholePanelOnTheFloor(GameTestHelper h) {
        oneWireFeedsThePanel(h, Direction.UP);
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void oneWireOnTheHolderFeedsTheWholePanelOnAWall(GameTestHelper h) {
        oneWireFeedsThePanel(h, Direction.NORTH);
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void oneWireOnTheHolderFeedsTheWholePanelOnTheCeiling(GameTestHelper h) {
        oneWireFeedsThePanel(h, Direction.DOWN);
    }

    /** A cable run from the other side of a wired holder to a second holder and table puts them on the network. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aSecondHolderWiredFromTheOtherSideOfTheFirstIsOnTheNetwork(GameTestHelper h) {
        var level = h.getLevel();
        var row = row(h, Direction.UP, null);
        var player = player(h);
        var wired = wire(h, row, player);
        BlockPos holder = h.absolutePos(new BlockPos(1, 2, 0)), table = holder.above();
        BlockPos out = row.holder.north(), in = holder.south();
        level.setBlockAndUpdate(holder, ModBlocks.TABLE_HOLDER.get().defaultBlockState()
                .setValue(TableHolderBlock.FACING, Direction.UP));
        level.setBlockAndUpdate(table, ModBlocks.MODULAR_TABLE_BASE.get().defaultBlockState()
                .setValue(ModularTableBaseBlock.FACING, Direction.UP));
        level.setBlockAndUpdate(out, ModBlocks.WIRE_CONNECTOR.get().defaultBlockState()
                .setValue(WireNodeBlock.FACING, Direction.NORTH));
        level.setBlockAndUpdate(in, ModBlocks.WIRE_CONNECTOR.get().defaultBlockState()
                .setValue(WireNodeBlock.FACING, Direction.SOUTH));
        for (BlockPos end : new BlockPos[]{out, in}) {
            var hit = new BlockHitResult(Vec3.atCenterOf(end), Direction.UP, end, false);
            var result = player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
            h.assertTrue(result.consumesAction(), "wire click accepted at " + end);
        }
        h.runAfterDelay(3, () -> {
            var fromSecond = AvionicsNetworkManager.snapshot(level, table);
            h.assertTrue(fromSecond.devices().stream().anyMatch(device -> device.type().equals("avionics_computer")),
                    "the second table sees the computer: " + fromSecond);
            var fromComputer = AvionicsNetworkManager.snapshot(level, wired[1]);
            h.assertTrue(fromComputer.devices().stream().filter(device -> device.type().equals("modular_table")).count() == 2,
                    "the computer sees both held tables: " + fromComputer.devices());
            h.succeed();
        });
    }

    private static FakePlayer player(GameTestHelper h) {
        var player = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "holder-test"));
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(h.absolutePos(new BlockPos(3, 3, 5)).getCenter());
        return player;
    }
}
