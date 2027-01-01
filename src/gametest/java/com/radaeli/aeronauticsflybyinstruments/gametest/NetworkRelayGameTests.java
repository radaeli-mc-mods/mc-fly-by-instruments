package com.radaeli.aeronauticsflybyinstruments.gametest;

import com.mojang.authlib.GameProfile;
import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsNetworkManager;
import com.radaeli.aeronauticsflybyinstruments.avionics.NetworkSnapshot;
import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import com.radaeli.aeronauticsflybyinstruments.wire.WireNodeBlock;
import com.radaeli.aeronauticsflybyinstruments.panel.AltitudeModuleData;
import com.radaeli.aeronauticsflybyinstruments.panel.AltitudeModuleFeed;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.sensor.RadarAltimeterBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/** This mod's blocks relay the network: cables on different faces of one of them are the same network. */
@GameTestHolder("aeronautics_fly_by_instruments")
@PrefixGameTestTemplate(false)
public final class NetworkRelayGameTests {
    /**
     * Computer, wired into the west face of {@code relay}; from its top a second wire reaches a Radar Altimeter, which is
     * on the computer's network only when the block {@code passes} it on.
     */
    private static void relay(GameTestHelper h, BlockState relayState, boolean passes, int devicesSeen) {
        var level = h.getLevel();
        var player = player(h);
        BlockPos computer = h.absolutePos(new BlockPos(0, 2, 3));
        BlockPos relay = h.absolutePos(new BlockPos(3, 2, 3));
        BlockPos altimeter = h.absolutePos(new BlockPos(6, 2, 3));
        level.setBlockAndUpdate(computer, ModBlocks.AVIONICS_COMPUTER.get().defaultBlockState());
        level.setBlockAndUpdate(relay, relayState);
        level.setBlockAndUpdate(altimeter, ModBlocks.RADAR_ALTIMETER.get().defaultBlockState());
        BlockPos atComputer = connector(h, computer, Direction.EAST);
        BlockPos in = connector(h, relay, Direction.WEST);
        BlockPos out = connector(h, relay, Direction.UP);
        BlockPos atAltimeter = connector(h, altimeter, Direction.UP);
        wire(h, player, atComputer, in);
        wire(h, player, out, atAltimeter);
        h.runAfterDelay(3, () -> {
            var fromComputer = AvionicsNetworkManager.snapshot(level, computer);
            var fromAltimeter = AvionicsNetworkManager.snapshot(level, altimeter);
            h.assertTrue(fromComputer.endpointCount() == devicesSeen, "devices: " + fromComputer);
            h.assertTrue(sees(fromComputer, "radar_altimeter") == passes, "past the block: " + fromComputer);
            h.assertTrue(sees(fromAltimeter, "avionics_computer") == passes, "and back: " + fromAltimeter);
            if (!passes) {
                h.succeed();
                return;
            }
            // Breaking the second connector splits the branch off again.
            level.destroyBlock(out, false);
            h.runAfterDelay(3, () -> {
                h.assertTrue(!sees(AvionicsNetworkManager.snapshot(level, computer), "radar_altimeter"), "split");
                h.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aTerrainScannerRelaysBetweenItsFaces(GameTestHelper h) {
        relay(h, ModBlocks.TERRAIN_SCANNER.get().defaultBlockState(), true, 2);
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPlainBlockDoesNotRelayBetweenItsConnectors(GameTestHelper h) {
        relay(h, Blocks.STONE.defaultBlockState(), false, 0);
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aDeviceFromAnotherModDoesNotRelay(GameTestHelper h) {
        relay(h, com.simibubi.create.AllBlocks.SPEEDOMETER.getDefaultState(), false, 1);
    }

    /**
     * The sensors enter the computer through its left connector and the panel through the one at its back: the modules
     * of the panel read the Attitude Reference Unit across the computer.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aPanelReadsTheReferenceUnitAcrossTheComputer(GameTestHelper h) {
        var level = h.getLevel();
        var player = player(h);
        BlockPos computer = h.absolutePos(new BlockPos(3, 2, 2));
        BlockPos unit = h.absolutePos(new BlockPos(0, 2, 0));
        BlockPos altimeter = h.absolutePos(new BlockPos(0, 4, 4));
        level.setBlockAndUpdate(altimeter.below(3), Blocks.STONE.defaultBlockState());
        BlockPos tablePos = h.absolutePos(new BlockPos(3, 2, 6));
        var facing = Direction.NORTH;
        level.setBlockAndUpdate(computer, ModBlocks.AVIONICS_COMPUTER.get().defaultBlockState()
                .setValue(com.radaeli.aeronauticsflybyinstruments.block.AvionicsComputerBlock.FACING, facing));
        level.setBlockAndUpdate(unit, ModBlocks.ATTITUDE_REFERENCE_UNIT.get().defaultBlockState());
        level.setBlockAndUpdate(altimeter, ModBlocks.RADAR_ALTIMETER.get().defaultBlockState());
        level.setBlockAndUpdate(tablePos.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(tablePos, ModBlocks.MODULAR_TABLE_BASE.get().defaultBlockState());
        BlockPos left = connector(h, computer, Direction.WEST);
        BlockPos back = connector(h, computer, facing.getOpposite());
        wire(h, player, left, connector(h, unit, Direction.UP));
        wire(h, player, left, connector(h, altimeter, Direction.UP));
        wire(h, player, back, connector(h, tablePos, Direction.NORTH));
        var table = (ModularTableBlockEntity) level.getBlockEntity(tablePos);
        h.assertTrue(table.placeSpanning("altimeter", 0, 0, 1, 1, null), "altimeter module installed");
        h.runAfterDelay(50, () -> {
            var network = AvionicsNetworkManager.snapshot(level, tablePos);
            h.assertTrue(sees(network, "attitude_reference_unit"), "the table sees the unit: " + network);
            h.assertTrue(sees(network, "radar_altimeter"), "and the altimeter: " + network);
            var sample = table.altitudeSample(0, 0);
            h.assertTrue(sample.status() == AltitudeModuleFeed.Status.OK, "the module reads the unit: " + sample);
            h.assertTrue(table.setAltitudeReference(0, 0, AltitudeModuleData.Reference.AGL), "AGL chosen");
            var ground = table.altitudeSample(0, 0);
            double height = ((RadarAltimeterBlockEntity) level.getBlockEntity(altimeter)).reading().value().orElseThrow();
            h.assertTrue(ground.status() == AltitudeModuleFeed.Status.OK && Math.abs(ground.altitude() - height) < 1e-6,
                    "AGL from the Radar Altimeter: " + ground);
            h.succeed();
        });
    }

    private static boolean sees(NetworkSnapshot snapshot, String type) {
        return snapshot.devices().stream().anyMatch(device -> device.type().equals(type));
    }

    private static BlockPos connector(GameTestHelper h, BlockPos host, Direction face) {
        BlockPos pos = host.relative(face);
        h.getLevel().setBlockAndUpdate(pos, ModBlocks.WIRE_CONNECTOR.get().defaultBlockState()
                .setValue(WireNodeBlock.FACING, face));
        return pos;
    }

    private static void wire(GameTestHelper h, FakePlayer player, BlockPos from, BlockPos to) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.AVIONICS_WIRE.get(), 16));
        for (BlockPos end : new BlockPos[]{from, to}) {
            var hit = new BlockHitResult(Vec3.atCenterOf(end), Direction.UP, end, false);
            var result = player.gameMode.useItemOn(player, h.getLevel(), player.getMainHandItem(),
                    InteractionHand.MAIN_HAND, hit);
            h.assertTrue(result.consumesAction(), "wire click accepted at " + end);
        }
    }

    private static FakePlayer player(GameTestHelper h) {
        var player = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "relay-test"));
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(h.absolutePos(new BlockPos(3, 3, 5)).getCenter());
        return player;
    }
}
