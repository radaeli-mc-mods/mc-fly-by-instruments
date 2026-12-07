package com.radaeli.aeronauticsflybyinstruments.gametest;

import com.mojang.authlib.GameProfile;
import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsNetworkManager;
import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import com.radaeli.aeronauticsflybyinstruments.wire.WireNodeBlock;
import com.radaeli.aeronauticsflybyinstruments.wire.WireNodeBlockEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import java.util.UUID;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemProbeBlock;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemProbeBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemProbeReading;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** System Probe on real blocks: a Create Fluid Tank read from every face, and nothing to read on stone. */
@GameTestHolder("aeronautics_fly_by_instruments")
@PrefixGameTestTemplate(false)
public final class SystemsGameTests {
    @GameTest(template = "empty")
    public static void probeReadsACreateTankFromEveryFace(GameTestHelper h) {
        BlockPos tank = h.absolutePos(new BlockPos(3, 3, 3));
        h.getLevel().setBlockAndUpdate(tank, com.simibubi.create.AllBlocks.FLUID_TANK.getDefaultState());
        var handler = h.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, tank, Direction.UP);
        h.assertTrue(handler != null, "the tank exposes a fluid handler");
        int capacity = handler.getTankCapacity(0);
        handler.fill(new FluidStack(Fluids.WATER, capacity / 4), IFluidHandler.FluidAction.EXECUTE);
        for (Direction facing : Direction.values()) {
            BlockPos at = tank.relative(facing);
            h.getLevel().setBlockAndUpdate(at, ModBlocks.SYSTEM_PROBE.get().defaultBlockState()
                    .setValue(SystemProbeBlock.FACING, facing));
            var probe = (SystemProbeBlockEntity) h.getLevel().getBlockEntity(at);
            probe.sample();
            var reading = probe.reading();
            h.assertTrue(reading.ok() && reading.kind() == SystemProbeReading.Kind.FLUID, "reads fluid " + facing);
            h.assertTrue(Math.abs(reading.ratio() - 0.25) < 0.01, "a quarter full " + facing + ": " + reading.ratio());
            h.assertTrue(probe.label().equals("Fuel"), "default fluid label");
            h.assertTrue(probe.outputPower() == SystemProbeBlockEntity.power(reading), "redstone follows " + facing);
            h.assertTrue(probe.outputPower() > 0 && h.getLevel().getSignal(at, facing) == probe.outputPower(),
                    "emits outwards " + facing);
            h.getLevel().removeBlock(at, false);
        }
        h.succeed();
    }

    /** The probe is its own wire connector: a wire from its cap reaches a computer with no Wire Connector on it. */
    @GameTest(template = "empty")
    public static void probeIsItsOwnWireConnector(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos tank = h.absolutePos(new BlockPos(1, 2, 2)), probe = tank.above();
        BlockPos computer = h.absolutePos(new BlockPos(5, 2, 2)), connector = computer.above();
        level.setBlockAndUpdate(tank, com.simibubi.create.AllBlocks.FLUID_TANK.getDefaultState());
        level.setBlockAndUpdate(probe, ModBlocks.SYSTEM_PROBE.get().defaultBlockState());
        level.setBlockAndUpdate(computer, ModBlocks.AVIONICS_COMPUTER.get().defaultBlockState());
        level.setBlockAndUpdate(connector, ModBlocks.WIRE_CONNECTOR.get().defaultBlockState()
                .setValue(WireNodeBlock.FACING, Direction.UP));
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "probe-wire-test"));
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(Vec3.atCenterOf(probe));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.AVIONICS_WIRE.get(), 16));
        for (BlockPos end : new BlockPos[]{probe, connector}) {
            // Through the block first, as a player's click: the probe must hand the wire to the item.
            var hit = new BlockHitResult(Vec3.atCenterOf(end), Direction.UP, end, false);
            var result = player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
            h.assertTrue(result.consumesAction(), "wire click accepted at " + end);
        }
        var node = (SystemProbeBlockEntity) level.getBlockEntity(probe);
        h.assertTrue(node.isConnector() && node.routes().size() == 1, "the wire ends on the probe");
        h.assertTrue(node.wireHost().equals(probe), "the probe hosts itself");
        h.runAfterDelay(2, () -> {
            var devices = AvionicsNetworkManager.snapshot(level, computer).devices();
            h.assertTrue(devices.stream().anyMatch(device -> device.type().equals(SystemProbeBlockEntity.TYPE)),
                    "the computer sees the probe: " + devices);
            h.assertTrue(AvionicsNetworkManager.snapshot(level, probe).devices().stream()
                    .anyMatch(device -> device.type().equals("avionics_computer")), "the probe sees the computer");
            h.assertTrue(player.gameMode.destroyBlock(probe), "breaks the probe");
            h.runAfterDelay(2, () -> {
                var far = (WireNodeBlockEntity) level.getBlockEntity(connector);
                h.assertTrue(far.routes().isEmpty(), "breaking the probe cuts its wire");
                h.succeed();
            });
        });
    }

    @GameTest(template = "empty")
    public static void probeOnStoneHasNothingToRead(GameTestHelper h) {
        BlockPos stone = h.absolutePos(new BlockPos(3, 3, 3));
        h.getLevel().setBlockAndUpdate(stone, Blocks.STONE.defaultBlockState());
        BlockPos at = stone.above();
        h.getLevel().setBlockAndUpdate(at, ModBlocks.SYSTEM_PROBE.get().defaultBlockState());
        var probe = (SystemProbeBlockEntity) h.getLevel().getBlockEntity(at);
        probe.sample();
        h.assertTrue(probe.reading().status() == SystemProbeReading.Status.NO_TARGET, "no target");
        h.assertTrue(probe.outputPower() == 0 && probe.severity() == 0, "silent");
        h.succeed();
    }
}
