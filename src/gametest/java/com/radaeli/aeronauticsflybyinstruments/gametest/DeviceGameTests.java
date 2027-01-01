package com.radaeli.aeronauticsflybyinstruments.gametest;

import com.mojang.authlib.GameProfile;
import com.radaeli.aeronauticsflybyinstruments.avionics.NetworkStatus;
import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.io.IoPortBlock;
import com.radaeli.aeronauticsflybyinstruments.io.IoPortBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ChannelSpec;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ValueType;
import com.radaeli.aeronauticsflybyinstruments.io.device.Device;
import com.radaeli.aeronauticsflybyinstruments.io.device.DeviceAdapters;
import com.radaeli.aeronauticsflybyinstruments.io.device.DeviceDirectory;
import com.radaeli.aeronauticsflybyinstruments.io.device.DeviceIds;
import com.radaeli.aeronauticsflybyinstruments.io.device.DeviceRef;
import com.radaeli.aeronauticsflybyinstruments.io.device.DeviceSample;
import com.radaeli.aeronauticsflybyinstruments.io.device.NoReading;
import com.radaeli.aeronauticsflybyinstruments.sensor.TerrainScannerBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemProbeBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemProbeConfig;
import com.radaeli.aeronauticsflybyinstruments.wire.WireNodeBlock;
import com.radaeli.aeronauticsflybyinstruments.wire.WireNodeBlockEntity;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.foundation.utility.BlockHelper;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.simulated_team.simulated.util.SimAssemblyHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** The devices an I/O Manager finds: every pin of docs/io-flow-catalog.md, and ids that outlive the block's moves. */
@GameTestHolder("aeronautics_fly_by_instruments")
@PrefixGameTestTemplate(false)
public final class DeviceGameTests {
    private static final String COMMON = "valid status operating age ";
    private static final String SCANNER = COMMON + "nearest contacts coverage sampled_rays total_rays side opening_angle "
            + "signal_front range_front_min range_front_max contact_exists contact_distance contact_x contact_y contact_z "
            + "contact_age contact_ray ";
    private static final String GAUGE = COMMON + "rpm rpm_abs direction overstressed ";
    /** The tables of section 2, and the lever of section 3.7 under the port. */
    private static final Map<String, String> PINS = Map.of(
            "radar_altimeter", COMMON + "altitude last_altitude signal signal_min signal_max output_mode",
            "terrain_scanner", SCANNER,
            "terrain_scanner_advanced", SCANNER + "signal_left signal_right range_left_min range_left_max range_right_min range_right_max",
            "attitude_reference_unit", COMMON + "pitch roll heading turn_rate vertical_speed slip altitude altitude_raw "
                    + "sea_level on_ground pitch_offset roll_offset damping nose up",
            "system_probe", COMMON + "percent amount capacity free kind severity signal caution warning inverted mode label",
            "velocity_sensor", COMMON + "speed speed_max signal",
            "create_speedometer", GAUGE,
            "create_stressometer", GAUGE + "stress stress_capacity stress_free stress_percent",
            "io_port", "position redstone_out redstone_in output");
    private static final Map<String, String> ON_BOARD = Map.of(
            "avionics_computer", "flight_phase low_altitude gpws_active gpws_severity gpws_terrain gpws_pull_up gpws_sink_rate "
                    + "gpws_dont_sink gpws_too_low gpws_bank_angle gpws_sensor_fail system_active system_severity "
                    + "system_overstress system_low_fluid system_low_energy system_low_items",
            "fms", "waypoint_selected waypoint distance bearing waypoint_height waypoint_count",
            "flight_deck_lamp", "lit color",
            "flight_deck_buzzer", "active volume muted",
            "flight_deck_switch", "switch_on",
            "flight_deck_button", "pressed",
            "flight_deck_dial", "dial_position dial_percent dial_last");

    static BlockPos at(GameTestHelper h, int x, int y, int z) {
        return h.absolutePos(new BlockPos(x, y, z));
    }

    static BlockPos connector(GameTestHelper h, BlockPos host, Direction face) {
        BlockPos pos = host.relative(face);
        h.getLevel().setBlockAndUpdate(pos, ModBlocks.WIRE_CONNECTOR.get().defaultBlockState().setValue(WireNodeBlock.FACING, face));
        return pos;
    }

    static void wire(GameTestHelper h, BlockPos from, BlockPos to) {
        var player = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "device-test"));
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(Vec3.atCenterOf(from).add(0, 1, 0));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.AVIONICS_WIRE.get(), 16));
        for (BlockPos end : new BlockPos[]{from, to}) {
            var hit = new BlockHitResult(Vec3.atCenterOf(end), Direction.UP, end, false);
            h.assertTrue(player.gameMode.useItemOn(player, h.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit)
                    .consumesAction(), "wire click accepted at " + end);
        }
    }

    static void port(GameTestHelper h, BlockPos pos) {
        h.getLevel().setBlockAndUpdate(pos, ModBlocks.IO_PORT.get().defaultBlockState().setValue(IoPortBlock.FACING, Direction.UP));
    }

    private static Device only(GameTestHelper h, DeviceDirectory directory, String type) {
        var found = directory.devices().stream().filter(device -> device.type().equals(type)).toList();
        h.assertTrue(found.size() == 1, "one " + type + ": " + directory.devices());
        return found.getFirst();
    }

    private static double number(GameTestHelper h, DeviceSample sample, String channel) {
        h.assertTrue(sample.value(channel).value() instanceof Double, channel + ": " + sample.value(channel));
        return (Double) sample.value(channel).value();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void everySensorIsListedWithEveryPin(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos manager = at(h, 3, 1, 3);
        level.setBlockAndUpdate(manager, ModBlocks.IO_MANAGER.get().defaultBlockState());
        BlockPos top = connector(h, manager, Direction.UP);
        Map<BlockPos, BlockState> sensors = new HashMap<>();
        sensors.put(at(h, 0, 1, 0), ModBlocks.RADAR_ALTIMETER.get().defaultBlockState());
        sensors.put(at(h, 0, 1, 3), faced(ModBlocks.TERRAIN_SCANNER.get().defaultBlockState()));
        sensors.put(at(h, 0, 1, 6), faced(ModBlocks.TERRAIN_SCANNER_ADVANCED.get().defaultBlockState()));
        sensors.put(at(h, 3, 1, 0), ModBlocks.ATTITUDE_REFERENCE_UNIT.get().defaultBlockState());
        sensors.put(at(h, 6, 1, 0), BuiltInRegistries.BLOCK.get(
                ResourceLocation.fromNamespaceAndPath("simulated", "velocity_sensor")).defaultBlockState());
        sensors.put(at(h, 6, 1, 3), AllBlocks.SPEEDOMETER.getDefaultState());
        sensors.put(at(h, 6, 1, 6), AllBlocks.STRESSOMETER.getDefaultState());
        sensors.forEach((pos, state) -> {
            level.setBlockAndUpdate(pos, state);
            wire(h, top, connector(h, pos, Direction.UP));
        });
        BlockPos tank = at(h, 3, 1, 6);
        level.setBlockAndUpdate(tank, AllBlocks.FLUID_TANK.getDefaultState());
        level.setBlockAndUpdate(tank.above(), ModBlocks.SYSTEM_PROBE.get().defaultBlockState());
        wire(h, top, tank.above());
        BlockPos lever = at(h, 1, 1, 1);
        level.setBlockAndUpdate(lever, AllBlocks.ANALOG_LEVER.getDefaultState()
                .setValue(BlockStateProperties.ATTACH_FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR));
        level.setBlock(lever, level.getBlockState(lever), 2);
        port(h, lever.above());
        wire(h, connector(h, manager, Direction.WEST), lever.above());

        h.runAfterDelay(12, () -> {
            var directory = DeviceDirectory.of(level, manager);
            h.assertTrue(directory.status() == NetworkStatus.CONNECTED && !directory.holding(), "" + directory.status());
            Set<String> covered = new HashSet<>(PINS.keySet());
            covered.addAll(ON_BOARD.keySet());
            h.assertTrue(covered.equals(DeviceAdapters.types()), "the tests cover every type");
            h.assertTrue(directory.devices().size() == PINS.size(), "all of them, once: " + directory.devices());
            h.assertTrue(directory.devices().stream().map(Device::id).distinct().count() == PINS.size(), "an id each");
            List<String> problems = new ArrayList<>();
            for (Device device : directory.devices()) check(level, directory, device, problems);
            h.assertTrue(problems.isEmpty(), String.join("; ", problems));
            values(h, directory, tank);
            h.succeed();
        });
    }

    /** Two joined tables and an Avionics Computer: each module is a device, and keeps its id. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theModulesOfATableAreDevices(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos manager = at(h, 3, 1, 3), first = at(h, 1, 1, 1), second = at(h, 2, 1, 1), computer = at(h, 5, 1, 1);
        level.setBlockAndUpdate(manager, ModBlocks.IO_MANAGER.get().defaultBlockState());
        level.setBlockAndUpdate(first.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(first, ModBlocks.MODULAR_TABLE_BASE.get().defaultBlockState());
        level.setBlockAndUpdate(second.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(second, ModBlocks.MODULAR_TABLE_BASE.get().defaultBlockState());
        level.setBlockAndUpdate(computer, ModBlocks.AVIONICS_COMPUTER.get().defaultBlockState());
        var deck = (ModularTableBlockEntity) level.getBlockEntity(first);
        var side = (ModularTableBlockEntity) level.getBlockEntity(second);
        h.assertTrue(deck.placeSwitch(0, 0) && deck.placeButton(1, 0) && deck.placeDial(2, 0) && deck.placeLamp(0, 1)
                && deck.placeBuzzer(1, 1) && side.placeFmsModule(0, 0, new com.radaeli.aeronauticsflybyinstruments.fms.FmsModuleData()), "modules placed");
        side.addFmsWaypoint(0, 0, "Home", second.getX() + 30.5, 70, second.getZ() + 0.5);
        side.selectFmsWaypoint(0, 0, side.fmsAt(0, 0).orElseThrow().data().waypoints().getFirst().id());
        BlockPos top = connector(h, manager, Direction.UP);
        wire(h, top, connector(h, first, Direction.NORTH));
        wire(h, top, connector(h, computer, Direction.UP));
        h.runAfterDelay(12, () -> {
            var directory = DeviceDirectory.of(level, manager);
            List<String> problems = new ArrayList<>();
            h.assertTrue(directory.devices().stream().map(Device::type).sorted().toList()
                    .equals(ON_BOARD.keySet().stream().sorted().toList()), "each once: " + directory.devices());
            for (Device device : directory.devices()) check(level, directory, device, problems);
            h.assertTrue(problems.isEmpty(), String.join("; ", problems));
            var fms = directory.sample(level, only(h, directory, "fms"));
            h.assertTrue(Math.abs(number(h, fms, "distance") - 30) < 1 && Math.abs(number(h, fms, "bearing") - 90) < 2
                    && fms.value("waypoint").value().equals("Home"), "the way home: " + fms.values());
            var lamp = only(h, directory, "flight_deck_lamp");
            var tag = deck.saveWithFullMetadata(level.registryAccess());
            deck.loadWithComponents(tag, level.registryAccess());
            h.assertTrue(only(h, DeviceDirectory.of(level, manager), "flight_deck_lamp").id().equals(lamp.id()), "the id is saved");
            deck.removeModule(0, 1);
            h.assertTrue(DeviceDirectory.of(level, manager).devices().stream().noneMatch(each -> each.type().equals("flight_deck_lamp")),
                    "a removed module leaves the list at once");
            deck.placeLamp(2, 2);
            h.assertTrue(!only(h, DeviceDirectory.of(level, manager), "flight_deck_lamp").id().equals(lamp.id()), "a new one is another");
            h.succeed();
        });
    }

    private static BlockState faced(BlockState scanner) {
        return scanner.hasProperty(BlockStateProperties.FACING) ? scanner.setValue(BlockStateProperties.FACING, Direction.EAST)
                : scanner.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST);
    }

    /** The channels are the written ones, each has a name, and the value obeys the description. */
    private static void check(net.minecraft.world.level.Level level, DeviceDirectory directory, Device device, List<String> problems) {
        var specs = directory.reads(level, device);
        var sample = directory.sample(level, device);
        Set<String> expected = new HashSet<>(Arrays.asList(PINS.getOrDefault(device.type(), ON_BOARD.getOrDefault(device.type(), "")).trim().split(" ")));
        Set<String> listed = new HashSet<>(specs.stream().map(ChannelSpec::id).toList());
        if (!listed.equals(expected)) problems.add(device.type() + " lists " + listed + " not " + expected);
        if (!sample.values().keySet().equals(listed)) problems.add(device.type() + " reads " + sample.values().keySet());
        List<ChannelSpec> all = new ArrayList<>(specs);
        all.addAll(directory.inputs(level, device));
        for (ChannelSpec spec : all) {
            String name = device.type() + "." + spec.id();
            String key = "gui.aeronautics_fly_by_instruments.io.";
            if (!Language.getInstance().has(key + "channel." + spec.id())) problems.add(name + " has no name");
            for (String option : spec.options()) {
                if (!Language.getInstance().has(key + "option." + spec.id() + "." + option)) problems.add(name + " " + option + " has no name");
            }
            Object value = sample.value(spec.id()).value();
            if (value == null) continue;
            ValueType type = value instanceof Double ? ValueType.NUMBER : value instanceof Boolean ? ValueType.BOOL
                    : spec.type() == ValueType.OPTION && spec.options().contains(value) ? ValueType.OPTION : ValueType.TEXT;
            if (type != spec.type()) problems.add(name + " is a " + spec.type() + ", read " + value);
            if (value instanceof Double number && spec.range() != null
                    && (number < spec.range().min() || number > spec.range().max())) problems.add(name + " out of range: " + number);
        }
    }

    private static void values(GameTestHelper h, DeviceDirectory directory, BlockPos tank) {
        var level = h.getLevel();
        var radar = directory.sample(level, only(h, directory, "radar_altimeter"));
        h.assertTrue(Boolean.TRUE.equals(radar.value("operating").value()), "the altimeter runs");
        h.assertTrue(number(h, radar, "age") <= 10, "and read a moment ago: " + radar.value("age"));
        h.assertTrue(number(h, radar, "signal_max") == 32 && radar.value("output_mode").value().equals("faces"), "its settings");

        var scanner = only(h, directory, "terrain_scanner");
        var scan = ((TerrainScannerBlockEntity) level.getBlockEntity(scanner.pos())).reading();
        var sample = directory.sample(level, scanner);
        h.assertTrue(!scan.contacts().isEmpty() && number(h, sample, "contacts") == scan.contacts().size(), "sees the manager: " + scan);
        h.assertTrue(number(h, sample, "nearest") == number(h, sample, "contact_distance"), "the first contact is the nearest");
        double before = 0;
        for (int i = 1; i <= scan.contacts().size(); i++) {
            double distance = number(h, sample.with(Map.of("contact", (double) i)), "contact_distance");
            h.assertTrue(distance >= before, "nearest first");
            before = distance;
        }
        var past = sample.with(Map.of("contact", scan.contacts().size() + 1.0));
        h.assertTrue(Boolean.FALSE.equals(past.value("contact_exists").value())
                && past.value("contact_distance").missing() == NoReading.NO_TARGET, "no contact past the last: " + past.values());

        var unit = directory.sample(level, only(h, directory, "attitude_reference_unit"));
        h.assertTrue(Boolean.TRUE.equals(unit.value("on_ground").value()) && unit.value("status").value().equals("ground"), "not on an aircraft");
        h.assertTrue(number(h, unit, "altitude") == number(h, unit, "altitude_raw") - number(h, unit, "sea_level"), "above the sea");

        var speed = directory.sample(level, only(h, directory, "velocity_sensor"));
        h.assertTrue(speed.value("speed").missing() == NoReading.UNAVAILABLE, "no speed outside an aircraft: " + speed.value("speed"));

        // The unit follows what is in the tank, and a device is read once a tick whoever asks.
        var probe = only(h, directory, "system_probe");
        var first = directory.sample(level, probe);
        h.assertTrue(number(h, first, "amount") == 0, "empty: " + first.values());
        level.getCapability(Capabilities.FluidHandler.BLOCK, tank, null)
                .fill(new FluidStack(Fluids.WATER, 2000), IFluidHandler.FluidAction.EXECUTE);
        h.assertTrue(directory.sample(level, probe) == first, "the same sample within the tick");
        h.assertTrue(DeviceDirectory.of(level, probe.pos()).sample(level, probe) == first, "from any origin");
        var amount = directory.reads(level, probe).stream().filter(spec -> spec.id().equals("amount")).findFirst().orElseThrow();
        h.assertTrue(amount.unit().equals("mB") && amount.range().max() == number(h, first, "capacity"), "" + amount);
    }

    @GameTest(template = "empty")
    public static void theNextTickReadsAgainAndAMissingDeviceSaysSo(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos manager = at(h, 1, 1, 1), host = at(h, 5, 1, 1);
        level.setBlockAndUpdate(manager, ModBlocks.IO_MANAGER.get().defaultBlockState());
        level.setBlockAndUpdate(host, Blocks.COMPOSTER.defaultBlockState());
        port(h, host.above());
        wire(h, connector(h, manager, Direction.UP), host.above());
        h.runAfterDelay(2, () -> {
            var device = only(h, DeviceDirectory.of(level, manager), "io_port");
            h.assertTrue(number(h, DeviceDirectory.of(level, manager).sample(level, device), "level") == 0, "empty");
            level.setBlockAndUpdate(host, Blocks.COMPOSTER.defaultBlockState().setValue(BlockStateProperties.LEVEL_COMPOSTER, 5));
            h.runAfterDelay(1, () -> {
                h.assertTrue(number(h, DeviceDirectory.of(level, manager).sample(level, device), "level") == 5, "read on the spot");
                level.setBlockAndUpdate(host, Blocks.REDSTONE_LAMP.defaultBlockState());
                h.runAfterDelay(1, () -> {
                    var directory = DeviceDirectory.of(level, manager);
                    h.assertTrue(directory.sample(level, device).value("level").missing() == NoReading.NO_CHANNEL, "another block now");
                    h.assertTrue(directory.reads(level, device).stream().anyMatch(spec -> spec.id().equals("lit")), "and its channels");
                    level.destroyBlock(host.above(), false);
                    h.runAfterDelay(1, () -> {
                        var after = DeviceDirectory.of(level, manager);
                        h.assertTrue(after.sample(level, device).value("lit").missing() == NoReading.OFF_NETWORK, "gone");
                        h.assertTrue(after.find(device.ref()).status() == DeviceRef.Status.MISSING, "" + after.devices());
                        h.succeed();
                    });
                });
            });
        });
    }

    @GameTest(template = "empty")
    public static void anIdIsSavedWithTheBlock(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos pos = at(h, 2, 1, 2);
        for (BlockState state : List.of(ModBlocks.RADAR_ALTIMETER.get().defaultBlockState(), ModBlocks.SYSTEM_PROBE.get().defaultBlockState(),
                ModBlocks.IO_PORT.get().defaultBlockState(), AllBlocks.SPEEDOMETER.getDefaultState(),
                BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("simulated", "velocity_sensor")).defaultBlockState())) {
            level.setBlock(pos, state, 2);
            BlockEntity entity = level.getBlockEntity(pos);
            UUID id = DeviceIds.of(entity);
            h.assertTrue(id.equals(DeviceIds.of(entity)), "given once: " + state);
            var loaded = BlockEntity.loadStatic(pos, state, entity.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
            h.assertTrue(id.equals(DeviceIds.of(loaded)), "kept by " + state);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
        h.succeed();
    }

    /** An aircraft is taken into a sublevel and back: the blocks are copied twice and the ids stay. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void idsSurviveAssemblyAndDisassembly(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos manager = at(h, 2, 2, 2), radar = manager.east(), gauge = manager.west(), lamp = manager.south();
        level.setBlockAndUpdate(manager, ModBlocks.IO_MANAGER.get().defaultBlockState());
        level.setBlockAndUpdate(radar, ModBlocks.RADAR_ALTIMETER.get().defaultBlockState());
        level.setBlockAndUpdate(gauge, AllBlocks.SPEEDOMETER.getDefaultState());
        level.setBlockAndUpdate(lamp, Blocks.REDSTONE_LAMP.defaultBlockState());
        port(h, lamp.above());
        BlockPos top = connector(h, manager, Direction.UP);
        BlockPos atRadar = connector(h, radar, Direction.UP), atGauge = connector(h, gauge, Direction.UP);
        for (BlockPos end : List.of(atRadar, atGauge, lamp.above())) wire(h, top, end);
        h.runAfterDelay(2, () -> {
            var before = refs(DeviceDirectory.of(level, manager));
            h.assertTrue(before.size() == 3, "three devices: " + before);
            var blocks = List.of(manager, radar, gauge, lamp, lamp.above(), top, atRadar, atGauge);
            var aircraft = SubLevelAssemblyHelper.assembleBlocks(level, manager, blocks, new BoundingBox3i(gauge, atRadar.south()));
            BlockPos inside = find(aircraft.getPlot().getBoundingBox(), level);
            h.assertTrue(inside != null && level.getBlockState(manager).isAir(), "the blocks moved");
            h.runAfterDelay(3, () -> {
                h.assertTrue(refs(DeviceDirectory.of(level, inside)).equals(before), "on the aircraft: "
                        + refs(DeviceDirectory.of(level, inside)) + " not " + before);
                SimAssemblyHelper.disassembleSubLevel(level, aircraft, inside, manager, Rotation.NONE, false);
                h.runAfterDelay(3, () -> {
                    h.assertTrue(level.getBlockState(manager).is(ModBlocks.IO_MANAGER.get()), "back in the world");
                    h.assertTrue(refs(DeviceDirectory.of(level, manager)).equals(before), "and again: "
                            + refs(DeviceDirectory.of(level, manager)) + " not " + before);
                    h.succeed();
                });
            });
        });
    }

    private static Set<DeviceRef> refs(DeviceDirectory directory) {
        return new HashSet<>(directory.devices().stream().map(Device::ref).toList());
    }

    static BlockPos find(dev.ryanhcode.sable.companion.math.BoundingBox3ic box, net.minecraft.world.level.Level level) {
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (level.getBlockState(pos).is(ModBlocks.IO_MANAGER.get())) return pos.immutable();
        }
        return null;
    }

    /** Prints {@code from} at {@code to} the way a Schematicannon does in survival. */
    private static void print(GameTestHelper h, BlockPos from, BlockPos to) {
        var level = h.getLevel();
        var state = level.getBlockState(from);
        var data = BlockHelper.prepareBlockEntityData(level, state, level.getBlockEntity(from));
        BlockHelper.placeSchematicBlock(level, state, to, new ItemStack(state.getBlock()), data);
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aSchematicCopyKeepsSettingsButNoFreeWire(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos manager = at(h, 3, 1, 3), lamp = at(h, 0, 1, 0), tank = at(h, 0, 1, 3), radar = at(h, 0, 1, 6);
        level.setBlockAndUpdate(manager, ModBlocks.IO_MANAGER.get().defaultBlockState());
        level.setBlockAndUpdate(lamp, Blocks.REDSTONE_LAMP.defaultBlockState());
        level.setBlockAndUpdate(tank, AllBlocks.FLUID_TANK.getDefaultState());
        level.setBlockAndUpdate(radar, ModBlocks.RADAR_ALTIMETER.get().defaultBlockState());
        port(h, lamp.above());
        level.setBlockAndUpdate(tank.above(), ModBlocks.SYSTEM_PROBE.get().defaultBlockState());
        var port = (IoPortBlockEntity) level.getBlockEntity(lamp.above());
        port.setName("Beacon port");
        h.assertTrue(port.setLabel("lit", "Beacon").ok(), "labelled");
        ((SystemProbeBlockEntity) level.getBlockEntity(tank.above()))
                .applyConfig(SystemProbeConfig.DEFAULT.withLabel("Fuel L").withThresholds(40, 10));
        BlockPos top = connector(h, manager, Direction.UP);
        wire(h, top, lamp.above());
        wire(h, top, tank.above());
        wire(h, top, connector(h, radar, Direction.UP));
        h.runAfterDelay(2, () -> {
            var originals = refs(DeviceDirectory.of(level, manager));
            h.assertTrue(originals.size() == 3, "three devices: " + originals);
            // The copy stands 6 blocks to the east, for the ports and the probe on hosts of their own.
            level.setBlockAndUpdate(lamp.east(6), Blocks.REDSTONE_LAMP.defaultBlockState());
            level.setBlockAndUpdate(tank.east(6), AllBlocks.FLUID_TANK.getDefaultState());
            for (BlockPos from : List.of(lamp.above(), tank.above(), radar)) print(h, from, from.east(6));
            var copy = (IoPortBlockEntity) level.getBlockEntity(lamp.above().east(6));
            h.assertTrue(copy.name().equals("Beacon port") && copy.label("lit").equals("Beacon"), "name and labels: " + copy.labels());
            h.assertTrue(copy.portId().equals(port.portId()), "and the id a flow points to");
            var probe = (SystemProbeBlockEntity) level.getBlockEntity(tank.above().east(6));
            h.assertTrue(probe.config().label().equals("Fuel L") && probe.config().cautionPercent() == 40, "" + probe.config());
            for (WireNodeBlockEntity node : List.<WireNodeBlockEntity>of(copy, probe)) h.assertTrue(node.routes().isEmpty(), "no wire came along");

            // Both on one cable: the position tells the two apart, and a position that fits neither is not guessed.
            wire(h, top, copy.getBlockPos());
            wire(h, top, probe.getBlockPos());
            wire(h, top, connector(h, radar.east(6), Direction.UP));
            h.runAfterDelay(2, () -> {
                var directory = DeviceDirectory.of(level, manager);
                h.assertTrue(directory.devices().size() == 6, "six devices: " + directory.devices());
                for (DeviceRef ref : originals) {
                    var match = directory.find(ref);
                    h.assertTrue(match.status() == DeviceRef.Status.FOUND && match.device().ref().equals(ref), "the original: " + match);
                    var other = new DeviceRef(ref.id(), ref.offset().east(6));
                    h.assertTrue(directory.find(other).device().ref().equals(other), "the copy: " + other);
                    h.assertTrue(directory.find(new DeviceRef(ref.id(), ref.offset().above(9))).status()
                            == DeviceRef.Status.AMBIGUOUS, "neither");
                }
                h.succeed();
            });
        });
    }
}
