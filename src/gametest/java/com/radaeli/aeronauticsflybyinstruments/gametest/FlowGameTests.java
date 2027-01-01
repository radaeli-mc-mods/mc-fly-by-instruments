package com.radaeli.aeronauticsflybyinstruments.gametest;

import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import com.radaeli.aeronauticsflybyinstruments.io.IoManagerBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.io.IoPortBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.io.command.CommandResult;
import com.radaeli.aeronauticsflybyinstruments.io.axis.AxisMap;
import com.radaeli.aeronauticsflybyinstruments.io.axis.AxisOutput;
import com.radaeli.aeronauticsflybyinstruments.io.command.CommandOwner;
import com.radaeli.aeronauticsflybyinstruments.io.device.Device;
import com.radaeli.aeronauticsflybyinstruments.io.device.DeviceDirectory;
import com.radaeli.aeronauticsflybyinstruments.io.flow.Flow;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowDevice;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowDocument;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowKeeper;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowNode;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowVariable;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowType;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowWire;
import com.simibubi.create.AllBlocks;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComposterBlock;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

import static com.radaeli.aeronauticsflybyinstruments.gametest.DeviceGameTests.at;
import static com.radaeli.aeronauticsflybyinstruments.gametest.DeviceGameTests.connector;
import static com.radaeli.aeronauticsflybyinstruments.gametest.DeviceGameTests.find;
import static com.radaeli.aeronauticsflybyinstruments.gametest.DeviceGameTests.port;
import static com.radaeli.aeronauticsflybyinstruments.gametest.DeviceGameTests.wire;
import static com.radaeli.aeronauticsflybyinstruments.io.flow.FlowNodes.*;

/** Flows on real blocks: applied, saved, carried, flown and disputed. */
@GameTestHolder("aeronautics_fly_by_instruments")
@PrefixGameTestTemplate(false)
public final class FlowGameTests {
    private static IoManagerBlockEntity manager(GameTestHelper h, BlockPos pos) {
        return (IoManagerBlockEntity) h.getLevel().getBlockEntity(pos);
    }

    private static FlowDevice device(GameTestHelper h, BlockPos manager, BlockPos pos) {
        for (Device device : DeviceDirectory.of(h.getLevel(), manager).devices()) {
            if (device.pos().equals(pos)) return new FlowDevice(device.ref(), device.type(), "");
        }
        throw new IllegalStateException("No device at " + pos);
    }

    private static FlowDocument document(List<FlowNode> nodes, FlowWire... wires) {
        return new FlowDocument(1, List.of(Flow.empty("main", "Test").with(nodes, List.of(wires))), List.of(),
                List.of(new FlowVariable("v", "Count", FlowType.NUMBER, "0")));
    }

    private static FlowKeeper.Applied apply(GameTestHelper h, BlockPos manager, FlowDocument document) {
        FlowKeeper flows = manager(h, manager).flows();
        flows.saveDraft(document, "tester");
        var applied = flows.apply("tester");
        h.assertTrue(applied.ok(), "applied: " + applied.problems());
        return applied;
    }

    /** A manager wired to a composter that is read and a Nixie Tube that is written. */
    private record Rig(BlockPos manager, BlockPos source, BlockPos in, BlockPos out) {
        private static Rig of(GameTestHelper h) {
            var level = h.getLevel();
            var rig = new Rig(at(h, 3, 1, 3), at(h, 2, 1, 3), at(h, 2, 2, 3), at(h, 4, 2, 3));
            level.setBlockAndUpdate(rig.manager, ModBlocks.IO_MANAGER.get().defaultBlockState());
            level.setBlockAndUpdate(rig.source, Blocks.COMPOSTER.defaultBlockState());
            level.setBlockAndUpdate(rig.out.below(), AllBlocks.ORANGE_NIXIE_TUBE.getDefaultState());
            port(h, rig.in);
            port(h, rig.out);
            BlockPos top = connector(h, rig.manager, Direction.UP);
            wire(h, top, rig.in);
            wire(h, top, rig.out);
            return rig;
        }

        private FlowDocument copies(GameTestHelper h) {
            return document(List.of(new FlowNode(1, INTERVAL, 0, 0).with("ticks", 5),
                            new FlowNode(2, DEVICE, 0, 0).withDevice(device(h, manager, in)),
                            new FlowNode(3, DEVICE, 0, 0).withDevice(device(h, manager, out)),
                            new FlowNode(4, ADD, 0, 0).with(VARIABLE, "v")),
                    new FlowWire(1, THEN, 3, RUN), new FlowWire(2, "level", 3, "redstone"), new FlowWire(3, THEN, 4, RUN));
        }

        private void fill(GameTestHelper h, int level) {
            h.getLevel().setBlockAndUpdate(source, Blocks.COMPOSTER.defaultBlockState().setValue(ComposterBlock.LEVEL, level));
        }

        private IoPortBlockEntity output(GameTestHelper h) {
            return (IoPortBlockEntity) h.getLevel().getBlockEntity(out);
        }
    }

    private static FlowDevice module(GameTestHelper h, BlockPos manager, String type) {
        var found = DeviceDirectory.of(h.getLevel(), manager).devices().stream().filter(device -> device.type().equals(type)).findFirst().orElseThrow();
        return new FlowDevice(found.ref(), found.type(), "");
    }

    /** A dial of the table sets a port, and past half it lights a lamp; without the flow the lamp is its own again. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aDialSetsAPortAndALamp(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos manager = at(h, 3, 1, 3), desk = at(h, 1, 1, 1), nixie = at(h, 5, 1, 1);
        level.setBlockAndUpdate(manager, ModBlocks.IO_MANAGER.get().defaultBlockState());
        level.setBlockAndUpdate(desk.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(desk, ModBlocks.MODULAR_TABLE_BASE.get().defaultBlockState());
        level.setBlockAndUpdate(nixie, AllBlocks.ORANGE_NIXIE_TUBE.getDefaultState());
        port(h, nixie.above());
        var table = (com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity) level.getBlockEntity(desk);
        table.placeDial(0, 0);
        table.placeLamp(1, 0);
        table.placeBuzzer(2, 0);
        BlockPos top = connector(h, manager, Direction.UP);
        wire(h, top, connector(h, desk, Direction.NORTH));
        wire(h, top, nixie.above());
        h.runAfterDelay(12, () -> {
            apply(h, manager, document(List.of(new FlowNode(1, INTERVAL, 0, 0).with("ticks", 1),
                            new FlowNode(2, DEVICE, 0, 0).withDevice(module(h, manager, "flight_deck_dial")),
                            new FlowNode(3, DEVICE, 0, 0).withDevice(device(h, manager, nixie.above())),
                            new FlowNode(4, COMPARE, 0, 0).with("op", "greater").with("b", 7.0),
                            new FlowNode(5, DEVICE, 0, 0).withDevice(module(h, manager, "flight_deck_lamp")).with("color", "red"),
                            new FlowNode(6, DEVICE, 0, 0).withDevice(module(h, manager, "flight_deck_buzzer")).with("tone", "warning")),
                    new FlowWire(1, THEN, 3, RUN), new FlowWire(3, THEN, 5, RUN), new FlowWire(5, THEN, 6, RUN),
                    new FlowWire(2, "dial_position", 3, "redstone"), new FlowWire(2, "dial_position", 4, "a"),
                    new FlowWire(4, RESULT, 5, "lit"), new FlowWire(4, RESULT, 6, "sound")));
            var lamp = table.grid().at(1, 0).orElseThrow();
            var buzzer = table.grid().at(2, 0).orElseThrow();
            var dial = table.inputDataAt(0, 0).orElseThrow();
            dial.setDialValue(5);
            table.configureInputModule(0, 0, dial);
            h.runAfterDelay(4, () -> {
                h.assertTrue(level.getBestNeighborSignal(nixie) == 5 && !table.isModuleActive(lamp), "at 5: " + level.getBestNeighborSignal(nixie));
                dial.setDialValue(12);
                table.configureInputModule(0, 0, dial);
            });
            h.runAfterDelay(8, () -> {
                h.assertTrue(level.getBestNeighborSignal(nixie) == 12, "at 12: " + level.getBestNeighborSignal(nixie));
                h.assertTrue(table.isModuleActive(lamp) && table.lampColor(lamp).name().equals("RED")
                        && table.lampRenderIntensity(lamp) == 15, "the lamp is lit, in red");
                h.assertTrue(table.isModuleActive(buzzer) && table.moduleSeverity(buzzer) == 3, "the buzzer sounds the warning");
                var seen = table.getUpdateTag(level.registryAccess()).getList("Commanded", 10);
                h.assertTrue(seen.size() == 4, "the clients are told: " + seen);
                manager(h, manager).flows().setEnabled("main", false);
            });
            h.runAfterDelay(22, () -> {
                h.assertTrue(!table.isModuleActive(lamp) && table.commanded(lamp, "lit") == null, "let go, it follows its own indication");
                h.succeed();
            });
        });
    }

    /** Each key of a Linked Typewriter is a reading and a command; a computer is told of variables and switches. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aKeyCountsAndComputersAreTold(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos manager = at(h, 3, 1, 3), desk = at(h, 1, 1, 1);
        level.setBlockAndUpdate(manager, ModBlocks.IO_MANAGER.get().defaultBlockState());
        level.setBlockAndUpdate(desk.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(desk, net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("simulated", "linked_typewriter")).defaultBlockState());
        var typewriter = (dev.simulated_team.simulated.content.blocks.redstone.linked_typewriter.LinkedTypewriterBlockEntity) level.getBlockEntity(desk);
        typewriter.getTypewriterEntries().setKey(87, dev.simulated_team.simulated.content.blocks.redstone.linked_typewriter.LinkedTypewriterEntries.KeyboardEntry
                .createFromCodec(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STICK), net.minecraft.world.item.ItemStack.EMPTY, 87));
        port(h, desk.above());
        wire(h, connector(h, manager, Direction.UP), desk.above());
        List<String> told = new java.util.ArrayList<>();
        h.runAfterDelay(12, () -> {
            FlowDevice keys = device(h, manager, desk.above());
            apply(h, manager, document(List.of(new FlowNode(1, SWITCHED, 0, 0).withDevice(keys).with(CHANNEL, "key_87").with("when", "on"),
                    new FlowNode(2, ADD, 0, 0).with(VARIABLE, "v")), new FlowWire(1, THEN, 2, RUN)));
            var flows = manager(h, manager).flows();
            h.runAfterDelay(4, () -> {
                flows.tell(new com.radaeli.aeronauticsflybyinstruments.integration.PeripheralEvents.Manager() {});
                typewriter.pressKey(87);
            });
            h.runAfterDelay(8, () -> {
                h.assertTrue(Double.valueOf(1).equals(flows.variables().get("v").value()), "the key was counted: " + flows.variables());
                flows.setVariable("v", 5.0);
                flows.setEnabled("main", false);
                flows.tell(new com.radaeli.aeronauticsflybyinstruments.integration.PeripheralEvents.Manager() {
                    @Override public void variableChanged(String name, Object value) { told.add(name + "=" + value); }
                    @Override public void flowSwitched(String name, boolean enabled) { told.add(name + "=" + enabled); }
                });
                h.assertTrue(told.equals(List.of("Count=5.0", "Test=false")), "told once: " + told);
                h.succeed();
            });
        });
    }

    /** An autopilot takes the output of a running flow, in steps finer than redstone, and gives it back. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anAutopilotTakesTheOutputOfAFlowAndGivesItBack(GameTestHelper h) {
        var level = h.getLevel();
        Rig rig = Rig.of(h);
        rig.fill(h, 3);
        h.runAfterDelay(12, () -> {
            apply(h, rig.manager, rig.copies(h));
            var line = new AxisOutput(AxisOutput.Axis.THROTTLE, device(h, rig.manager, rig.out).ref(), "redstone",
                    AxisOutput.Signal.LEVEL, false, 0, 0, 15);
            var map = new AxisMap(List.of(line), new CommandOwner(CommandOwner.Kind.AUTOPILOT, new java.util.UUID(7, 7), "AP"));
            int[] sum = {0};
            for (int tick = 8; tick < 32; tick++) {
                int now = tick;
                h.runAfterDelay(tick, () -> {
                    if (now == 8) h.assertTrue(rig.output(h).outputPower() == 3, "the flow first: " + rig.output(h).outputPower());
                    var result = map.drive(level, DeviceDirectory.of(level, rig.manager), java.util.Map.of(AxisOutput.Axis.THROTTLE, 0.7));
                    h.assertTrue(result.get(line).accepted(), "taken from the flow: " + result);
                    h.assertTrue(rig.output(h).outputOwner().kind() == CommandOwner.Kind.AUTOPILOT, "and kept");
                    if (now >= 12) sum[0] += rig.output(h).outputPower();
                });
            }
            h.runAfterDelay(33, () -> {
                h.assertTrue(Math.abs(sum[0] / 20.0 - 10.5) < 0.3, "10.5 on average: " + sum[0] / 20.0);
                map.release(level, DeviceDirectory.of(level, rig.manager));
            });
            h.runAfterDelay(42, () -> {
                h.assertTrue(rig.output(h).outputPower() == 3 && rig.output(h).outputOwner().kind() == CommandOwner.Kind.FLOW,
                        "the flow again: " + rig.output(h).outputPower());
                h.succeed();
            });
        });
    }

    /** First scene of the plan: what is in a tank, on a Nixie Tube. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aTankIsShownOnANixieTube(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos manager = at(h, 3, 1, 3), tank = at(h, 1, 1, 1), nixie = at(h, 5, 1, 1);
        level.setBlockAndUpdate(manager, ModBlocks.IO_MANAGER.get().defaultBlockState());
        level.setBlockAndUpdate(tank, AllBlocks.FLUID_TANK.getDefaultState());
        level.setBlockAndUpdate(tank.above(), ModBlocks.SYSTEM_PROBE.get().defaultBlockState());
        level.setBlockAndUpdate(nixie, AllBlocks.ORANGE_NIXIE_TUBE.getDefaultState());
        port(h, nixie.above());
        BlockPos top = connector(h, manager, Direction.UP);
        wire(h, top, tank.above());
        wire(h, top, nixie.above());
        h.runAfterDelay(12, () -> {
            var applied = apply(h, manager, document(List.of(new FlowNode(1, INTERVAL, 0, 0).with("ticks", 10),
                            new FlowNode(2, DEVICE, 0, 0).withDevice(device(h, manager, tank.above())),
                            new FlowNode(3, REMAP, 0, 0),
                            new FlowNode(4, DEVICE, 0, 0).withDevice(device(h, manager, nixie.above()))),
                    new FlowWire(1, THEN, 4, RUN), new FlowWire(2, "percent", 3, VALUE), new FlowWire(3, RESULT, 4, "redstone")));
            h.assertTrue(applied.turnedOn().size() == 1, "the port was off and is on now: " + applied.turnedOn());
            level.getCapability(Capabilities.FluidHandler.BLOCK, tank, null)
                    .fill(new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 4000), IFluidHandler.FluidAction.EXECUTE);
            h.runAfterDelay(25, () -> {
                int shown = level.getBestNeighborSignal(nixie);
                h.assertTrue(shown == 8, "4 of 8 buckets is 7.5, shown " + shown);
                h.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aFlowGoesOnAfterAReloadAndInAnItem(GameTestHelper h) {
        var level = h.getLevel();
        Rig rig = Rig.of(h);
        rig.fill(h, 6);
        h.runAfterDelay(3, () -> {
            apply(h, rig.manager, rig.copies(h));
            h.runAfterDelay(8, () -> {
                h.assertTrue(rig.output(h).outputPower() == 6, "copied: " + rig.output(h).outputPower());
                double count = (Double) manager(h, rig.manager).flows().variables().get("v").value();
                h.assertTrue(count == 2, "ran twice: " + count);
                var saved = manager(h, rig.manager).saveWithFullMetadata(level.registryAccess());
                manager(h, rig.manager).loadWithComponents(saved, level.registryAccess());
                h.runAfterDelay(5, () -> {
                    var flows = manager(h, rig.manager).flows();
                    h.assertTrue(flows.runningCount() == 1 && (Double) flows.variables().get("v").value() == 3, "goes on: " + flows.variables());
                    h.assertTrue(rig.output(h).outputPower() == 6, "without letting go");
                    List<ItemStack> drops = Block.getDrops(level.getBlockState(rig.manager), level, rig.manager, manager(h, rig.manager));
                    ItemStack item = drops.getFirst();
                    h.assertTrue(item.get(ModBlocks.FLOWS.get()) != null && item.get(ModBlocks.FLOWS.get()).nodes() == 4, "in the item: " + item);
                    level.removeBlock(rig.manager, false);
                    h.runAfterDelay(13, () -> {
                        h.assertTrue(rig.output(h).outputPower() == 0 && rig.output(h).outputOwner() == null, "let go without its manager");
                        level.setBlockAndUpdate(rig.manager, ModBlocks.IO_MANAGER.get().defaultBlockState());
                        manager(h, rig.manager).applyComponentsFromItemStack(item);
                        // The connector on the manager fell with it.
                        BlockPos top = connector(h, rig.manager, Direction.UP);
                        wire(h, top, rig.in);
                        wire(h, top, rig.out);
                        h.runAfterDelay(8, () -> {
                            h.assertTrue(rig.output(h).outputPower() == 6, "runs again where it is placed");
                            h.assertTrue(manager(h, rig.manager).flows().history().isEmpty(), "the history stays behind");
                            h.succeed();
                        });
                    });
                });
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void applyingOverARunningFlowKeepsTheOutput(GameTestHelper h) {
        Rig rig = Rig.of(h);
        rig.fill(h, 5);
        h.runAfterDelay(3, () -> {
            FlowDocument document = rig.copies(h);
            apply(h, rig.manager, document);
            rig.output(h).setSafeOutput(1);
            h.runAfterDelay(6, () -> {
                var flows = manager(h, rig.manager).flows();
                Flow flow = document.flows().getFirst();
                // The same output from a timer that will not run for a minute: only what was held keeps it.
                var slower = flow.nodes().stream().map(node -> node.id() == 1 ? node.with("ticks", 1200) : node).toList();
                apply(h, rig.manager, document.with(flow.with(slower, flow.wires())));
                h.assertTrue(rig.output(h).outputPower() == 5, "never at the safe value");
                h.assertTrue(flows.history().size() == 2, "two versions kept: " + flows.history().size());
                h.runAfterDelay(20, () -> {
                    h.assertTrue(rig.output(h).outputPower() == 5, "renewed between triggers");
                    flows.setEnabled("main", false);
                    h.assertTrue(rig.output(h).outputPower() == 1, "switched off: safe value, " + rig.output(h).outputPower());
                    flows.discard("tester");
                    flows.restore(1, "tester");
                    h.assertTrue(flows.draft().flows().getFirst().nodes().getFirst().number("ticks", 0) == 5
                            && flows.applied().flows().getFirst().nodes().getFirst().number("ticks", 0) == 1200, "back to the draft only");
                    h.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void twoManagersOneOutput(GameTestHelper h) {
        Rig rig = Rig.of(h);
        rig.fill(h, 4);
        BlockPos other = at(h, 3, 1, 6);
        h.getLevel().setBlockAndUpdate(other, ModBlocks.IO_MANAGER.get().defaultBlockState());
        wire(h, connector(h, other, Direction.UP), rig.manager.above());
        h.runAfterDelay(3, () -> {
            apply(h, rig.manager, rig.copies(h));
            h.runAfterDelay(3, () -> {
                apply(h, other, document(List.of(new FlowNode(1, INTERVAL, 0, 0).with("ticks", 1),
                                new FlowNode(2, DEVICE, 0, 0).withDevice(device(h, other, rig.out)).with("redstone", 12)),
                        new FlowWire(1, THEN, 2, RUN)));
                h.runAfterDelay(5, () -> {
                    h.assertTrue(rig.output(h).outputPower() == 4, "the first one keeps it: " + rig.output(h).outputPower());
                    var refused = manager(h, other).flows().running("main").result("2", "redstone");
                    h.assertTrue(refused.status() == CommandResult.Status.OWNED && refused.owner().name().equals("Test"), "and the second knows: " + refused);
                    manager(h, rig.manager).flows().setEnabled("main", false);
                    h.runAfterDelay(2, () -> {
                        h.assertTrue(rig.output(h).outputPower() == 12, "until it is let go: " + rig.output(h).outputPower());
                        h.succeed();
                    });
                });
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aFlowKeepsRunningOnAnAircraft(GameTestHelper h) {
        var level = h.getLevel();
        Rig rig = Rig.of(h);
        rig.fill(h, 7);
        h.runAfterDelay(3, () -> {
            apply(h, rig.manager, rig.copies(h));
            h.runAfterDelay(6, () -> {
                var blocks = List.of(rig.manager, rig.manager.above(), rig.source, rig.in, rig.out, rig.out.below());
                var aircraft = SubLevelAssemblyHelper.assembleBlocks(level, rig.manager, blocks,
                        new BoundingBox3i(at(h, 0, 1, 0), at(h, 6, 3, 6)));
                BlockPos inside = find(aircraft.getPlot().getBoundingBox(), level);
                h.assertTrue(inside != null, "the manager moved");
                h.runAfterDelay(20, () -> {
                    BlockPos out = inside.offset(rig.out.subtract(rig.manager));
                    var port = (IoPortBlockEntity) level.getBlockEntity(out);
                    h.assertTrue(port != null && port.outputPower() == 7, "still lit in the air: " + (port == null ? null : port.outputPower()));
                    double count = (Double) manager(h, inside).flows().variables().get("v").value();
                    h.assertTrue(count >= 5, "and counting: " + count);
                    h.succeed();
                });
            });
        });
    }
}
