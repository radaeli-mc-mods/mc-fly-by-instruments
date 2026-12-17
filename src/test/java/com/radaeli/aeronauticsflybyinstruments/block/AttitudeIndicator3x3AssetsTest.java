package com.radaeli.aeronauticsflybyinstruments.block;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Attitude Indicator 3x3 v1 (beta 5): a model of its own, never the 2x2 stretched (guide §9.5). Wedge for floor
 * tables, plate for the rest, 14 x 14 carcass (guide §9.2, 3-cell axis), and the wedge still 12 tall.
 */
class AttitudeIndicator3x3AssetsTest {
    private static final String NS = "aeronautics_fly_by_instruments";
    private static final Map<String, int[]> AXES = Map.of("north", new int[]{0, 1}, "south", new int[]{0, 1},
            "east", new int[]{2, 1}, "west", new int[]{2, 1}, "up", new int[]{0, 2}, "down", new int[]{0, 2});
    /** Guide §5 ramps used by the atlas: industrial iron, dark metal, brass, dark lens. */
    private static final Set<Integer> PALETTE = Set.of(
            0x353438, 0x3F3E42, 0x4F4F4F, 0x595858, 0x676161, 0x757171,
            0x2B2B2B, 0x353535, 0x3B3B3C, 0x464647,
            0x592424, 0x724731, 0x9E6947, 0xBF8E55, 0xCEA05A, 0xE4B763, 0xF7CB6C, 0xFFEB8C,
            0x13161D, 0x171B23, 0x20232A, 0x282C37, 0x333846, 0x464C5F, 0x5371C6, 0x5059AB);

    private static JsonObject json(String path) throws Exception {
        try (var input = AttitudeIndicator3x3AssetsTest.class.getResourceAsStream("/assets/" + NS + "/" + path)) {
            assertNotNull(input, path);
            return JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static double[] vec(JsonArray array) {
        return new double[]{array.get(0).getAsDouble(), array.get(1).getAsDouble(), array.get(2).getAsDouble()};
    }

    private static JsonObject element(JsonObject model, String name) {
        for (var entry : model.getAsJsonArray("elements")) {
            if (entry.getAsJsonObject().get("name").getAsString().equals(name)) return entry.getAsJsonObject();
        }
        throw new AssertionError("Missing element " + name);
    }

    @Test
    void itemIsTheSquarePocketGaugeAndTheTableAsksForItsOwnWedgeAndPlate() throws Exception {
        var item = json("models/item/attitude_indicator_3x3_module.json");
        // The icon is the square pocket gauge with the painted horizon (blockbench/altitude-instrument-items).
        assertEquals(NS + ":block/attitude_indicator_3x3_item", item.get("parent").getAsString());
        var overrides = new java.util.HashMap<Integer, String>();
        for (var entry : item.getAsJsonArray("overrides")) {
            var override = entry.getAsJsonObject();
            // Variant looks (docs/module-variants.md) add overrides on the variant predicate: this checks the standard ones.
            if (!override.getAsJsonObject("predicate").has("custom_model_data")
                    || override.getAsJsonObject("predicate").has("aeronautics_fly_by_instruments:variant")) continue;
            overrides.put(override.getAsJsonObject("predicate").get("custom_model_data").getAsInt(),
                    override.get("model").getAsString());
        }
        assertEquals(Map.of(1, NS + ":block/attitude_indicator_3x3_wall", 2, NS + ":block/attitude_indicator_3x3_desk"),
                overrides);
    }

    @Test
    void bothModelsFollowTheTableModuleGuide() throws Exception {
        for (String name : new String[]{"attitude_indicator_3x3_desk", "attitude_indicator_3x3_wall"}) {
            var model = json("models/block/" + name + ".json");
            assertEquals("create:block/industrial_iron_block", model.getAsJsonObject("textures").get("particle").getAsString());
            assertEquals(NS + ":block/attitude_indicator_3x3_module", model.getAsJsonObject("textures").get("0").getAsString());
            var elements = model.getAsJsonArray("elements");
            assertTrue(elements.size() <= 15, name + ": screen module budget is ~15 cubes");
            double[] low = {16, 16, 16}, high = {0, 0, 0};
            var names = new HashSet<String>();
            for (var entry : elements) {
                var cube = entry.getAsJsonObject();
                names.add(cube.get("name").getAsString());
                var from = vec(cube.getAsJsonArray("from")); var to = vec(cube.getAsJsonArray("to"));
                for (int axis = 0; axis < 3; axis++) {
                    assertEquals(Math.rint(from[axis]), from[axis], cube.get("name") + ": integer coordinates");
                    assertEquals(Math.rint(to[axis]), to[axis], cube.get("name") + ": integer coordinates");
                    low[axis] = Math.min(low[axis], from[axis]); high[axis] = Math.max(high[axis], to[axis]);
                }
                // 1 texel per unit on every face: the 64 px atlas is 4 texels per uv unit.
                for (var face : cube.getAsJsonObject("faces").entrySet()) {
                    var f = face.getValue().getAsJsonObject();
                    assertEquals("#0", f.get("texture").getAsString());
                    var uv = f.getAsJsonArray("uv");
                    int[] axes = AXES.get(face.getKey());
                    assertEquals(to[axes[0]] - from[axes[0]], Math.abs(uv.get(2).getAsDouble() - uv.get(0).getAsDouble()) * 4,
                            1e-9, name + "/" + cube.get("name") + "." + face.getKey() + " u");
                    assertEquals(to[axes[1]] - from[axes[1]], Math.abs(uv.get(3).getAsDouble() - uv.get(1).getAsDouble()) * 4,
                            1e-9, name + "/" + cube.get("name") + "." + face.getKey() + " v");
                }
            }
            // 14 x 14 carcass (3-cell axis, guide §9.2), centred on X/Z 8, resting on Y 0.
            assertEquals(1, low[0]); assertEquals(15, high[0]);
            assertEquals(1, low[2]);
            assertEquals(0, low[1]);
            if (name.endsWith("desk")) {
                assertEquals(16, high[2], "The visor stands one unit past the screen front (z 15)");
                assertEquals(12, high[1], "Same height as the 2x2: the top meets the block top, nothing in the block above");
                assertEquals(PanelCoordinates.DISPLAY_HEIGHT * 16, high[1]);
                assertTrue(names.containsAll(List.of("base", "housing", "housing_slope", "screen", "visor")));
                for (var entry : elements) {
                    var cube = entry.getAsJsonObject();
                    if (cube.get("name").getAsString().equals("housing_slope")) {
                        var rotation = cube.getAsJsonObject("rotation");
                        assertEquals("x", rotation.get("axis").getAsString());
                        assertEquals(22.5, Math.abs(rotation.get("angle").getAsDouble()));
                    } else {
                        assertFalse(cube.has("rotation"), cube.get("name") + ": unrotated");
                    }
                }
                // The screen stands on the table, one solid cube; the renderer draws on its front (z 15): lens 12 x 10,
                // X 2..14 / Y 1..11, centre Y 6 (AttitudeDisplayRenderer.Lens.WIDE).
                var screen = element(model, "screen");
                assertArrayEquals(new double[]{1, 0, 13}, vec(screen.getAsJsonArray("from")));
                assertArrayEquals(new double[]{15, 12, 15}, vec(screen.getAsJsonArray("to")));
                for (String side : new String[]{"north", "south", "east", "west", "up"}) {
                    assertTrue(screen.getAsJsonObject("faces").has(side), "screen." + side);
                }
                // The lid is inset from the sides and buried in the screen at the front; its top stays under the
                // screen's top where it meets the screen's back (z 13).
                var slope = element(model, "housing_slope");
                var from = vec(slope.getAsJsonArray("from")); var to = vec(slope.getAsJsonArray("to"));
                assertEquals(2, from[0]); assertEquals(14, to[0]);
                var origin = slope.getAsJsonObject("rotation").getAsJsonArray("origin");
                double originY = origin.get(1).getAsDouble(), originZ = origin.get(2).getAsDouble();
                double angle = Math.toRadians(22.5);
                double run = (13 - originZ) / Math.cos(angle);
                assertTrue(originY + run * Math.sin(angle) < 12, "The lid meets the screen below its top");
                assertTrue(to[2] > 13 && to[2] <= 15, "The lid's front end is buried in the screen");
                assertFalse(slope.getAsJsonObject("faces").has("south"));
                // The plinth carries the housing only: its front meets the screen, so it has no south face.
                var base = element(model, "base");
                assertArrayEquals(new double[]{1, 0, 1}, vec(base.getAsJsonArray("from")));
                assertArrayEquals(new double[]{15, 2, 13}, vec(base.getAsJsonArray("to")));
                assertFalse(base.getAsJsonObject("faces").has("south"));
                var visor = element(model, "visor");
                assertArrayEquals(new double[]{1, 11, 15}, vec(visor.getAsJsonArray("from")));
                assertArrayEquals(new double[]{15, 12, 16}, vec(visor.getAsJsonArray("to")));
            } else {
                assertEquals(15, high[2]);
                assertEquals(3, high[1], "The plate is flat: housing 2 + screen 1");
                for (var entry : elements) assertFalse(entry.getAsJsonObject().has("rotation"));
                var screen = element(model, "screen");
                assertArrayEquals(new double[]{1, 2, 1}, vec(screen.getAsJsonArray("from")));
                assertArrayEquals(new double[]{15, 3, 15}, vec(screen.getAsJsonArray("to")));
                assertTrue(screen.getAsJsonObject("faces").has("up"));
            }
        }
    }

    @Test
    void atlasIs64SquareOpaqueAndInThePalette() throws Exception {
        try (var input = AttitudeIndicator3x3AssetsTest.class.getResourceAsStream(
                "/assets/" + NS + "/textures/block/attitude_indicator_3x3_module.png")) {
            var image = ImageIO.read(input);
            assertEquals(64, image.getWidth());
            assertEquals(64, image.getHeight());
            for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) {
                int argb = image.getRGB(x, y);
                assertEquals(255, argb >>> 24, "opaque at " + x + "," + y);
                assertTrue(PALETTE.contains(argb & 0xFFFFFF), "palette colour at " + x + "," + y + ": "
                        + Integer.toHexString(argb & 0xFFFFFF));
            }
        }
    }

    @Test
    void langAndRecipeExist() throws Exception {
        for (String lang : new String[]{"en_us", "pt_br"}) {
            var strings = json("lang/" + lang + ".json");
            String item = "item." + NS + ".attitude_indicator_3x3_module";
            assertTrue(strings.has(item), lang);
            assertTrue(strings.has(item + ".tooltip.summary"), lang);
            for (int i = 1; i <= 4; i++) {
                assertTrue(strings.has(item + ".tooltip.condition" + i), lang + " condition" + i);
                assertTrue(strings.has(item + ".tooltip.behaviour" + i), lang + " behaviour" + i);
            }
            for (String mode : new String[]{"auto", "day", "night"}) {
                assertTrue(strings.has("gui." + NS + ".attitude_indicator.display." + mode), lang + " " + mode);
                assertTrue(strings.has("gui." + NS + ".attitude_indicator.display." + mode + "_note"), lang + " " + mode);
            }
            assertTrue(strings.has("gui." + NS + ".attitude_indicator.display"), lang);
            assertTrue(strings.has("gui." + NS + ".attitude_indicator.info_display"), lang);
        }
        try (var input = AttitudeIndicator3x3AssetsTest.class.getResourceAsStream(
                "/data/" + NS + "/recipe/attitude_indicator_3x3_module.json")) {
            assertNotNull(input);
            var recipe = JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
            assertEquals(NS + ":attitude_indicator_3x3_module",
                    recipe.getAsJsonObject("result").get("id").getAsString());
            assertEquals(NS + ":attitude_indicator_module",
                    recipe.getAsJsonObject("key").getAsJsonObject("A").get("item").getAsString(), "Built from the 2x2");
        }
    }
}
