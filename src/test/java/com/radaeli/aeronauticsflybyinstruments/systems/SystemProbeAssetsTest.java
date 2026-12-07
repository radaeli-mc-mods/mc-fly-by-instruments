package com.radaeli.aeronauticsflybyinstruments.systems;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** System Probe model, blockstate and collision agree on every face (blockbench/system-probe). */
class SystemProbeAssetsTest {
    private static final String ROOT = "/assets/aeronautics_fly_by_instruments/";

    private JsonObject json(String path) throws Exception {
        try (var input = getClass().getResourceAsStream(path)) {
            assertNotNull(input, path);
            return JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    @Test
    void modelCuboidsAreTheCollisionBoxes() throws Exception {
        var elements = json(ROOT + "models/block/system_probe.json").getAsJsonArray("elements");
        assertEquals(SystemProbeBlock.BOXES.length, elements.size());
        for (int index = 0; index < elements.size(); index++) {
            var cube = elements.get(index).getAsJsonObject();
            var from = cube.getAsJsonArray("from");
            var to = cube.getAsJsonArray("to");
            double[] box = SystemProbeBlock.BOXES[index];
            for (int axis = 0; axis < 3; axis++) {
                assertEquals(box[axis], from.get(axis).getAsDouble());
                assertEquals(box[axis + 3], to.get(axis).getAsDouble());
            }
            assertFalse(cube.has("rotation"));
        }
    }

    @Test
    void blockstateCoversEveryFacingWithTheTurnsTheShapesAssume() throws Exception {
        var variants = json(ROOT + "blockstates/system_probe.json").getAsJsonObject("variants");
        assertEquals(6, variants.size());
        for (Direction facing : Direction.values()) {
            var variant = variants.getAsJsonObject("facing=" + facing.getName());
            assertNotNull(variant, facing.getName());
            int x = variant.has("x") ? variant.get("x").getAsInt() : 0;
            int y = variant.has("y") ? variant.get("y").getAsInt() : 0;
            // The model's top (0, 1, 0) turned by the variant must point along the facing.
            var up = turn(0, 1, 0, x, y);
            assertArrayEquals(new int[]{facing.getStepX(), facing.getStepY(), facing.getStepZ()}, up, facing.getName());
            // The flange (y 0..1) sits against the block it reads.
            var flange = SystemProbeBlock.toFacing(facing, 8, 0, 8).subtract(8, 8, 8);
            assertEquals(-8 * facing.getStepX(), flange.x, 1e-9);
            assertEquals(-8 * facing.getStepY(), flange.y, 1e-9);
            assertEquals(-8 * facing.getStepZ(), flange.z, 1e-9);
        }
    }

    /** Minecraft's blockstate rotation: x first (about X), then y (about Y), both clockwise in its convention. */
    private static int[] turn(int vx, int vy, int vz, int x, int y) {
        int[] v = {vx, vy, vz};
        for (int i = 0; i < (x / 90) % 4; i++) v = new int[]{v[0], v[2], -v[1]};
        for (int i = 0; i < (y / 90) % 4; i++) v = new int[]{-v[2], v[1], v[0]};
        return v;
    }

    @Test
    void lootRecipeAndTagsExist() throws Exception {
        assertNotNull(json("/data/aeronautics_fly_by_instruments/loot_table/blocks/system_probe.json"));
        assertNotNull(json("/data/aeronautics_fly_by_instruments/recipe/system_probe.json"));
        assertTrue(json("/data/minecraft/tags/block/mineable/pickaxe.json").getAsJsonArray("values").toString()
                .contains("aeronautics_fly_by_instruments:system_probe"));
        assertNotNull(json(ROOT + "models/item/system_probe.json"));
    }
}
