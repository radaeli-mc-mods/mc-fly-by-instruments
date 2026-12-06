package com.radaeli.aeronauticsflybyinstruments.gametest;

import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsComputerBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import com.radaeli.aeronauticsflybyinstruments.fms.FmsModuleData;
import com.radaeli.aeronauticsflybyinstruments.fms.FmsWaypoint;
import com.radaeli.aeronauticsflybyinstruments.integration.display.ModDisplaySources;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.sensor.AbstractTerrainScannerBlock;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.simibubi.create.content.trains.display.FlapDisplayBlock;
import com.simibubi.create.content.trains.display.FlapDisplayBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkBlock;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkBlockEntity;
import com.simibubi.create.content.redstone.nixieTube.NixieTubeBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Real Create Display Links reading each instrument and writing to real targets, on a server. The
 * blocks sit in the plain test level, not on an Aeronautics sublevel.
 */
@GameTestHolder("aeronautics_fly_by_instruments")
@PrefixGameTestTemplate(false)
public final class DisplayLinkGameTests {
    private static final int SETTLE_TICKS = 40;

    /** A Display Link against the north face of {@code source}, writing to a sign two blocks further north. */
    private static BlockPos link(GameTestHelper h, BlockPos source, DisplaySource displaySource, int format) {
        BlockPos link = source.north();
        BlockPos sign = link.north(2);
        h.setBlock(sign.below(), Blocks.STONE);
        h.setBlock(sign, Blocks.OAK_SIGN);
        configure(h, link, source, sign, displaySource, format);
        return sign;
    }

    private static void configure(GameTestHelper h, BlockPos link, BlockPos source, BlockPos target,
                                  DisplaySource displaySource, int format) {
        Direction facing = Direction.getNearest(link.getX() - source.getX(), link.getY() - source.getY(),
                link.getZ() - source.getZ());
        h.setBlock(link, AllBlocks.DISPLAY_LINK.getDefaultState().setValue(DisplayLinkBlock.FACING, facing));
        var entity = (DisplayLinkBlockEntity) h.getBlockEntity(link);
        var registries = h.getLevel().registryAccess();
        CompoundTag tag = entity.saveWithoutMetadata(registries);
        tag.put("TargetOffset", NbtUtils.writeBlockPos(target.subtract(link)));
        tag.putInt("TargetLine", 0);
        CompoundTag config = new CompoundTag();
        var id = ModDisplaySources.SOURCES.getEntries().stream().filter(entry -> entry.get() == displaySource)
                .findFirst().orElseThrow().getId();
        config.putString("Id", id.toString());
        config.putInt("Format", format);
        tag.put("Source", config);
        entity.loadWithComponents(tag, registries);
    }

    private static List<String> sign(GameTestHelper h, BlockPos pos) {
        var entity = (SignBlockEntity) h.getBlockEntity(pos);
        return IntStream.range(0, 4).mapToObj(line -> entity.getFrontText().getMessage(line, false).getString())
                .toList();
    }

    private static void expect(GameTestHelper h, BlockPos sign, String... lines) {
        List<String> shown = sign(h, sign).subList(0, lines.length);
        h.assertTrue(shown.equals(List.of(lines)), "Sign shows " + shown + " instead of " + List.of(lines));
    }

    private static void place(GameTestHelper h, BlockPos pos, Block block) {
        h.setBlock(pos.below(), Blocks.STONE);
        h.setBlock(pos, block);
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void altimeterReachesSignsAndNixieTubes(GameTestHelper h) {
        BlockPos radar = new BlockPos(2, 5, 4);
        platform(h, 1, Blocks.STONE);
        h.setBlock(radar, ModBlocks.RADAR_ALTIMETER.get());
        BlockPos sign = link(h, radar, ModDisplaySources.RADAR_ALTIMETER.get(), 0);

        BlockPos nixie = new BlockPos(4, 5, 4);
        h.setBlock(nixie.below(), Blocks.STONE);
        h.setBlock(nixie, AllBlocks.ORANGE_NIXIE_TUBE.getDefaultState());
        configure(h, radar.east(), radar, nixie, ModDisplaySources.RADAR_ALTIMETER.get(), 1);

        h.runAfterDelay(SETTLE_TICKS, () -> {
            expect(h, sign, "AGL: 3 m");
            var tube = (NixieTubeBlockEntity) h.getBlockEntity(nixie);
            String shown = tube.getFullText().getString();
            h.assertTrue(shown.equals("3"), "Nixie tube shows '" + shown + "'");
            // Raising the ground must replace the reading, not freeze it.
            platform(h, 2, Blocks.STONE);
        });
        h.runAfterDelay(SETTLE_TICKS * 2, () -> {
            expect(h, sign, "AGL: 2 m");
            h.succeed();
        });
    }

    /** Ground wide enough for the altimeter's whole beam: it reports the median of nine casts. */
    private static void platform(GameTestHelper h, int y, Block block) {
        for (int x = 0; x <= 4; x++) for (int z = 2; z <= 6; z++) h.setBlock(new BlockPos(x, y, z), block);
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void scannersReportObstacles(GameTestHelper h) {
        BlockPos basic = new BlockPos(1, 3, 3);
        place(h, basic, ModBlocks.TERRAIN_SCANNER.get());
        h.setBlock(basic, ModBlocks.TERRAIN_SCANNER.get().defaultBlockState()
                .setValue(AbstractTerrainScannerBlock.FACING, Direction.SOUTH));
        for (int x = 0; x <= 2; x++) for (int y = 2; y <= 4; y++) h.setBlock(new BlockPos(x, y, 6), Blocks.STONE);
        BlockPos basicSign = link(h, basic, ModDisplaySources.TERRAIN_SCANNER.get(), 0);

        BlockPos advanced = new BlockPos(5, 3, 3);
        place(h, advanced, ModBlocks.TERRAIN_SCANNER_ADVANCED.get());
        h.setBlock(advanced, ModBlocks.TERRAIN_SCANNER_ADVANCED.get().defaultBlockState()
                .setValue(AbstractTerrainScannerBlock.FACING, Direction.SOUTH));
        for (int x = 4; x <= 6; x++) for (int y = 2; y <= 4; y++) h.setBlock(new BlockPos(x, y, 6), Blocks.STONE);
        BlockPos advancedSign = link(h, advanced, ModDisplaySources.TERRAIN_SCANNER.get(), 0);

        h.runAfterDelay(SETTLE_TICKS, () -> {
            String first = sign(h, basicSign).getFirst();
            h.assertTrue(first.equals("OBS: 2 m"), "Basic scanner shows '" + first + "'");
            String sectors = sign(h, advancedSign).getFirst();
            h.assertTrue(sectors.matches("L\\S+ F2 R\\S+"), "Advanced scanner shows '" + sectors + "'");
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void attitudeAndComputerReportTheirState(GameTestHelper h) {
        BlockPos unit = new BlockPos(1, 2, 4);
        place(h, unit, ModBlocks.ATTITUDE_REFERENCE_UNIT.get());
        BlockPos attitudeSign = link(h, unit, ModDisplaySources.ATTITUDE.get(), 0);
        BlockPos computer = new BlockPos(5, 2, 4);
        place(h, computer, ModBlocks.AVIONICS_COMPUTER.get());
        BlockPos gpwsSign = link(h, computer, ModDisplaySources.GPWS_STATUS.get(), 0);

        h.runAfterDelay(SETTLE_TICKS, () -> {
            expect(h, attitudeSign, "HDG 000°", "P +00° R +00°");
            expect(h, gpwsSign, "GPWS: INOP", "SENSORS: NONE", "", "");
            // The self-test must reach the sign and leave it again.
            ((AvionicsComputerBlockEntity) h.getBlockEntity(computer)).startTest();
        });
        h.runAfterDelay(SETTLE_TICKS + 15, () -> {
            expect(h, gpwsSign, "GPWS: TEST");
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 140)
    public static void computerFillsAPoweredDisplayBoard(GameTestHelper h) {
        BlockPos computer = new BlockPos(1, 2, 4);
        place(h, computer, ModBlocks.AVIONICS_COMPUTER.get());
        BlockPos board = new BlockPos(4, 2, 4);
        h.setBlock(board, AllBlocks.DISPLAY_BOARD.getDefaultState()
                .setValue(FlapDisplayBlock.HORIZONTAL_FACING, Direction.NORTH));
        // The board is a cogwheel: a motor drives it through a cogwheel beside it, above its minimum speed.
        h.setBlock(board.east(), AllBlocks.COGWHEEL.getDefaultState()
                .setValue(BlockStateProperties.AXIS, Direction.Axis.Z));
        h.setBlock(board.east().south(), AllBlocks.CREATIVE_MOTOR.getDefaultState()
                .setValue(CreativeMotorBlock.FACING, Direction.NORTH));
        h.runAfterDelay(2, () -> ((CreativeMotorBlockEntity) h.getBlockEntity(board.east().south()))
                .getBehaviour(ScrollValueBehaviour.TYPE).setValue(64));
        configure(h, computer.north(), computer, board, ModDisplaySources.GPWS_STATUS.get(), 0);

        h.runAfterDelay(SETTLE_TICKS, () -> {
            List<String> rows = board(h, board);
            h.assertTrue(rows.equals(List.of("GPWS: INOP", "SENSORS: NONE")), "Display Board shows " + rows
                    + " at speed " + ((FlapDisplayBlockEntity) h.getBlockEntity(board)).getSpeed());
            ((AvionicsComputerBlockEntity) h.getBlockEntity(computer)).startTest();
        });
        h.runAfterDelay(SETTLE_TICKS + 15, () -> {
            List<String> rows = board(h, board);
            h.assertTrue(rows.getFirst().equals("GPWS: TEST"), "Display Board shows " + rows);
            h.succeed();
        });
    }

    private static List<String> board(GameTestHelper h, BlockPos pos) {
        var entity = (FlapDisplayBlockEntity) h.getBlockEntity(pos);
        return entity.getLines().stream().map(line -> line.getSections().stream()
                .map(section -> section.getText() == null ? "" : section.getText().getString())
                .collect(Collectors.joining())).toList();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void fmsOfAJoinedPanelIsReportedAndCleared(GameTestHelper h) {
        BlockPos linked = new BlockPos(2, 2, 4);
        BlockPos neighbor = linked.east();
        place(h, linked, ModBlocks.MODULAR_TABLE_BASE.get());
        place(h, neighbor, ModBlocks.MODULAR_TABLE_BASE.get());
        var first = (ModularTableBlockEntity) h.getBlockEntity(linked);
        var second = (ModularTableBlockEntity) h.getBlockEntity(neighbor);
        h.assertTrue(first.placeFmsModule(0, 0, new FmsModuleData()), "idle FMS on the linked table");
        BlockPos target = h.absolutePos(linked).south(100);
        var waypoint = new FmsWaypoint(UUID.randomUUID(), "Base", h.getLevel().dimension().location().toString(),
                target.getX(), target.getY(), target.getZ());
        h.assertTrue(second.placeFmsModule(0, 0,
                new FmsModuleData(UUID.randomUUID(), List.of(waypoint), waypoint.id())), "FMS on the neighbor");
        BlockPos sign = link(h, linked, ModDisplaySources.FMS.get(), 0);

        h.runAfterDelay(SETTLE_TICKS, () -> {
            List<String> shown = sign(h, sign);
            h.assertTrue(shown.get(0).equals("DST: Base"), "Destination row shows " + shown);
            h.assertTrue(shown.get(1).matches("10[0-2] m · 1[78]\\d°"), "Course row shows " + shown);
            second.selectFmsWaypoint(0, 0, null);
        });
        h.runAfterDelay(SETTLE_TICKS * 2, () -> {
            expect(h, sign, "NO DEST", "");
            h.succeed();
        });
    }
}
