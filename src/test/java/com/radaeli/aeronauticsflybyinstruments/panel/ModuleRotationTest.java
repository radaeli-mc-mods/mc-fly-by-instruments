package com.radaeli.aeronauticsflybyinstruments.panel;

import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import com.radaeli.aeronauticsflybyinstruments.block.ModularTableBaseBlock;
import com.radaeli.aeronauticsflybyinstruments.fms.FmsModuleData;
import com.radaeli.aeronauticsflybyinstruments.network.SetModuleRotationPayload;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class ModuleRotationTest {
    private static final HolderLookup.Provider REGISTRIES = HolderLookup.Provider.create(Stream.empty());

    private static ModularTableBlockEntity table() {
        return new ModularTableBlockEntity(new BlockPos(3, 4, 5), ModBlocks.MODULAR_TABLE_BASE.get()
                .defaultBlockState().setValue(ModularTableBaseBlock.FACING, Direction.UP));
    }

    private static boolean place(ModularTableBlockEntity table, String type, int rotation) {
        return table.placeRotated(type, 0, 0, rotation, type.equals("fms") ? new FmsModuleData() : null,
                Direction.EAST);
    }

    @Test void everyModuleTypeKeepsItsRotationAndFootprintThroughSaveAndLoad() {
        for (String type : ModuleRotation.TYPES) for (int rotation = 0; rotation < 4; rotation++) {
            var original = table();
            assertTrue(place(original, type, rotation), type + " " + rotation);
            var module = original.grid().modules().getFirst();
            var base = ModuleRotation.baseSize(type);
            boolean sideways = rotation % 2 == 1;
            assertEquals(rotation, module.rotation(), type);
            assertEquals(sideways ? base.height() : base.width(), module.width(), type + " " + rotation);
            assertEquals(sideways ? base.width() : base.height(), module.height(), type + " " + rotation);
            var restored = table();
            restored.loadCustomOnly(original.saveWithoutMetadata(REGISTRIES), REGISTRIES);
            assertEquals(original.grid().modules(), restored.grid().modules(), type + " " + rotation);
            if (type.equals("fms")) assertTrue(restored.fmsAt(0, 0).isPresent());
        }
    }

    @Test void theTwoByTwoAltitudeInstrumentsAreTwoByTwoAndTheSmallOnesOneByOne() {
        for (String type : new String[]{PanelCoordinates.ALTIMETER_2X2, PanelCoordinates.VERTICAL_SPEED_INDICATOR_2X2}) {
            assertTrue(ModuleRotation.TYPES.contains(type), type);
            assertEquals(new ModuleRotation.Size(2, 2), ModuleRotation.baseSize(type), type);
        }
        assertEquals(new ModuleRotation.Size(1, 1), ModuleRotation.baseSize(PanelCoordinates.ALTIMETER));
        assertEquals(new ModuleRotation.Size(1, 1), ModuleRotation.baseSize(PanelCoordinates.VERTICAL_SPEED_INDICATOR));
    }

    @Test void theTurnCoordinatorIsOneByOneAndItsTwoByTwoTwoByTwo() {
        assertTrue(ModuleRotation.TYPES.contains(PanelCoordinates.TURN_COORDINATOR));
        assertTrue(ModuleRotation.TYPES.contains(PanelCoordinates.TURN_COORDINATOR_2X2));
        assertEquals(new ModuleRotation.Size(1, 1), ModuleRotation.baseSize(PanelCoordinates.TURN_COORDINATOR));
        assertEquals(new ModuleRotation.Size(2, 2), ModuleRotation.baseSize(PanelCoordinates.TURN_COORDINATOR_2X2));
    }

    @Test void configuringAModuleKeepsItsRotation() {
        var table = table();
        assertTrue(place(table, "buzzer", 3));
        assertTrue(table.saveAlertDraft(0, 0, "gpws", "gpws.any", 3, "test", .5, 40));
        assertTrue(table.setBuzzerVolume(0, 0, 60));
        assertEquals(3, table.grid().modules().getFirst().rotation());
    }

    @Test void savesWithoutARotationKeepTheirFootprintsLook() {
        var original = table();
        assertTrue(original.placeLamp2x1(0, 0, true));
        var saved = original.saveWithoutMetadata(REGISTRIES);
        entry(saved).remove("Rotation");
        var restored = table();
        restored.loadCustomOnly(saved, REGISTRIES);
        assertEquals(1, restored.grid().modules().getFirst().rotation());
    }

    @Test void aRotationThatContradictsTheFootprintFollowsTheFootprint() {
        var original = table();
        assertTrue(place(original, "lamp_2x1", 0));
        var saved = original.saveWithoutMetadata(REGISTRIES);
        entry(saved).putInt("Rotation", 1);
        var restored = table();
        restored.loadCustomOnly(saved, REGISTRIES);
        assertEquals(0, restored.grid().modules().getFirst().rotation());
    }

    @Test void aSidewaysFmsIsNotMistakenForTheOldTwoByTwoOne() {
        var original = table();
        assertTrue(place(original, "fms", 1));
        var restored = table();
        restored.loadCustomOnly(original.saveWithoutMetadata(REGISTRIES), REGISTRIES);
        var module = restored.grid().modules().getFirst();
        assertEquals(3, module.width());
        assertEquals(2, module.height());
    }

    @Test void theIndicatorTurnsOnTopOfItsFacingAndOtherModulesFromThePanel() {
        var indicator = new PanelGrid.Module(PanelCoordinates.ATTITUDE_INDICATOR, 0, 0, 2, 2, "test", .5, "test",
                "gpws.any", 2, 100, Direction.EAST, 1);
        assertEquals(PanelCoordinates.attitudeTurn(Direction.UP, Direction.EAST) + 90,
                PanelCoordinates.moduleTurn(Direction.UP, indicator), 1e-9);
        var toggle = new PanelGrid.Module(PanelInputData.SWITCH, 0, 0, 1, 1, "test", .5, "test",
                "gpws.any", 2, 100, Direction.EAST, 2);
        assertEquals(180, PanelCoordinates.moduleTurn(Direction.UP, toggle), 1e-9);
    }

    @Test void aQuarterTurnMovesTheModuleTopCounterclockwise() {
        var top = PanelCoordinates.turned(new Vec3(0, 0, -1), 90);
        assertEquals(-1, top.x, 1e-9);
        assertEquals(0, top.z, 1e-9);
    }

    @Test void rotationsWrapAndTravelTheNetwork() {
        assertEquals(3, ModuleRotation.normalize(-1));
        assertEquals(0, ModuleRotation.normalize(4));
        var buffer = Unpooled.buffer();
        var payload = new SetModuleRotationPayload(PanelInputData.SWITCH, 3);
        SetModuleRotationPayload.STREAM_CODEC.encode(buffer, payload);
        assertEquals(payload, SetModuleRotationPayload.STREAM_CODEC.decode(buffer));
    }

    private static CompoundTag entry(CompoundTag saved) {
        return saved.getList("Modules", Tag.TAG_COMPOUND).getCompound(0);
    }
}
