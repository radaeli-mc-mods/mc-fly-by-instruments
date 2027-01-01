package com.radaeli.aeronauticsflybyinstruments.gametest;

import com.mojang.authlib.GameProfile;
import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import com.radaeli.aeronauticsflybyinstruments.block.ModularTableBaseBlock;
import com.radaeli.aeronauticsflybyinstruments.block.TableHolderBlock;
import com.radaeli.aeronauticsflybyinstruments.io.IoMounts;
import com.radaeli.aeronauticsflybyinstruments.io.IoPortBlock;
import com.radaeli.aeronauticsflybyinstruments.io.IoPortBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.io.IoShift;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ChannelSpec;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.IoCatalog;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.IoContext;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.IoValue;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelTilt;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelTiltControl;
import com.radaeli.aeronauticsflybyinstruments.panel.TablePanel;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemReadings;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemSource;
import com.radaeli.aeronauticsflybyinstruments.wire.WireNodeBlock;
import dev.simulated_team.simulated.content.blocks.throttle_lever.ThrottleLeverBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** I/O Ports on real blocks: seating, reading, driving redstone, wiring and labels, and the whole catalogue. */
@GameTestHolder("aeronautics_fly_by_instruments")
@PrefixGameTestTemplate(false)
public final class IoGameTests {
    /** Silent placement: no neighbour updates, so a block without its support stays for the reading. */
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private static IoPortBlockEntity place(GameTestHelper h, BlockPos at, Direction face) {
        h.getLevel().setBlockAndUpdate(at, ModBlocks.IO_PORT.get().defaultBlockState().setValue(IoPortBlock.FACING, face));
        return (IoPortBlockEntity) h.getLevel().getBlockEntity(at);
    }

    /** A sneaking click with the item held, which places on a block that would otherwise take the click. */
    private static void click(GameTestHelper h, BlockPos pos, Direction face, ItemStack stack) {
        var level = h.getLevel();
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "io-port-test"));
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(Vec3.atCenterOf(pos));
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.setShiftKeyDown(true);
        var at = Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(face.getNormal()).scale(0.4));
        player.gameMode.useItemOn(player, level, stack, InteractionHand.MAIN_HAND, new BlockHitResult(at, face, pos, false));
    }

    @GameTest(template = "empty")
    public static void aPlacedPortSeatsOnALeverAndReadsIt(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos floor = h.absolutePos(new BlockPos(3, 1, 3)), lever = floor.above();
        level.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
        BlockState state = Blocks.LEVER.defaultBlockState().setValue(BlockStateProperties.ATTACH_FACE, AttachFace.FLOOR)
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
        level.setBlockAndUpdate(lever, state);

        h.assertTrue(IoMounts.find(level, lever, state, Direction.UP) == null, "the handle swings over the top");
        h.assertTrue(IoMounts.find(level, lever, state, Direction.NORTH) == null, "and towards the front");
        var mount = IoMounts.find(level, lever, state, Direction.EAST);
        h.assertTrue(mount != null && mount.depth() > 0, "a side takes the port, sunk to the base: " + mount);

        click(h, lever, Direction.EAST, new ItemStack(ModBlocks.IO_PORT_ITEM.get()));
        BlockPos at = lever.east();
        h.assertTrue(level.getBlockState(at).is(ModBlocks.IO_PORT.get()), "placed against the lever");
        var placed = level.getBlockState(at);
        h.assertTrue(placed.getValue(IoPortBlock.FACING) == Direction.EAST, "faces away from the lever");
        h.assertTrue(placed.getValue(IoPortBlock.DEPTH) == mount.depth()
                && placed.getValue(IoPortBlock.SHIFT) == IoShift.towards(Direction.EAST, mount.shift()), "seated " + placed);
        h.assertTrue(placed.getShape(level, at).bounds().minX < 0, "its collision reaches into the lever's cell");

        var port = (IoPortBlockEntity) level.getBlockEntity(at);
        port.sample();
        h.assertTrue(Boolean.FALSE.equals(port.value("powered").value()), "reads the lever off");
        level.setBlockAndUpdate(lever, state.setValue(BlockStateProperties.POWERED, true));
        port.sample();
        h.assertTrue(Boolean.TRUE.equals(port.value("powered").value()), "reads the lever on");
        h.assertTrue(port.value("redstone_out").asNumber() == 15, "and its signal: " + port.value("redstone_out"));
        level.destroyBlock(lever, false);
        h.runAfterDelay(2, () -> {
            h.assertTrue(level.getBlockState(at).isAir(), "the port falls with its host");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void aPortDrivesOnlyTheBlockItSitsOn(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos lamp = h.absolutePos(new BlockPos(3, 2, 3)), at = lamp.above(), side = h.absolutePos(new BlockPos(2, 3, 3));
        level.setBlockAndUpdate(lamp, Blocks.REDSTONE_LAMP.defaultBlockState());
        level.setBlockAndUpdate(side, Blocks.REDSTONE_LAMP.defaultBlockState());
        var port = place(h, at, Direction.UP);
        port.setManualOutput(15);
        h.assertTrue(port.outputPower() == 0 && !level.getBlockState(lamp).getValue(RedstoneLampBlock.LIT),
                "nothing until the output is enabled");
        port.setOutputEnabled(true);
        h.assertTrue(port.outputPower() == 15 && level.getBlockState(at).getValue(IoPortBlock.POWERED), "indicator on");
        h.assertTrue(level.getBlockState(lamp).getValue(RedstoneLampBlock.LIT), "the host is powered");
        h.assertTrue(!level.getBlockState(side).getValue(RedstoneLampBlock.LIT), "a lamp beside the port is not");
        port.sample();
        h.assertTrue(port.value("redstone_in").asNumber() == 0, "the port does not read its own output back");
        h.assertTrue(port.claimOutput(7, 4) && port.outputPower() == 4, "a computer takes it");
        port.setSafeOutput(9);
        port.computerDetached(8);
        h.assertTrue(port.outputPower() == 4, "another computer leaving changes nothing");
        port.computerDetached(7);
        h.assertTrue(port.outputPower() == 9, "its computer left: safe value");
        port.setOutputEnabled(false);
        h.runAfterDelay(8, () -> {
            h.assertTrue(port.outputPower() == 0 && !level.getBlockState(lamp).getValue(RedstoneLampBlock.LIT), "off");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void labelsAreUniqueOnTheCableAndFeedTheGauges(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos first = h.absolutePos(new BlockPos(1, 2, 2)), second = h.absolutePos(new BlockPos(5, 2, 2));
        level.setBlockAndUpdate(first.below(), Blocks.REDSTONE_LAMP.defaultBlockState());
        level.setBlockAndUpdate(second.below(), Blocks.COMPOSTER.defaultBlockState()
                .setValue(BlockStateProperties.LEVEL_COMPOSTER, 4));
        var left = place(h, first, Direction.UP);
        var right = place(h, second, Direction.UP);
        h.assertTrue(left.setLabel("lit", "Beacon").ok(), "labels a channel");
        h.assertTrue(right.setLabel("level", "Beacon").ok(), "a port on another network may repeat it");
        h.assertTrue(right.setLabel("level", "").ok(), "and drop it");

        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "io-wire-test"));
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(Vec3.atCenterOf(first));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.AVIONICS_WIRE.get(), 16));
        for (BlockPos end : new BlockPos[]{first, second}) {
            var hit = new BlockHitResult(Vec3.atCenterOf(end), Direction.UP, end, false);
            var result = player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
            h.assertTrue(result.consumesAction(), "wire click accepted at " + end);
        }
        h.runAfterDelay(2, () -> {
            h.assertTrue(IoPortBlockEntity.networkPorts(level, first).size() == 2, "both ports on one network");
            var refused = right.setLabel("level", "beacon");
            h.assertTrue(refused.status() == IoPortBlockEntity.LabelResult.Status.DUPLICATE, "same label refused");
            h.assertTrue(right.setLabel("level", "Hopper").ok(), "another one accepted");
            h.assertTrue(right.setLabel("nothing", "X").status()
                    == IoPortBlockEntity.LabelResult.Status.UNKNOWN_CHANNEL, "unknown channel refused");
            right.sample();
            var sources = right.systemSources(1, 0, 0);
            h.assertTrue(sources.size() == 1, "one labelled channel: " + sources);
            SystemSource source = sources.getFirst();
            h.assertTrue(source.label().equals("Hopper") && source.kind().equals(SystemSource.IO), "" + source);
            var signal = right.avionicsSignals().stream().filter(channel -> channel.name().equals("io.level")).findFirst();
            h.assertTrue(signal.isPresent() && "Hopper".equals(signal.get().metadata().get("label")), "on the network");
            h.succeed();
        });
    }

    /** A Table Holder on the floor with one table on it. */
    private static ModularTableBlockEntity heldTable(GameTestHelper h, BlockPos holder) {
        var level = h.getLevel();
        level.setBlockAndUpdate(holder, ModBlocks.TABLE_HOLDER.get().defaultBlockState()
                .setValue(TableHolderBlock.FACING, Direction.UP));
        level.setBlockAndUpdate(holder.above(), ModBlocks.MODULAR_TABLE_BASE.get().defaultBlockState()
                .setValue(ModularTableBaseBlock.FACING, Direction.UP));
        return (ModularTableBlockEntity) level.getBlockEntity(holder.above());
    }

    /** Nothing here samples by hand: a moved lever has to reach the table's sources by the blocks' own ticks. */
    @GameTest(template = "empty")
    public static void aMovedThrottleLeverReachesTheTable(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos lever = h.absolutePos(new BlockPos(1, 2, 2)), at = lever.east();
        level.setBlockAndUpdate(lever.below(), Blocks.STONE.defaultBlockState());
        var block = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("simulated", "throttle_lever"));
        level.setBlockAndUpdate(lever, block.defaultBlockState()
                .setValue(BlockStateProperties.ATTACH_FACE, AttachFace.FLOOR)
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        click(h, lever, Direction.EAST, new ItemStack(ModBlocks.IO_PORT_ITEM.get()));
        h.assertTrue(level.getBlockEntity(at) instanceof IoPortBlockEntity, "the port is on the lever's side");
        var port = (IoPortBlockEntity) level.getBlockEntity(at);
        h.assertTrue(port.setLabel("position", "Throttle").ok(), "the lever's position takes a label");

        BlockPos holder = h.absolutePos(new BlockPos(5, 2, 2)), connector = holder.south();
        var table = heldTable(h, holder);
        level.setBlockAndUpdate(connector, ModBlocks.WIRE_CONNECTOR.get().defaultBlockState()
                .setValue(WireNodeBlock.FACING, Direction.SOUTH));
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "io-lever-test"));
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(Vec3.atCenterOf(at));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.AVIONICS_WIRE.get(), 16));
        for (BlockPos end : new BlockPos[]{at, connector}) {
            var hit = new BlockHitResult(Vec3.atCenterOf(end), Direction.UP, end, false);
            var result = player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
            h.assertTrue(result.consumesAction(), "wire click accepted at " + end);
        }
        var handle = (ThrottleLeverBlockEntity) level.getBlockEntity(lever);
        handle.setSignal(3);
        h.runAfterDelay(15, () -> {
            int before = handle.getState();
            assertThrottle(h, table, before);
            handle.setSignal(10);
            h.assertTrue(handle.getState() != before, "the lever moved");
            h.runAfterDelay(15, () -> {
                assertThrottle(h, table, handle.getState());
                h.succeed();
            });
        });
    }

    private static void assertThrottle(GameTestHelper h, ModularTableBlockEntity table, int expected) {
        var level = h.getLevel();
        var reading = SystemReadings.resolve("io:Throttle", table.systemSources(level, level.getGameTime()));
        h.assertTrue("ok".equals(reading.status()) && reading.value() == expected, "expected " + expected + ": " + reading);
    }

    @GameTest(template = "empty")
    public static void aPortOnATableHolderReadsItsTilt(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos holder = h.absolutePos(new BlockPos(3, 2, 3)), at = holder.south();
        var table = heldTable(h, holder);
        h.assertTrue(IoMounts.find(level, holder, level.getBlockState(holder), Direction.UP) == null, "not on the joint");
        click(h, holder, Direction.SOUTH, new ItemStack(ModBlocks.IO_PORT_ITEM.get()));
        h.assertTrue(level.getBlockEntity(at) instanceof IoPortBlockEntity, "the port is on the holder's foot");
        var port = (IoPortBlockEntity) level.getBlockEntity(at);
        port.sample();
        h.assertTrue(port.value("tilt").asNumber() == 0, "level: " + port.value("tilt"));

        var outcome = PanelTiltControl.request(level, TablePanel.of(table), new PanelTilt(10, -5));
        h.assertTrue(outcome.ok(), "the panel tilts with a port on the foot: " + outcome);
        h.runAfterDelay(15, () -> {
            h.assertTrue(level.getBlockState(at).is(ModBlocks.IO_PORT.get()), "the port stays on a tilted holder");
            h.assertTrue(port.value("tilt_x").asNumber() == 10 && port.value("tilt_y").asNumber() == -5,
                    "reads the tilt: " + port.value("tilt_x") + " " + port.value("tilt_y"));
            h.assertTrue(Math.abs(port.value("tilt").asNumber() - Math.hypot(10, 5)) < 1e-6, "" + port.value("tilt"));
            h.assertTrue(port.value("tilt_max").asNumber() == PanelTiltControl.limit(), "" + port.value("tilt_max"));
            level.setBlockAndUpdate(holder.above(), Blocks.AIR.defaultBlockState());
            port.sample();
            h.assertTrue(port.value("tilt").value() == null, "nothing to read without a table: " + port.value("tilt"));
            h.succeed();
        });
    }

    /** Why what was read does not fit the description, or null: the same channels, types, options, ranges and names. */
    private static String mismatch(List<ChannelSpec> specs, List<IoValue> values) {
        if (!specs.stream().map(ChannelSpec::id).toList().equals(values.stream().map(IoValue::channel).toList())) {
            return "described " + specs + ", read " + values;
        }
        var names = net.minecraft.locale.Language.getInstance();
        String key = "gui.aeronautics_fly_by_instruments.io.";
        for (int i = 0; i < specs.size(); i++) {
            ChannelSpec spec = specs.get(i);
            Object value = values.get(i).value();
            if (!names.has(key + "channel." + spec.id())) return "no name for " + spec.id();
            for (String option : spec.options()) {
                if (!names.has(key + "option." + spec.id() + "." + option)) return "no name for " + spec.id() + " " + option;
            }
            boolean fits = value == null || switch (spec.type()) {
                case NUMBER -> value instanceof Double number && (spec.range() == null
                        || number >= spec.range().min() && number <= spec.range().max());
                case BOOL -> value instanceof Boolean;
                case OPTION -> spec.options().contains(value);
                case TEXT -> value instanceof String;
            };
            if (!fits) return spec + " does not fit " + value;
        }
        return null;
    }

    /** Every state of every block in the mount table answers the catalogue without an error, on the real blocks. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void theCatalogueReadsEveryMountedBlock(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(3, 3, 3));
        List<String> problems = new ArrayList<>();
        int blocks = 0;
        for (Block block : BuiltInRegistries.BLOCK) {
            if (IoMounts.data(block.defaultBlockState()) == null) continue;
            blocks++;
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                try {
                    level.setBlock(pos, state, QUIET);
                    var context = new IoContext(level, pos, level.getBlockState(pos), level.getBlockEntity(pos), Direction.UP);
                    var failures = new ArrayList<Throwable>();
                    String mismatch = mismatch(IoCatalog.describe(context), IoCatalog.read(context, failures::add));
                    if (mismatch != null) {
                        problems.add(state + ": " + mismatch);
                        break;
                    }
                    if (!failures.isEmpty()) {
                        problems.add(state + ": " + failures.getFirst());
                        break;
                    }
                } catch (RuntimeException broken) {
                    problems.add(state + ": " + broken);
                    break;
                } finally {
                    level.removeBlockEntity(pos);
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), QUIET);
                }
            }
        }
        h.assertTrue(problems.isEmpty(), problems.size() + " failed: " + String.join("; ", problems));
        h.assertTrue(blocks > 130, "blocks in the table: " + blocks);
        h.succeed();
    }
}
