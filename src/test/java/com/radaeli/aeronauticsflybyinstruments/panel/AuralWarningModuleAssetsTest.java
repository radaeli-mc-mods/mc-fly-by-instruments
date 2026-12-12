package com.radaeli.aeronauticsflybyinstruments.panel;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Aural Warning Module 1x1 v1 (blockbench/aural-warning-module-1x1): a standing brass box on floor tables and the same
 * box lying down on wall and ceiling tables, one 16 x 16 atlas, LED lit by a texture swap (guide §9.2 and §9.4).
 */
class AuralWarningModuleAssetsTest {
    private static final String ROOT = "/assets/aeronautics_fly_by_instruments/";
    private static final String NS = "aeronautics_fly_by_instruments:block/";
    private static final Map<String, int[]> FACE_AXES = Map.of(
            "north", new int[]{0, 1}, "south", new int[]{0, 1}, "east", new int[]{2, 1},
            "west", new int[]{2, 1}, "up", new int[]{0, 2}, "down", new int[]{0, 2});
    /** Model name -> height of its top (the grille: PanelSpatial emitter height). */
    private static final Map<String, Integer> MODELS = Map.of(
            "aural_warning_module_1x1", 4, "aural_warning_module_1x1_speaking", 4,
            "aural_warning_module_1x1_flat", 3, "aural_warning_module_1x1_flat_speaking", 3);

    private JsonObject json(String path) throws Exception {
        try (var input = getClass().getResourceAsStream(ROOT + path)) {
            assertNotNull(input, path);
            return JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private BufferedImage atlas(String name) throws Exception {
        try (var input = getClass().getResourceAsStream(ROOT + "textures/block/" + name + ".png")) {
            assertNotNull(input, name);
            return ImageIO.read(input);
        }
    }

    @Test
    void everyModelIsAnUnrotatedFourByFourHousingOnIntegerCoordinates() throws Exception {
        for (var entry : MODELS.entrySet()) {
            var name = entry.getKey();
            var elements = json("models/block/" + name + ".json").getAsJsonArray("elements");
            assertTrue(elements.size() >= 2 && elements.size() <= 5, name + ": 1x1 modules use 2-5 cubes");
            int minX = 16, maxX = 0, minZ = 16, maxZ = 0, minY = 16, maxY = 0;
            for (var element : elements) {
                var cube = element.getAsJsonObject();
                assertFalse(cube.has("rotation"), name + ": no rotated cuboids");
                var from = cube.getAsJsonArray("from");
                var to = cube.getAsJsonArray("to");
                for (int axis = 0; axis < 3; axis++) {
                    for (var value : new double[]{from.get(axis).getAsDouble(), to.get(axis).getAsDouble()}) {
                        assertEquals(Math.rint(value), value, 1e-9, name + ": integer coordinates");
                    }
                }
                minX = Math.min(minX, from.get(0).getAsInt()); maxX = Math.max(maxX, to.get(0).getAsInt());
                minY = Math.min(minY, from.get(1).getAsInt()); maxY = Math.max(maxY, to.get(1).getAsInt());
                minZ = Math.min(minZ, from.get(2).getAsInt()); maxZ = Math.max(maxZ, to.get(2).getAsInt());
                for (var face : cube.getAsJsonObject("faces").entrySet()) {
                    var f = face.getValue().getAsJsonObject();
                    assertFalse(f.has("cullface"), name + ": module faces must not cull against the table");
                    var uv = f.getAsJsonArray("uv");
                    var axes = FACE_AXES.get(face.getKey());
                    assertEquals(to.get(axes[0]).getAsDouble() - from.get(axes[0]).getAsDouble(),
                            Math.abs(uv.get(2).getAsDouble() - uv.get(0).getAsDouble()), 1e-9, name + ": 1 texel per unit");
                    assertEquals(to.get(axes[1]).getAsDouble() - from.get(axes[1]).getAsDouble(),
                            Math.abs(uv.get(3).getAsDouble() - uv.get(1).getAsDouble()), 1e-9, name + ": 1 texel per unit");
                }
            }
            assertArrayEquals(new int[]{6, 10, 6, 10}, new int[]{minX, maxX, minZ, maxZ}, name + ": 4 x 4 housing");
            assertEquals(0, minY, name + ": mounting face at Y=0");
            assertEquals(entry.getValue(), maxY, name + ": top of the grille");
        }
    }

    @Test
    void emitterSitsOnTheGrilleOfEachMount() {
        assertEquals(4.0 / 16, PanelSpatial.emitterHeight(ModularTableBlockEntity.AURAL_WARNING, Direction.UP), 1e-9);
        for (var facing : new Direction[]{Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
            assertEquals(3.0 / 16, PanelSpatial.emitterHeight(ModularTableBlockEntity.AURAL_WARNING, facing), 1e-9);
        }
    }

    @Test
    void speakingModelsOnlySwapTheTexture() throws Exception {
        for (var base : new String[]{"aural_warning_module_1x1", "aural_warning_module_1x1_flat"}) {
            var idle = json("models/block/" + base + ".json");
            var speaking = json("models/block/" + base + "_speaking.json");
            assertEquals(idle.get("elements"), speaking.get("elements"), base + ": same geometry");
            assertEquals(NS + "aural_warning_module", idle.getAsJsonObject("textures").get("0").getAsString());
            assertEquals(NS + "aural_warning_module_speaking", speaking.getAsJsonObject("textures").get("0").getAsString());
        }
    }

    @Test
    void atlasesAreOpaqueSixteenSquareAndDifferOnlyInTheLed() throws Exception {
        var idle = atlas("aural_warning_module");
        var speaking = atlas("aural_warning_module_speaking");
        for (var image : new BufferedImage[]{idle, speaking}) {
            assertEquals(16, image.getWidth());
            assertEquals(16, image.getHeight());
        }
        int changed = 0;
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                assertEquals(255, idle.getRGB(x, y) >>> 24, "Opaque at " + x + "," + y);
                assertEquals(255, speaking.getRGB(x, y) >>> 24, "Opaque at " + x + "," + y);
                if (idle.getRGB(x, y) != speaking.getRGB(x, y)) {
                    // LED: the two middle pixels of the base top's front row, (5,3) and (6,3).
                    assertEquals(3, y, "Only the LED row changes");
                    assertTrue(x == 5 || x == 6, "Only the LED pixels change");
                    changed++;
                }
            }
        }
        assertEquals(2, changed, "The LED is 2 px");
    }

    @Test
    void itemPicksTheMountAndLedThroughCustomModelData() throws Exception {
        var item = json("models/item/aural_warning_module.json");
        assertEquals(NS + "aural_warning_module_1x1", item.get("parent").getAsString());
        // Vanilla's block view (y 225) shows the north face; the grille and the LED are on the south one.
        var gui = item.getAsJsonObject("display").getAsJsonObject("gui").getAsJsonArray("rotation");
        assertEquals(45, gui.get(1).getAsInt(), "The inventory icon shows the grille side");
        var expected = Map.of(1, "aural_warning_module_1x1_flat", 2, "aural_warning_module_1x1",
                3, "aural_warning_module_1x1_flat_speaking", 4, "aural_warning_module_1x1_speaking");
        var overrides = item.getAsJsonArray("overrides");
        assertEquals(expected.size(), overrides.size());
        for (var override : overrides) {
            var o = override.getAsJsonObject();
            int data = o.getAsJsonObject("predicate").get("custom_model_data").getAsInt();
            assertEquals(NS + expected.get(data), o.get("model").getAsString());
        }
    }
}
