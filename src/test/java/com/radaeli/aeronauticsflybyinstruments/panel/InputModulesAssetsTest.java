package com.radaeli.aeronauticsflybyinstruments.panel;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Validates v2.1 Blockbench exports and textures for switch, button, and dial 1x1 modules. */
class InputModulesAssetsTest {
    private static final String ROOT = "/assets/aeronautics_fly_by_instruments/";
    private static final String NS = "aeronautics_fly_by_instruments:block/";
    private static final Map<String, int[]> FACE_AXES = Map.of(
            "north", new int[]{0, 1}, "south", new int[]{0, 1}, "east", new int[]{2, 1},
            "west", new int[]{2, 1}, "up", new int[]{0, 2}, "down", new int[]{0, 2});

    /** Exact guide §5 palette RGB ints (24-bit). */
    private static final Set<Integer> PALETTE_RGB = Set.of(
            // Brass
            0x592424, 0x724731, 0x9E6947, 0xBF8E55, 0xCEA05A, 0xE4B763, 0xF7CB6C, 0xFFEB8C,
            // Dark wood
            0x301E0E, 0x3A2411, 0x442B15, 0x4F3118, 0x53381A, 0x5A3E1E,
            // Medium wood
            0x553A1F, 0x5A4424, 0x614B2E, 0x70522E, 0x7A5A34, 0x82613A, 0x886539,
            // Andesite
            0x505351, 0x60635F, 0x686C68, 0x707570, 0x828784, 0x8F9691, 0x9AA49D, 0xA8B3AB,
            // Copper
            0x904931, 0x9A5038, 0xA75A40, 0xB26247, 0xC26B4C, 0xC87456, 0xD67B5B, 0xE3826C,
            // Industrial iron
            0x353438, 0x3F3E42, 0x444444, 0x494848, 0x4F4F4F, 0x595858, 0x676161, 0x757171,
            // Dark metal
            0x2B2B2B, 0x353535, 0x3B3B3C, 0x464647, 0x4A4A4B, 0x525255,
            // Parchment + grey marks
            0x676562, 0x949188, 0xD4C2A4, 0xE0D2AE, 0xEEE4CE, 0xF6EDD8, 0xF9F2DE,
            // Redstone off / on
            0x460000, 0x500101, 0x580101, 0x970000, 0xAE0000, 0xCD0000, 0xFD0000,
            // Dark lens + blue glint
            0x13161D, 0x171B23, 0x20232A, 0x282C37, 0x333846, 0x464C5F, 0x5371C6, 0x5059AB,
            // Canvas + wire
            0x868480, 0x9B9892, 0xB6AEA1, 0xCEC4B5, 0xE4E4DF, 0xF1F1F0,
            0x141416, 0x1B1B1E, 0x232326
    );

    private JsonObject json(String path) throws Exception {
        try (var input = getClass().getResourceAsStream(ROOT + path)) {
            assertNotNull(input, path);
            return JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    @Test
    void allBlockModelsFollowOneTexelPerUnitIntegerGridAndFootprintRules() throws Exception {
        List<String> models = List.of(
                "switch_module_1x1_off", "switch_module_1x1_on", "switch_module_1x1_lever",
                "switch_module_1x1_indicator", "switch_module_1x1_item",
                "button_module_1x1_housing", "button_module_1x1_cap_off", "button_module_1x1_cap_on", "button_module_1x1_item",
                "dial_module_1x1_housing", "dial_module_1x1_knob", "dial_module_1x1_item"
        );
        for (String name : models) {
            var model = json("models/block/" + name + ".json");
            var elements = model.getAsJsonArray("elements");
            assertTrue(elements.size() >= 1 && elements.size() <= 5, name + ": element budget");
            int minX = 16, maxX = 0, minZ = 16, maxZ = 0, minY = 16, maxY = 0;
            for (var element : elements) {
                var cube = element.getAsJsonObject();
                assertFalse(cube.has("rotation"), name + ": unrotated cuboids only");
                var from = cube.getAsJsonArray("from");
                var to = cube.getAsJsonArray("to");
                for (int axis = 0; axis < 3; axis++) {
                    for (double v : new double[]{from.get(axis).getAsDouble(), to.get(axis).getAsDouble()}) {
                        assertEquals(Math.rint(v), v, 1e-9, name + ": integer coordinates");
                    }
                    // The dial pointer blade is asymmetric on Z by design: 2 units ahead of the axis, 1 behind.
                    boolean offCentreZ = name.equals("switch_module_1x1_indicator")
                            || cube.get("name").getAsString().equals("knob_pointer");
                    if (axis == 0 || (axis == 2 && !offCentreZ)) {
                        assertEquals(16, from.get(axis).getAsInt() + to.get(axis).getAsInt(),
                                name + " " + cube.get("name") + ": centered on X/Z 8");
                    }
                }
                minX = Math.min(minX, from.get(0).getAsInt()); maxX = Math.max(maxX, to.get(0).getAsInt());
                minY = Math.min(minY, from.get(1).getAsInt()); maxY = Math.max(maxY, to.get(1).getAsInt());
                minZ = Math.min(minZ, from.get(2).getAsInt()); maxZ = Math.max(maxZ, to.get(2).getAsInt());
                for (var face : cube.getAsJsonObject("faces").entrySet()) {
                    var f = face.getValue().getAsJsonObject();
                    assertFalse(f.has("cullface"), name + ": never cull against table");
                    var uv = f.getAsJsonArray("uv");
                    var axes = FACE_AXES.get(face.getKey());
                    assertEquals(to.get(axes[0]).getAsDouble() - from.get(axes[0]).getAsDouble(),
                            Math.abs(uv.get(2).getAsDouble() - uv.get(0).getAsDouble()), 1e-9,
                            name + "." + face.getKey() + ": 1 texel per unit (u)");
                    assertEquals(to.get(axes[1]).getAsDouble() - from.get(axes[1]).getAsDouble(),
                            Math.abs(uv.get(3).getAsDouble() - uv.get(1).getAsDouble()), 1e-9,
                            name + "." + face.getKey() + ": 1 texel per unit (v)");
                }
            }
            assertTrue(minX >= 6 && maxX <= 10 && minZ >= 6 && maxZ <= 10, name + ": inside 4x4 footprint");
            if (name.endsWith("_off") || name.endsWith("_on") || name.endsWith("_housing") || name.endsWith("_item")) {
                if (!name.contains("_cap_")) {
                    assertArrayEquals(new int[]{6, 10, 6, 10}, new int[]{minX, maxX, minZ, maxZ}, name + ": 4x4 housing");
                    assertEquals(0, minY, name + ": sits on Y=0");
                }
            }
            assertTrue(maxY <= 4, name + ": height <= 4 units");
            assertTrue(maxY / 16.0 <= PanelCoordinates.MODULE_TOP - PanelCoordinates.SURFACE + 1e-9,
                    name + ": fits inside selection volume");
        }
    }

    @Test
    void onVariantsKeepGeometryAndOnlySwapTextures() throws Exception {
        for (String[] pair : new String[][]{
                {"switch_module_1x1_off", "switch_module_1x1_on"},
                {"button_module_1x1_cap_off", "button_module_1x1_cap_on"}
        }) {
            var off = json("models/block/" + pair[0] + ".json");
            var on = json("models/block/" + pair[1] + ".json");
            assertEquals(off.get("elements"), on.get("elements"), pair[0] + " vs " + pair[1]);
            assertNotEquals(off.get("textures"), on.get("textures"));
        }
    }

    @Test
    void texturesAreOpaqueSixteenSquareAndStrictlyWithinGuidePalette() throws Exception {
        for (String tex : List.of("switch_module", "switch_module_on", "button_module", "button_module_on", "dial_module")) {
            try (var input = getClass().getResourceAsStream(ROOT + "textures/block/" + tex + ".png")) {
                assertNotNull(input, tex);
                var img = ImageIO.read(input);
                assertEquals(16, img.getWidth(), tex);
                assertEquals(16, img.getHeight(), tex);
                for (int y = 0; y < 16; y++) {
                    for (int x = 0; x < 16; x++) {
                        int argb = img.getRGB(x, y);
                        assertEquals(255, argb >>> 24, tex + " opaque at " + x + "," + y);
                        int rgb = argb & 0xFFFFFF;
                        assertTrue(PALETTE_RGB.contains(rgb),
                                String.format("%s pixel (%d,%d) #%06X outside guide palette", tex, x, y, rgb));
                    }
                }
            }
        }
    }

    @Test
    void switchIndicatorOverlayIsAnchoredOnNorthAndSouthLipsAndUsesLitTexture() throws Exception {
        var indicator = json("models/block/switch_module_1x1_indicator.json");
        var elements = indicator.getAsJsonArray("elements");
        assertEquals(2, elements.size(), "north glow + south copy");
        Object[][] expected = {
                {"indicator_glow", List.of(7, 1, 6), List.of(9, 2, 7), "north"},
                {"indicator_glow_south", List.of(7, 1, 9), List.of(9, 2, 10), "south"},
        };
        for (int i = 0; i < expected.length; i++) {
            var cube = elements.get(i).getAsJsonObject();
            assertEquals(expected[i][0], cube.get("name").getAsString());
            assertEquals(expected[i][1], cube.getAsJsonArray("from").asList().stream().map(e -> e.getAsInt()).toList());
            assertEquals(expected[i][2], cube.getAsJsonArray("to").asList().stream().map(e -> e.getAsInt()).toList());
            var faces = cube.getAsJsonObject("faces");
            assertEquals(Set.of(expected[i][3], "up"), faces.keySet());
            var texKey = faces.getAsJsonObject("up").get("texture").getAsString().substring(1);
            assertEquals(NS + "switch_module_on", indicator.getAsJsonObject("textures").get(texKey).getAsString());
        }
    }

    @Test
    void switchHousingShowsTheRedstoneStripOnBothNorthAndSouthFaces() throws Exception {
        for (String name : List.of("switch_module_1x1_off", "switch_module_1x1_on")) {
            var faces = json("models/block/" + name + ".json").getAsJsonArray("elements").get(0)
                    .getAsJsonObject().getAsJsonObject("faces");
            assertEquals(faces.get("north"), faces.get("south"), name + ": south mirrors the north strip");
        }
    }

    @Test
    void dialKnobIsAnAsymmetricPointerRotatingAroundTheModuleCentre() throws Exception {
        var elements = json("models/block/dial_module_1x1_knob.json").getAsJsonArray("elements");
        assertEquals(2, elements.size(), "knob base + pointer blade");
        JsonObject pointer = null;
        for (var element : elements) {
            var cube = element.getAsJsonObject();
            if (cube.get("name").getAsString().equals("knob_pointer")) pointer = cube;
        }
        assertNotNull(pointer, "knob_pointer element");
        int fromZ = pointer.getAsJsonArray("from").get(2).getAsInt();
        int toZ = pointer.getAsJsonArray("to").get(2).getAsInt();
        assertTrue(8 - fromZ > toZ - 8, "pointer reaches further north (value 0 = -135°) than south");
    }

    @Test
    void itemModelsPointToTheirExportedItemBlockModels() throws Exception {
        for (String id : List.of("switch_module", "button_module", "dial_module")) {
            var item = json("models/item/" + id + ".json");
            assertEquals(NS + id + "_1x1_item", item.get("parent").getAsString());
        }
    }
}
