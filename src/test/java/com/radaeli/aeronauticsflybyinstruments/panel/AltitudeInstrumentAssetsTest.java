package com.radaeli.aeronauticsflybyinstruments.panel;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Altimeter Module and Vertical Speed Indicator (blockbench/altimeter-module-1x1 and altimeter-module-2x2, guide §9.2
 * and §9.4). 1x1: a flat housing for wall and ceiling tables (dark-metal base and a glass block whose top is the 4 x 4
 * lens) and a desk wedge for floor tables (the screen block standing up toward +Z), one atlas. 2x2: the Attitude
 * Indicator's wedge and plate with their own lens paint. The altimeter's alert LED is lit by a texture swap.
 */
class AltitudeInstrumentAssetsTest {
    private static final String ROOT = "/assets/aeronautics_fly_by_instruments/";
    private static final String NS = "aeronautics_fly_by_instruments:block/";
    private static final Map<String, int[]> FACE_AXES = Map.of(
            "north", new int[]{0, 1}, "south", new int[]{0, 1}, "east", new int[]{2, 1},
            "west", new int[]{2, 1}, "up", new int[]{0, 2}, "down", new int[]{0, 2});
    private static final List<String> MODELS = List.of("altimeter_module_1x1", "altimeter_module_1x1_alert",
            "vertical_speed_indicator_module_1x1");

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
    void everyModelIsAFlatFourByFourHousingWithTheLensOnTop() throws Exception {
        for (var name : MODELS) {
            var elements = json("models/block/" + name + ".json").getAsJsonArray("elements");
            assertTrue(elements.size() >= 2 && elements.size() <= 5, name + ": 1x1 modules use 2-5 cubes");
            int minX = 16, maxX = 0, minZ = 16, maxZ = 0, minY = 16, maxY = 0;
            boolean lens = false;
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
                if ("glass".equals(cube.get("name").getAsString())) {
                    // AltitudeDisplayRenderer draws over this face: 4 x 4 at y 2, centred on X/Z 8.
                    lens = cube.getAsJsonObject("faces").has("up") && to.get(1).getAsInt() == 2
                            && from.get(0).getAsInt() == 6 && to.get(0).getAsInt() == 10
                            && from.get(2).getAsInt() == 6 && to.get(2).getAsInt() == 10;
                }
            }
            assertArrayEquals(new int[]{6, 10, 6, 10}, new int[]{minX, maxX, minZ, maxZ}, name + ": 4 x 4 housing");
            assertEquals(0, minY, name + ": mounting face at Y=0");
            assertEquals(2, maxY, name + ": 2 units tall");
            assertTrue(lens, name + ": the glass block carries the 4 x 4 lens on top");
        }
    }

    @Test
    void alertModelOnlySwapsTheTexture() throws Exception {
        var idle = json("models/block/altimeter_module_1x1.json");
        var alert = json("models/block/altimeter_module_1x1_alert.json");
        assertEquals(idle.get("elements"), alert.get("elements"), "same geometry");
        assertEquals(NS + "altimeter_module", idle.getAsJsonObject("textures").get("0").getAsString());
        assertEquals(NS + "altimeter_module_alert", alert.getAsJsonObject("textures").get("0").getAsString());
        assertEquals(json("models/block/vertical_speed_indicator_module_1x1.json").get("elements"), idle.get("elements"),
                "the two instruments share the housing");
    }

    @Test
    void atlasesAreOpaqueSixteenSquareAndDifferOnlyInTheFrontStrip() throws Exception {
        var idle = atlas("altimeter_module");
        var alert = atlas("altimeter_module_alert");
        var vsi = atlas("vertical_speed_indicator_module");
        for (var image : new BufferedImage[]{idle, alert, vsi}) {
            assertEquals(16, image.getWidth());
            assertEquals(16, image.getHeight());
        }
        int led = 0;
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                for (var image : new BufferedImage[]{idle, alert, vsi}) {
                    assertEquals(255, image.getRGB(x, y) >>> 24, "Opaque at " + x + "," + y);
                }
                boolean frontLed = y == 0 && (x == 9 || x == 10);
                if (idle.getRGB(x, y) != alert.getRGB(x, y)) {
                    assertTrue(frontLed, "Only the LED pixels (9,0) and (10,0) change, not " + x + "," + y);
                    led++;
                }
                if (idle.getRGB(x, y) != vsi.getRGB(x, y)) {
                    assertTrue(frontLed, "The VSI atlas only lacks the LED, not " + x + "," + y);
                }
            }
        }
        assertEquals(2, led, "The LED is 2 px");
    }

    @Test
    void itemsArePocketGaugesAndHandTheTableItsHousingsThroughCustomModelData() throws Exception {
        // ModularTableRenderer.altitudeStack: 1 flat/plate, 2 wedge, 3 flat/plate lit, 4 wedge lit; 0 is the icon.
        var altimeter = json("models/item/altimeter_module.json");
        assertEquals(NS + "altimeter_item", altimeter.get("parent").getAsString());
        assertEquals(Map.of(1, "altimeter_module_1x1", 2, "altimeter_module_1x1_desk", 3, "altimeter_module_1x1_alert",
                4, "altimeter_module_1x1_desk_alert"), byData(altimeter));
        var vsi = json("models/item/vertical_speed_indicator_module.json");
        assertEquals(NS + "vertical_speed_indicator_item", vsi.get("parent").getAsString());
        assertEquals(Map.of(1, "vertical_speed_indicator_module_1x1", 2, "vertical_speed_indicator_module_1x1_desk"),
                byData(vsi));
        for (var item : List.of(altimeter, vsi)) {
            assertEquals("front", item.get("gui_light").getAsString(), "flat icon, seen from above");
            var gui = item.getAsJsonObject("display").getAsJsonObject("gui").getAsJsonArray("rotation");
            assertEquals(90, gui.get(0).getAsInt(), "the inventory shows the painted dial");
        }
    }

    @Test
    void pocketGaugesAreRoundForTheOneByOneAndSquareForTheTwoByTwoWithTheirOwnDial() throws Exception {
        // blockbench/altitude-instrument-items: 1x1 octagonal case and bezel, 2x2 square; 1 texel per unit.
        for (var name : List.of("altimeter_item", "vertical_speed_indicator_item",
                "altimeter_2x2_item", "vertical_speed_indicator_2x2_item")) {
            var model = json("models/block/" + name + ".json");
            var elements = model.getAsJsonArray("elements");
            boolean round = !name.contains("2x2");
            assertEquals(round ? 10 : 4, elements.size(), name);
            String texture = name.replace("_2x2", "");
            assertEquals(NS + texture, model.getAsJsonObject("textures").get("0").getAsString(), name);
            assertEquals("create:block/industrial_iron_block",
                    model.getAsJsonObject("textures").get("1").getAsString(), name);
            int[] b = box(model);
            assertArrayEquals(new int[]{1, 0, 1, 15, 3, 15}, b, name + ": 14 x 3 x 14, resting on y 0");
            boolean corner = false;
            for (var element : elements) {
                var cube = element.getAsJsonObject();
                assertFalse(cube.has("rotation"), name);
                var from = cube.getAsJsonArray("from");
                var to = cube.getAsJsonArray("to");
                // A square bezel is one 12 x 12 cube; the round one is stacked chamfered slabs.
                if (from.get(1).getAsInt() == 2 && from.get(0).getAsInt() == 2 && from.get(2).getAsInt() == 2
                        && to.get(0).getAsInt() == 14 && to.get(2).getAsInt() == 14) corner = true;
                for (var entry : cube.getAsJsonObject("faces").entrySet()) {
                    var face = entry.getValue().getAsJsonObject();
                    var uv = face.getAsJsonArray("uv");
                    int[] axes = FACE_AXES.get(entry.getKey());
                    double scale = face.get("texture").getAsString().equals("#0") ? 2 : 1; // 32 px atlas, 16 px iron
                    for (int i = 0; i < 2; i++) {
                        double size = to.get(axes[i]).getAsDouble() - from.get(axes[i]).getAsDouble();
                        assertEquals(size, Math.abs(uv.get(i + 2).getAsDouble() - uv.get(i).getAsDouble()) * scale,
                                1e-9, name + "." + entry.getKey() + ": 1 texel per unit");
                    }
                }
            }
            assertEquals(!round, corner, name + (round ? ": chamfered corners" : ": square corners"));
        }
        // The two dials differ (round bezel lens at 15,1 and square at 15,15, 10 x 10 each).
        var altimeter = atlas("altimeter_item");
        var vsi = atlas("vertical_speed_indicator_item");
        int differ = 0;
        for (int y = 1; y < 11; y++) {
            for (int x = 15; x < 25; x++) if (altimeter.getRGB(x, y) != vsi.getRGB(x, y)) differ++;
        }
        assertTrue(differ >= 20, "the altimeter and VSI dials read apart (" + differ + " px differ)");
    }

    /** custom_model_data -> block model name of the overrides without a variant predicate. */
    private static Map<Integer, String> byData(JsonObject item) {
        var map = new java.util.HashMap<Integer, String>();
        for (var o : item.getAsJsonArray("overrides")) {
            var predicate = o.getAsJsonObject().getAsJsonObject("predicate");
            if (predicate.size() != 1 || !predicate.has("custom_model_data")) continue;
            map.put(predicate.get("custom_model_data").getAsInt(),
                    o.getAsJsonObject().get("model").getAsString().substring(NS.length()));
        }
        return map;
    }

    private static int[] box(JsonObject model) {
        int[] b = {16, 16, 16, 0, 0, 0};
        for (var element : model.getAsJsonArray("elements")) {
            var cube = element.getAsJsonObject();
            for (int axis = 0; axis < 3; axis++) {
                b[axis] = Math.min(b[axis], cube.getAsJsonArray("from").get(axis).getAsInt());
                b[axis + 3] = Math.max(b[axis + 3], cube.getAsJsonArray("to").get(axis).getAsInt());
            }
        }
        return b;
    }

    private static JsonObject single(JsonObject cube) {
        var model = new JsonObject();
        var elements = new com.google.gson.JsonArray();
        elements.add(cube);
        model.add("elements", elements);
        return model;
    }

    private static JsonObject cube(JsonObject model, String name) {
        for (var element : model.getAsJsonArray("elements")) {
            if (name.equals(element.getAsJsonObject().get("name").getAsString())) return element.getAsJsonObject();
        }
        throw new AssertionError("no cube " + name);
    }

    private static void assertDensityAndIntegers(String name, JsonObject model) {
        for (var element : model.getAsJsonArray("elements")) {
            var cube = element.getAsJsonObject();
            var from = cube.getAsJsonArray("from");
            var to = cube.getAsJsonArray("to");
            boolean turned = cube.has("rotation");
            for (int axis = 0; axis < 3; axis++) {
                assertEquals(Math.rint(from.get(axis).getAsDouble()), from.get(axis).getAsDouble(), 1e-9, name);
                assertEquals(Math.rint(to.get(axis).getAsDouble()), to.get(axis).getAsDouble(), 1e-9, name);
            }
            for (var face : cube.getAsJsonObject("faces").entrySet()) {
                var f = face.getValue().getAsJsonObject();
                assertFalse(f.has("cullface"), name + ": module faces must not cull against the table");
                if (turned) continue;
                var uv = f.getAsJsonArray("uv");
                var axes = FACE_AXES.get(face.getKey());
                // Exported UVs are in 16ths of the atlas: scale by atlas size / 16.
                double texel = name.contains("2x2") ? 0.5 : 1;
                assertEquals((to.get(axes[0]).getAsDouble() - from.get(axes[0]).getAsDouble()) * texel,
                        Math.abs(uv.get(2).getAsDouble() - uv.get(0).getAsDouble()), 1e-9, name + ": 1 texel per unit");
                assertEquals((to.get(axes[1]).getAsDouble() - from.get(axes[1]).getAsDouble()) * texel,
                        Math.abs(uv.get(3).getAsDouble() - uv.get(1).getAsDouble()), 1e-9, name + ": 1 texel per unit");
            }
        }
    }

    @Test
    void deskWedgeStandsTheLensUpTowardThePilot() throws Exception {
        for (var name : List.of("altimeter_module_1x1_desk", "altimeter_module_1x1_desk_alert",
                "vertical_speed_indicator_module_1x1_desk")) {
            var model = json("models/block/" + name + ".json");
            assertDensityAndIntegers(name, model);
            assertTrue(model.getAsJsonArray("elements").size() <= 5, name + ": 1x1 modules use 2-5 cubes");
            assertArrayEquals(new int[]{6, 0, 6, 10, 5, 10}, box(model), name + ": 4 x 4 footprint, 5 tall");
            // AltitudeDisplayRenderer.Lens.DESK_1X1: south face of a solid screen block, 4 x 4 at z 10, centre y 3.
            var screen = cube(model, "screen");
            assertTrue(screen.getAsJsonObject("faces").has("south"));
            assertArrayEquals(new int[]{6, 1, 9, 10, 5, 10}, box(single(screen)), name + ": solid 4 x 4 x 1 screen block");
        }
        assertEquals(json("models/block/altimeter_module_1x1_desk.json").get("elements"),
                json("models/block/vertical_speed_indicator_module_1x1_desk.json").get("elements"), "shared wedge");
        assertEquals(json("models/block/altimeter_module_1x1_desk.json").get("elements"),
                json("models/block/altimeter_module_1x1_desk_alert.json").get("elements"), "the alert only swaps the texture");
        assertEquals(NS + "altimeter_module", json("models/block/altimeter_module_1x1_desk.json")
                .getAsJsonObject("textures").get("0").getAsString(), "the wedge shares the flat model's atlas");
    }

    @Test
    void twoByTwoHousingsAreTheAttitudeWedgeAndPlateWithTheirLens() throws Exception {
        for (var prefix : List.of("altimeter_2x2", "vertical_speed_indicator_2x2")) {
            var desk = json("models/block/" + prefix + "_desk.json");
            var wall = json("models/block/" + prefix + "_wall.json");
            assertDensityAndIntegers(prefix + "_desk", desk);
            assertDensityAndIntegers(prefix + "_wall", wall);
            assertArrayEquals(new int[]{3, 0, 3, 13, 12, 14}, box(desk), prefix + ": 10 x 10 wedge, 12 tall, visor");
            assertArrayEquals(new int[]{3, 0, 3, 13, 3, 13}, box(wall), prefix + ": 10 x 3 x 10 plate");
            // AltitudeDisplayRenderer.Lens.DESK_2X2 (z 13, centre y 7) and PLATE_2X2 (y 3).
            var screen = cube(desk, "screen");
            assertEquals(13, screen.getAsJsonArray("to").get(2).getAsInt());
            assertEquals(2, screen.getAsJsonArray("from").get(1).getAsInt());
            assertEquals(12, screen.getAsJsonArray("to").get(1).getAsInt());
            assertEquals(3, cube(wall, "screen").getAsJsonArray("to").get(1).getAsInt());
            assertArrayEquals(box(json("models/block/attitude_indicator_desk.json")), box(desk),
                    prefix + ": the Attitude Indicator's wedge");
        }
        for (var mount : List.of("desk", "wall")) {
            var idle = json("models/block/altimeter_2x2_" + mount + ".json");
            var alert = json("models/block/altimeter_2x2_" + mount + "_alert.json");
            assertEquals(idle.get("elements"), alert.get("elements"));
            assertEquals(NS + "altimeter_2x2_module_alert", alert.getAsJsonObject("textures").get("0").getAsString());
        }
        var idle = atlas("altimeter_2x2_module");
        var alert = atlas("altimeter_2x2_module_alert");
        assertEquals(32, idle.getWidth());
        int led = 0;
        for (int y = 0; y < 32; y++) {
            for (int x = 0; x < 32; x++) {
                if (idle.getRGB(x, y) == alert.getRGB(x, y)) continue;
                assertTrue(y == 21 && (x == 26 || x == 27), "only the LED pixels change, not " + x + "," + y);
                led++;
            }
        }
        assertEquals(2, led);
        var altimeter = json("models/item/altimeter_2x2_module.json");
        assertEquals(NS + "altimeter_2x2_item", altimeter.get("parent").getAsString(), "the item is the pocket gauge");
        assertEquals(Map.of(1, "altimeter_2x2_wall", 2, "altimeter_2x2_desk", 3, "altimeter_2x2_wall_alert",
                4, "altimeter_2x2_desk_alert"), byData(altimeter));
        assertEquals(Map.of(1, "vertical_speed_indicator_2x2_wall", 2, "vertical_speed_indicator_2x2_desk"),
                byData(json("models/item/vertical_speed_indicator_2x2_module.json")));
    }
}
