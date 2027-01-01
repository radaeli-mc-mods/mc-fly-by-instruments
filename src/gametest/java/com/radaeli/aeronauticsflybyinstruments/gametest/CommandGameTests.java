package com.radaeli.aeronauticsflybyinstruments.gametest;

import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import com.radaeli.aeronauticsflybyinstruments.io.IoMounts;
import com.radaeli.aeronauticsflybyinstruments.io.IoOutput;
import com.radaeli.aeronauticsflybyinstruments.io.IoPortBlock;
import com.radaeli.aeronauticsflybyinstruments.io.IoPortBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.IoContext;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ValueType;
import com.radaeli.aeronauticsflybyinstruments.io.command.CommandKind;
import com.radaeli.aeronauticsflybyinstruments.io.command.CommandOwner;
import com.radaeli.aeronauticsflybyinstruments.io.command.CommandResult;
import com.radaeli.aeronauticsflybyinstruments.io.command.CommandSpec;
import com.radaeli.aeronauticsflybyinstruments.io.command.DirectCatalog;
import com.radaeli.aeronauticsflybyinstruments.io.command.DirectCommand;
import com.radaeli.aeronauticsflybyinstruments.io.command.DirectOverrides;
import com.radaeli.aeronauticsflybyinstruments.io.command.RedstoneMeaning;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/** Who commands a port, what its redstone means to each block, and the commands that do without redstone. */
@GameTestHolder("aeronautics_fly_by_instruments")
@PrefixGameTestTemplate(false)
public final class CommandGameTests {
    private static final String KEY = "gui.aeronautics_fly_by_instruments.io.";
    private static final CommandOwner FLOW = new CommandOwner(CommandOwner.Kind.FLOW, new UUID(1, 1), "Test flow");
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private static BlockState block(String id) {
        ResourceLocation key = ResourceLocation.parse(id);
        if (!BuiltInRegistries.BLOCK.containsKey(key)) throw new IllegalArgumentException("No block " + id);
        return BuiltInRegistries.BLOCK.get(key).defaultBlockState();
    }

    private static IoPortBlockEntity port(GameTestHelper h, BlockPos host, Direction face) {
        BlockPos at = host.relative(face);
        h.getLevel().setBlock(at, ModBlocks.IO_PORT.get().defaultBlockState().setValue(IoPortBlock.FACING, face), QUIET);
        return (IoPortBlockEntity) h.getLevel().getBlockEntity(at);
    }

    @GameTest(template = "empty")
    public static void aFlowKeepsThePortOnlyWhileItAsks(GameTestHelper h) {
        BlockPos lamp = h.absolutePos(new BlockPos(3, 2, 3));
        h.getLevel().setBlockAndUpdate(lamp, Blocks.REDSTONE_LAMP.defaultBlockState());
        var port = port(h, lamp, Direction.UP);
        h.assertTrue(port.command(FLOW, CommandSpec.REDSTONE, true).status() == CommandResult.Status.OFF, "off");
        port.setOutputEnabled(true);
        port.setSafeOutput(2);
        h.assertTrue(port.command(FLOW, CommandSpec.REDSTONE, true).accepted() && port.outputPower() == 15, "yes is 15");
        h.assertTrue(!port.claimOutput(3, 4) && port.outputPower() == 15, "a computer does not interrupt a flow");
        port.releaseOutput();
        port.setManualOutput(9);
        h.assertTrue(port.outputPower() == 15 && port.output().manual() == 9, "the screen value is only kept");
        h.runAfterDelay(IoOutput.MAX, () -> {
            h.assertTrue(port.outputPower() == 2 && port.outputOwner() == null, "no renewal: safe value, " + port.outputPower());
            port.takeOverOutput();
            h.assertTrue(port.outputPower() == 9, "the screen takes over with its own value");
            var refused = port.command(FLOW, CommandSpec.REDSTONE, 4.0);
            h.assertTrue(refused.status() == CommandResult.Status.OWNED && refused.owner() == CommandOwner.SCREEN, "" + refused);
            port.giveBackOutput();
            h.assertTrue(port.outputPower() == 15 && port.outputOwner().same(FLOW), "given back to who was waiting");
            h.succeed();
        });
    }

    /** Every block of the mount table: its redstone is described, its commands are named and can be set and undone. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void everyMountedBlockHasItsCommands(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(3, 3, 3));
        Set<String> problems = new TreeSet<>();
        int direct = 0;
        level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), QUIET);
        for (Block block : BuiltInRegistries.BLOCK) {
            BlockState state = block.defaultBlockState();
            if (IoMounts.data(state) == null) continue;
            String id = BuiltInRegistries.BLOCK.getKey(block).toString();
            if (!RedstoneMeaning.declares(state)) problems.add(id + ": nobody said what redstone does");
            try {
                level.setBlock(pos, state, QUIET);
                for (Direction face : Direction.values()) {
                    var context = new IoContext(level, pos, level.getBlockState(pos), level.getBlockEntity(pos), face);
                    var redstone = RedstoneMeaning.of(context);
                    if (redstone != null) named(redstone, problems);
                }
                var context = new IoContext(level, pos, level.getBlockState(pos), level.getBlockEntity(pos), Direction.UP);
                for (DirectCommand command : DirectCatalog.of(context)) {
                    direct++;
                    named(command.spec(), problems);
                    String wrong = setAndUndo(command);
                    if (wrong != null) problems.add(id + " " + command.spec().id() + ": " + wrong);
                }
            } catch (RuntimeException broken) {
                problems.add(id + ": " + broken);
            } finally {
                level.removeBlockEntity(pos);
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), QUIET);
            }
        }
        h.assertTrue(problems.isEmpty(), problems.size() + " problems: " + String.join("; ", problems));
        h.assertTrue(direct > 50, "direct commands: " + direct);
        h.succeed();
    }

    private static void named(CommandSpec spec, Set<String> problems) {
        var names = Language.getInstance();
        if (!names.has(KEY + "command." + spec.name())) problems.add("no name for the command " + spec.name());
        for (String option : spec.options()) {
            String key = KEY + "option." + spec.id() + "." + option;
            if (!names.has(key)) problems.add("no name " + key);
        }
    }

    /** Settings and held values only: an event has nothing to undo. */
    private static String setAndUndo(DirectCommand command) {
        var spec = command.spec();
        if (spec.kind() == CommandKind.EVENT || spec.type() == ValueType.TEXT) return null;
        Object before = command.current().get();
        List<Object> values = switch (spec.type()) {
            case NUMBER -> List.of(spec.range().min(), spec.range().max());
            case BOOL -> List.of(!(Boolean) before, before);
            default -> List.copyOf(spec.options());
        };
        for (Object value : values) {
            command.apply().accept(value);
            if (!close(value, command.current().get())) return "set " + value + ", is " + command.current().get();
        }
        if (command.released() != null) command.released().run();
        else command.apply().accept(before);
        return close(before, command.current().get()) ? null : "was " + before + ", left at " + command.current().get();
    }

    private static boolean close(Object a, Object b) {
        return a instanceof Double x && b instanceof Double y ? Math.abs(x - y) < 1e-2 : a.equals(b);
    }

    private record Reaction(String block, Direction face, java.util.function.UnaryOperator<BlockState> placed) {
    }

    /** With the port on each side that has a name, the block behaves differently once it is powered. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void blocksReactOnTheSidesThatHaveAName(GameTestHelper h) {
        List<Reaction> reactions = new ArrayList<>();
        for (String id : new String[]{"simulated:directional_gearshift", "simulated:redstone_accumulator",
                "simulated:redstone_inductor", "create:powered_latch", "create:powered_toggle_latch", "create:pulse_repeater",
                "create:clutch", "create:gearshift", "create:adjustable_chain_gearshift", "create:nixie_tube",
                "create:portable_storage_interface", "create:contraption_controls", "create:deployer", "create:sticker",
                "create:redstone_link", "simulated:analog_transmission", "simulated:redstone_magnet", "simulated:laser_pointer",
                "simulated:torsion_spring", "simulated:docking_connector", "aeronautics:adjustable_burner",
                "aeronautics:steam_vent", "aeronautics:mounted_potato_cannon", "aeronautics:gyroscopic_propeller_bearing",
                "minecraft:repeater", "minecraft:comparator", "minecraft:note_block", "minecraft:redstone_lamp",
                "minecraft:hopper", "minecraft:iron_trapdoor"}) {
            for (Direction face : Direction.values()) reactions.add(new Reaction(id, face, state -> state));
        }
        next(h, reactions, 0, new ArrayList<>());
    }

    private static void next(GameTestHelper h, List<Reaction> all, int index, List<String> problems) {
        var level = h.getLevel();
        // Six at a time, far enough apart not to power each other.
        List<Runnable> checks = new ArrayList<>();
        int at = index;
        for (int slot = 0; slot < 8 && at < all.size(); at++) {
            Reaction reaction = all.get(at);
            BlockPos pos = h.absolutePos(new BlockPos(1 + slot % 2 * 4, 1 + slot / 4 * 4, 1 + slot / 2 % 2 * 4));
            BlockState state = reaction.placed().apply(block(reaction.block()));
            level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), QUIET);
            level.setBlock(pos, state, QUIET);
            var port = port(h, pos, reaction.face());
            var meaning = port.redstoneCommand();
            if (meaning == null || meaning.name().equals("signal") || meaning.name().equals("side")) {
                clear(h, pos);
                continue;
            }
            port.setOutputEnabled(true);
            String before = look(h, pos);
            port.setManualOutput(15);
            checks.add(() -> {
                if (look(h, pos).equals(before)) problems.add(reaction.block() + " " + reaction.face() + " (" + meaning.name() + ")");
                clear(h, pos);
            });
            slot++;
        }
        int reached = at;
        h.runAfterDelay(6, () -> {
            checks.forEach(Runnable::run);
            if (reached < all.size()) {
                next(h, all, reached, problems);
                return;
            }
            h.assertTrue(problems.isEmpty(), "no reaction: " + String.join("; ", problems));
            h.succeed();
        });
    }

    private static String look(GameTestHelper h, BlockPos pos) {
        var level = h.getLevel();
        var entity = level.getBlockEntity(pos);
        return level.getBlockState(pos) + " " + (entity == null ? "" : entity.saveWithoutMetadata(level.registryAccess()));
    }

    private static void clear(GameTestHelper h, BlockPos pos) {
        for (Direction face : Direction.values()) {
            if (face != Direction.DOWN) h.getLevel().setBlock(pos.relative(face), Blocks.AIR.defaultBlockState(), QUIET);
        }
        h.getLevel().removeBlockEntity(pos);
        h.getLevel().setBlock(pos, Blocks.AIR.defaultBlockState(), QUIET);
    }

    @GameTest(template = "empty")
    public static void aSettingGoesBackWhenTheFlowLetsGo(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos host = h.absolutePos(new BlockPos(3, 2, 3));
        level.setBlockAndUpdate(host, block("create:creative_motor").setValue(BlockStateProperties.FACING, Direction.NORTH));
        var port = port(h, host, Direction.SOUTH);
        h.assertTrue(port.command(FLOW, "target_rpm", 64.0).status() == CommandResult.Status.OFF, "off until allowed");
        port.setDirectCommands(true);
        h.assertTrue(port.command(FLOW, "target_rpm", 999.0).status() == CommandResult.Status.LIMITED, "limited to 256");
        var motor = (com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity) level.getBlockEntity(host);
        h.assertTrue(motor.generatedSpeed.getValue() == 256, "" + motor.generatedSpeed.getValue());
        var saved = port.saveWithoutMetadata(level.registryAccess());
        h.runAfterDelay(14, () -> {
            h.assertTrue(motor.generatedSpeed.getValue() == 16, "back to what it was: " + motor.generatedSpeed.getValue());
            // A world saved while the flow had it comes back the same way when nobody asks again.
            motor.generatedSpeed.setValue(256);
            port.loadWithComponents(saved, level.registryAccess());
            h.runAfterDelay(70, () -> {
                h.assertTrue(motor.generatedSpeed.getValue() == 16, "after a reload: " + motor.generatedSpeed.getValue());
                h.assertTrue(port.command(FLOW, "assemble", true).status() == CommandResult.Status.UNAVAILABLE, "no such command");
                h.succeed();
            });
        });
    }

    @GameTest(template = "empty")
    public static void assemblyNeedsItsOwnPermission(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos host = h.absolutePos(new BlockPos(3, 2, 3));
        level.setBlockAndUpdate(host, block("create:mechanical_bearing").setValue(BlockStateProperties.FACING, Direction.UP));
        level.setBlockAndUpdate(host.above(), Blocks.OAK_PLANKS.defaultBlockState());
        var port = port(h, host, Direction.NORTH);
        port.setDirectCommands(true);
        h.assertTrue(port.command(FLOW, "assemble", true).status() == CommandResult.Status.LOCKED, "locked");
        port.setAssemblyCommands(true);
        h.assertTrue(port.command(FLOW, "assemble", true).accepted(), "allowed");
        h.assertTrue(level.getBlockState(host.above()).isAir(), "the planks are on the bearing now");
        h.assertTrue(port.command(FLOW, "disassemble", true).accepted(), "and back");
        h.assertTrue(level.getBlockState(host.above()).is(Blocks.OAK_PLANKS), "planks again");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void mixinsStandInForTheRedstone(GameTestHelper h) {
        for (String id : new String[]{"simulated:directional_gearshift", "simulated:redstone_accumulator",
                "simulated:redstone_inductor", "offroad:wheel_mount"}) {
            h.assertTrue(block(id).getBlock() instanceof DirectOverrides.Target, "the mixin of " + id + " applied");
        }
        var level = h.getLevel();
        BlockPos gearshift = h.absolutePos(new BlockPos(1, 2, 1)), accumulator = h.absolutePos(new BlockPos(5, 2, 1)),
                inductor = h.absolutePos(new BlockPos(1, 2, 5)), wheel = h.absolutePos(new BlockPos(5, 2, 5));
        for (BlockPos pos : new BlockPos[]{accumulator, inductor}) level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(gearshift, block("simulated:directional_gearshift"));
        level.setBlockAndUpdate(accumulator, block("simulated:redstone_accumulator"));
        level.setBlockAndUpdate(inductor, block("simulated:redstone_inductor"));
        level.setBlockAndUpdate(wheel, block("offroad:wheel_mount"));
        List<IoPortBlockEntity> ports = new ArrayList<>();
        for (BlockPos pos : new BlockPos[]{gearshift, accumulator, inductor, wheel}) {
            var port = port(h, pos, Direction.UP);
            port.setDirectCommands(true);
            ports.add(port);
        }
        for (int tick = 0; tick < 40; tick++) {
            h.runAfterDelay(tick, () -> {
                ports.get(0).command(FLOW, "direction", -1.0);
                ports.get(1).command(FLOW, "add", true);
                ports.get(2).command(FLOW, "input", 9.0);
                ports.get(3).command(FLOW, "steer", -12.0);
            });
        }
        h.runAfterDelay(38, () -> {
            h.assertTrue(value(ports.get(0), "direction") == -1, "the gearshift turns: " + ports.get(0).value("direction"));
            h.assertTrue(signal(h, accumulator) > 0, "the accumulator counts up");
            h.assertTrue(signal(h, inductor) > 0, "the inductor follows its input");
            var tag = level.getBlockEntity(wheel).getUpdateTag(level.registryAccess());
            h.assertTrue(tag.toString().contains("-12"), "the wheel steers and tells the clients: " + tag);
        });
        h.runAfterDelay(60, () -> {
            h.assertTrue(value(ports.get(0), "direction") == 0, "let go: " + ports.get(0).value("direction"));
            h.assertTrue(DirectOverrides.get(level, wheel, "steer") == null, "the wheel listens to redstone again");
            h.succeed();
        });
    }

    private static double value(IoPortBlockEntity port, String channel) {
        port.sample();
        return port.value(channel).asNumber();
    }

    private static int signal(GameTestHelper h, BlockPos pos) {
        return h.getLevel().getBlockEntity(pos).saveWithoutMetadata(h.getLevel().registryAccess()).getInt("OutputSignal");
    }

    @GameTest(template = "empty")
    public static void aPortTransmitsOnARedstoneLink(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos host = h.absolutePos(new BlockPos(1, 2, 1)), receiver = h.absolutePos(new BlockPos(5, 2, 5));
        level.setBlockAndUpdate(host, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(receiver.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(receiver, block("create:redstone_link").setValue(BlockStateProperties.FACING, Direction.UP)
                .setValue(com.simibubi.create.content.redstone.link.RedstoneLinkBlock.RECEIVER, true));
        // Create gives the block its frequency slots when it is first loaded.
        var entity = level.getBlockEntity(receiver);
        entity.loadWithComponents(entity.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
        var port = port(h, host, Direction.UP);
        h.assertTrue(port.command(FLOW, "link", 7.0).status() == CommandResult.Status.UNAVAILABLE, "no frequency yet");
        port.setLinkItem(0, Items.REDSTONE);
        port.setLinkItem(1, Items.DIAMOND);
        h.runAfterDelay(3, () -> {
            var link = ((com.simibubi.create.foundation.blockEntity.SmartBlockEntity) level.getBlockEntity(receiver))
                    .getBehaviour(com.simibubi.create.content.redstone.link.LinkBehaviour.TYPE);
            link.setFrequency(true, new net.minecraft.world.item.ItemStack(Items.REDSTONE));
            link.setFrequency(false, new net.minecraft.world.item.ItemStack(Items.DIAMOND));
            h.assertTrue(port.command(FLOW, "link", 7.0).accepted(), "transmits");
            h.runAfterDelay(3, () -> {
                var heard = (com.simibubi.create.content.redstone.link.RedstoneLinkBlockEntity) level.getBlockEntity(receiver);
                h.assertTrue(heard.getReceivedSignal() == 7, "received " + heard.getReceivedSignal());
                h.runAfterDelay(12, () -> {
                    h.assertTrue(heard.getReceivedSignal() == 0, "silent once the flow lets go");
                    h.succeed();
                });
            });
        });
    }

    @GameTest(template = "empty")
    public static void theSideOfAComparatorTakesAStrength(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(3, 2, 3));
        level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(pos.north(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(pos, Blocks.COMPARATOR.defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
                .setValue(BlockStateProperties.MODE_COMPARATOR, net.minecraft.world.level.block.state.properties.ComparatorMode.SUBTRACT));
        var port = port(h, pos, Direction.EAST);
        port.setOutputEnabled(true);
        h.runAfterDelay(4, () -> {
            h.assertTrue(signal(h, pos) == 15, "all of the back signal: " + signal(h, pos));
            h.assertTrue("side".equals(port.redstoneCommand().name()), "" + port.redstoneCommand());
            port.setManualOutput(6);
            h.runAfterDelay(4, () -> {
                h.assertTrue(signal(h, pos) == 9, "less the port's 6: " + signal(h, pos));
                h.succeed();
            });
        });
    }
}
