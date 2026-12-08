package com.radaeli.aeronauticsflybyinstruments.panel;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Shape variants of the table modules (guide §9.6, docs/module-variants.md): every part the default module uses exists
 * in models/block/variants/&lt;id&gt;/, on the guide grid and budget, with in-palette 1:1 textures, and the contracts with
 * the renderers hold (lamp sprites, lever pivot and guard, pressed cap, knob axis, needle dial).
 */
class ModuleFormAssetsTest {
    private static final String ROOT = "/assets/aeronautics_fly_by_instruments/";
    private static final String NS = "aeronautics_fly_by_instruments:";
    private static final Map<String, int[]> FACE_AXES = Map.of(
            "north", new int[]{0, 1}, "south", new int[]{0, 1}, "east", new int[]{2, 1},
            "west", new int[]{2, 1}, "up", new int[]{0, 2}, "down", new int[]{0, 2});
    /** Axis normal to each face and whether the face sits on the cube's "to" side. */
    private static final Map<String, Integer> NORMAL = Map.of(
            "west", 0, "east", 0, "down", 1, "up", 1, "north", 2, "south", 2);
    private static final Set<String> TO_SIDE = Set.of("east", "up", "south");

    private static final int[] ONE_BY_ONE = {6, 10, 6, 10};
    private static final int[] TWO_BY_ONE = {3, 13, 6, 10};

    /** A shape: module type, variant id, housing bounds {minX, maxX, minZ, maxZ}, cube budget, every part. */
    private record Shape(String type, String id, int[] footprint, int cubes, List<String> parts, Set<String> housings) {
        String path(String part) { return "models/block/variants/" + id + "/" + part + ".json"; }
    }

    private static final List<Shape> SHAPES = List.of(
            new Shape("lamp", "jewel", ONE_BY_ONE, 5,
                    List.of("lamp_module_1x1_off", "lamp_module_1x1_on", "lamp_module_1x1_amber_off", "lamp_module_1x1_amber_on"),
                    Set.of("lamp_module_1x1_off", "lamp_module_1x1_on", "lamp_module_1x1_amber_off", "lamp_module_1x1_amber_on")),
            new Shape("lamp_2x1", "annunciator", TWO_BY_ONE, 8,
                    List.of("lamp_module_2x1_off", "lamp_module_2x1_on", "lamp_module_2x1_amber_off", "lamp_module_2x1_amber_on"),
                    Set.of("lamp_module_2x1_off", "lamp_module_2x1_on", "lamp_module_2x1_amber_off", "lamp_module_2x1_amber_on")),
            new Shape("buzzer", "horn", ONE_BY_ONE, 5, List.of("buzzer_module_1x1"), Set.of("buzzer_module_1x1")),
            new Shape("switch", "guarded", ONE_BY_ONE, 5,
                    List.of("switch_module_1x1_off", "switch_module_1x1_on", "switch_module_1x1_lever",
                            "switch_module_1x1_indicator", "switch_module_1x1_item"),
                    Set.of("switch_module_1x1_off", "switch_module_1x1_on", "switch_module_1x1_item")),
            new Shape("button", "mushroom", ONE_BY_ONE, 5,
                    List.of("button_module_1x1_housing", "button_module_1x1_cap_off", "button_module_1x1_cap_on",
                            "button_module_1x1_item"),
                    Set.of("button_module_1x1_housing", "button_module_1x1_item")),
            new Shape("dial", "chicken_head", ONE_BY_ONE, 5,
                    List.of("dial_module_1x1_housing", "dial_module_1x1_knob", "dial_module_1x1_item"),
                    Set.of("dial_module_1x1_housing", "dial_module_1x1_item")),
            new Shape("gauge", "needle", TWO_BY_ONE, 8, List.of("gauge_module_2x1"), Set.of("gauge_module_2x1")));

    /** Exact guide §5 palette RGB ints (24-bit), as in InputModulesAssetsTest. */
    private static final Set<Integer> PALETTE_RGB = Set.of(
            0x592424, 0x724731, 0x9E6947, 0xBF8E55, 0xCEA05A, 0xE4B763, 0xF7CB6C, 0xFFEB8C,
            0x301E0E, 0x3A2411, 0x442B15, 0x4F3118, 0x53381A, 0x5A3E1E,
            0x553A1F, 0x5A4424, 0x614B2E, 0x70522E, 0x7A5A34, 0x82613A, 0x886539,
            0x505351, 0x60635F, 0x686C68, 0x707570, 0x828784, 0x8F9691, 0x9AA49D, 0xA8B3AB,
            0x904931, 0x9A5038, 0xA75A40, 0xB26247, 0xC26B4C, 0xC87456, 0xD67B5B, 0xE3826C,
            0x353438, 0x3F3E42, 0x444444, 0x494848, 0x4F4F4F, 0x595858, 0x676161, 0x757171,
            0x2B2B2B, 0x353535, 0x3B3B3C, 0x464647, 0x4A4A4B, 0x525255,
            0x676562, 0x949188, 0xD4C2A4, 0xE0D2AE, 0xEEE4CE, 0xF6EDD8, 0xF9F2DE,
            0x460000, 0x500101, 0x580101, 0x970000, 0xAE0000, 0xCD0000, 0xFD0000,
            0x13161D, 0x171B23, 0x20232A, 0x282C37, 0x333846, 0x464C5F, 0x5371C6, 0x5059AB,
            0x868480, 0x9B9892, 0xB6AEA1, 0xCEC4B5, 0xE4E4DF, 0xF1F1F0,
            0x141416, 0x1B1B1E, 0x232326);
    /** Parchment dial tones and grey marks (guide §5): what a pointer may sweep over. */
    private static final Set<Integer> DIAL_RGB = Set.of(0x676562, 0x949188, 0xD4C2A4, 0xE0D2AE, 0xEEE4CE, 0xF6EDD8, 0xF9F2DE);
    private static final Set<String> LENS = Set.of("lamp_glass_red", "lamp_glass_amber");
    private static final Set<String> EMITTER = Set.of("lamp_filament_off", "lamp_filament_on", "lamp_filament_on_amber");

    /** Needle gauge pointer, model units (blockbench/gauge-module-2x1/variants/needle/README.md). */
    static final double NEEDLE_PIVOT_X = 8, NEEDLE_PIVOT_Z = 9.4, NEEDLE_FACE_Y = 2, NEEDLE_RADIUS = 2.4;
    static final double NEEDLE_MIN_DEGREES = -65, NEEDLE_MAX_DEGREES = 65;
    /** Parchment window of the needle dial (inside the 1 px brass rim). */
    private static final double[] DIAL_WINDOW = {4, 12, 7, 9};
    /** The switch lever turns ±28° about X through (8, 2, 8) (ModularTableRenderer.tiltLever). */
    private static final double LEVER_PIVOT_Y = 2, LEVER_PIVOT_Z = 8, LEVER_TRAVEL = 28;

    private JsonObject json(String path) throws Exception {
        try (var input = getClass().getResourceAsStream(ROOT + path)) {
            assertNotNull(input, path);
            return JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private BufferedImage texture(String id) throws Exception {
        assertTrue(id.startsWith(NS + "block/"), id + ": this mod's block texture");
        try (var input = getClass().getResourceAsStream(ROOT + "textures/" + id.substring(NS.length()) + ".png")) {
            assertNotNull(input, id);
            return ImageIO.read(input);
        }
    }

    private static double[] vector(JsonObject cube, String key) {
        JsonArray array = cube.getAsJsonArray(key);
        return new double[]{array.get(0).getAsDouble(), array.get(1).getAsDouble(), array.get(2).getAsDouble()};
    }

    private static List<JsonObject> cubes(JsonObject model) {
        var list = new ArrayList<JsonObject>();
        for (var element : model.getAsJsonArray("elements")) list.add(element.getAsJsonObject());
        return list;
    }

    private static JsonObject cube(JsonObject model, String name) {
        for (var cube : cubes(model)) if (cube.get("name").getAsString().equals(name)) return cube;
        throw new AssertionError(name);
    }

    /** File name of the sprite a face uses (the part after the last '/'). */
    private static String sprite(JsonObject model, JsonObject face) {
        String id = model.getAsJsonObject("textures").get(face.get("texture").getAsString().substring(1)).getAsString();
        return id.substring(id.lastIndexOf('/') + 1);
    }

    private static double[] bounds(JsonObject model) {
        double[] b = {16, 0, 16, 0, 16, 0}; // minX maxX minY maxY minZ maxZ
        for (var cube : cubes(model)) {
            var from = vector(cube, "from");
            var to = vector(cube, "to");
            for (int axis = 0; axis < 3; axis++) {
                b[axis * 2] = Math.min(b[axis * 2], from[axis]);
                b[axis * 2 + 1] = Math.max(b[axis * 2 + 1], to[axis]);
            }
        }
        return b;
    }

    @Test
    void everyShapeIsInTheCatalogueAndShipsEveryPartOfTheDefault() throws Exception {
        for (var shape : SHAPES) {
            assertTrue(ModuleVariants.isValid(shape.type(), shape.id()), shape.type() + " offers " + shape.id());
            for (var part : shape.parts()) {
                json("models/block/" + part + ".json"); // the default part this one replaces
                json(shape.path(part));
            }
        }
    }

    @Test
    void partsFollowTheGuideGridFootprintAndBudget() throws Exception {
        for (var shape : SHAPES) for (var part : shape.parts()) {
            var name = shape.id() + "/" + part;
            var model = json(shape.path(part));
            assertFalse(model.has("parent") && !model.get("parent").getAsString().equals("minecraft:block/block"),
                    name + ": a full model, not a child of the default");
            var elements = cubes(model);
            assertTrue(elements.size() >= 1 && elements.size() <= shape.cubes(), name + ": guide §9.2 cube budget");
            Map<String, BufferedImage> images = new HashMap<>();
            for (var entry : model.getAsJsonObject("textures").entrySet())
                images.put(entry.getKey(), texture(entry.getValue().getAsString()));
            for (var cube : elements) {
                assertFalse(cube.has("rotation"), name + ": unrotated cuboids (moving parts turn in the renderer)");
                var from = vector(cube, "from");
                var to = vector(cube, "to");
                for (int axis = 0; axis < 3; axis++) {
                    assertEquals(Math.rint(from[axis]), from[axis], name + ": integer coordinates");
                    assertEquals(Math.rint(to[axis]), to[axis], name + ": integer coordinates");
                    assertTrue(to[axis] > from[axis], name + ": no flat cubes");
                }
                for (var face : cube.getAsJsonObject("faces").entrySet()) {
                    var json = face.getValue().getAsJsonObject();
                    assertFalse(json.has("cullface"), name + ": modules never cull against neighbouring blocks");
                    var image = images.get(json.get("texture").getAsString().substring(1));
                    assertEquals(16, image.getWidth(), name + ": 16 x 16 atlas");
                    assertEquals(16, image.getHeight(), name + ": 16 x 16 atlas");
                    var uv = json.getAsJsonArray("uv");
                    int[] axes = FACE_AXES.get(face.getKey());
                    String where = name + " " + cube.get("name").getAsString() + "." + face.getKey();
                    assertEquals(to[axes[0]] - from[axes[0]], Math.abs(uv.get(2).getAsDouble() - uv.get(0).getAsDouble()),
                            where + ": 1 texel per unit (u)");
                    assertEquals(to[axes[1]] - from[axes[1]], Math.abs(uv.get(3).getAsDouble() - uv.get(1).getAsDouble()),
                            where + ": 1 texel per unit (v)");
                }
            }
            double[] b = bounds(model);
            int[] f = shape.footprint();
            assertTrue(b[0] >= f[0] && b[1] <= f[1] && b[4] >= f[2] && b[5] <= f[3], name + ": inside the housing footprint");
            assertTrue(b[2] >= 0, name + ": nothing below the table surface");
            assertTrue(b[3] <= 4, name + ": guide §9.2, at most 4 units tall");
            assertTrue(b[3] / 16 <= PanelCoordinates.MODULE_TOP - PanelCoordinates.SURFACE + 1e-9,
                    name + ": inside the selection volume");
            if (shape.housings().contains(part)) {
                assertArrayEquals(new double[]{f[0], f[1], f[2], f[3]}, new double[]{b[0], b[1], b[4], b[5]},
                        name + ": the full housing footprint, centred on X/Z 8");
                assertEquals(0, b[2], name + ": rests on the table");
            }
            assertNoCoplanarFaces(name, elements, elements);
        }
    }

    @Test
    void ownTexturesLiveInTheVariantFolderAreSixteenSquareAndInPalette() throws Exception {
        for (var shape : SHAPES) {
            Set<String> ids = new java.util.TreeSet<>();
            for (var part : shape.parts())
                for (var entry : json(shape.path(part)).getAsJsonObject("textures").entrySet())
                    ids.add(entry.getValue().getAsString());
            for (var id : ids) {
                assertTrue(id.startsWith(NS + "block/variants/" + shape.id() + "/"),
                        id + ": a shape keeps its textures in textures/block/variants/" + shape.id());
                var image = texture(id);
                assertEquals(16, image.getWidth(), id);
                assertEquals(16, image.getHeight(), id);
                String file = id.substring(id.lastIndexOf('/') + 1);
                boolean glass = LENS.contains(file);
                for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
                    int argb = image.getRGB(x, y);
                    int alpha = argb >>> 24;
                    // Guide §4/§9.4: only the lamp glass is translucent, with a low, uniform-ish alpha.
                    if (glass) assertTrue(alpha > 0 && alpha < 255, id + ": tinted glass at " + x + "," + y);
                    else assertEquals(255, alpha, id + ": opaque at " + x + "," + y);
                    assertTrue(PALETTE_RGB.contains(argb & 0xFFFFFF),
                            String.format("%s pixel (%d,%d) #%06X outside the guide palette", id, x, y, argb & 0xFFFFFF));
                }
            }
        }
    }

    // --- Lamps: the nixie sprite convention of LampModuleRenderer --------------------------------------------------

    @Test
    void lampShapesKeepTheNixieSpritesAndTheFourStates() throws Exception {
        for (var shape : SHAPES) {
            if (!shape.type().startsWith("lamp")) continue;
            String base = shape.parts().get(0).replace("_off", "");
            var off = json(shape.path(base + "_off"));
            for (var state : new String[]{"_on", "_amber_off", "_amber_on"}) {
                var model = json(shape.path(base + state));
                assertEquals(off.get("elements"), model.get("elements"), shape.id() + state + ": states keep the geometry");
                assertEquals("minecraft:translucent", model.get("render_type").getAsString(), shape.id() + state);
                boolean amber = state.startsWith("_amber"), lit = state.endsWith("_on");
                for (var cube : cubes(model)) for (var face : cube.getAsJsonObject("faces").entrySet()) {
                    String name = cube.get("name").getAsString();
                    String sprite = sprite(model, face.getValue().getAsJsonObject());
                    String offSprite = sprite(off, cube(off, name).getAsJsonObject("faces").getAsJsonObject(face.getKey()));
                    String expected = switch (offSprite) {
                        case "lamp_glass_red" -> amber ? "lamp_glass_amber" : "lamp_glass_red";
                        case "lamp_filament_off" -> lit ? (amber ? "lamp_filament_on_amber" : "lamp_filament_on") : "lamp_filament_off";
                        default -> offSprite;
                    };
                    assertEquals(expected, sprite, shape.id() + state + " " + name + "." + face.getKey()
                            + ": only the glass and the lit filament swap");
                }
            }
            // Sprite classes: glass cubes only use the lens sprite, filament cubes show it on top, the rest is housing.
            var glass = new ArrayList<JsonObject>();
            var filament = new ArrayList<JsonObject>();
            for (var cube : cubes(off)) {
                var faces = cube.getAsJsonObject("faces");
                for (var face : faces.entrySet()) {
                    String sprite = sprite(off, face.getValue().getAsJsonObject());
                    if (LENS.contains(sprite)) assertTrue(cube.get("name").getAsString().startsWith("glass"), shape.id() + ": lens sprite on glass only");
                    if (EMITTER.contains(sprite)) assertTrue(cube.get("name").getAsString().startsWith("filament"), shape.id() + ": filament sprite on the filament only");
                }
                if (cube.get("name").getAsString().startsWith("glass")) glass.add(cube);
                if (cube.get("name").getAsString().startsWith("filament")) {
                    filament.add(cube);
                    assertEquals("lamp_filament_off", sprite(off, faces.getAsJsonObject("up")), shape.id() + ": the filament shows on top");
                }
            }
            assertFalse(glass.isEmpty(), shape.id() + ": glass");
            assertFalse(filament.isEmpty(), shape.id() + ": filament");
            for (var cube : glass) {
                assertFalse(cube.getAsJsonObject("faces").has("down"), shape.id() + ": the glass has no bottom (nixie)");
                for (var face : cube.getAsJsonObject("faces").entrySet())
                    assertEquals("lamp_glass_red", sprite(off, face.getValue().getAsJsonObject()), shape.id() + ": glass faces");
            }
            // The filament shows through the glass from inside or under it, and never shares a plane with it.
            for (var lamp : filament) {
                double top = vector(lamp, "to")[1];
                assertTrue(glass.stream().anyMatch(g -> top >= vector(g, "from")[1] && top < vector(g, "to")[1]),
                        shape.id() + ": the filament top is inside the glass or right under it");
            }
            assertNoCoplanarFaces(shape.id() + " glass/filament", glass, filament);
            // Red and amber are one object in two colours: the same alpha map.
            String folder = NS + "block/variants/" + shape.id() + "/";
            var red = texture(folder + "lamp_glass_red");
            var yellow = texture(folder + "lamp_glass_amber");
            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++)
                assertEquals(red.getRGB(x, y) >>> 24, yellow.getRGB(x, y) >>> 24, shape.id() + " alpha at " + x + "," + y);
        }
    }

    // --- Switch: same lever pivot and travel, a guard clear of the arc, the default emissive overlay -------------

    @Test
    void guardedSwitchKeepsTheLeverPivotAndItsGuardClearsTheArc() throws Exception {
        var shape = SHAPES.get(3);
        var lever = json(shape.path("switch_module_1x1_lever"));
        var standard = json("models/block/switch_module_1x1_lever.json");
        double[] b = bounds(lever), d = bounds(standard);
        assertEquals(d[2], b[2], "the stem starts where the default one does, inside the housing below the pivot");
        assertTrue(b[2] < LEVER_PIVOT_Y && b[3] > LEVER_PIVOT_Y, "the lever crosses its pivot height");
        assertEquals(d[3], b[3], "same lever height as the default");
        for (var cube : cubes(lever)) {
            var from = vector(cube, "from");
            var to = vector(cube, "to");
            assertEquals(16, from[0] + to[0], cube.get("name") + ": centred on X 8");
            assertEquals(16, from[2] + to[2], cube.get("name") + ": centred on Z 8, the pivot");
        }

        var off = json(shape.path("switch_module_1x1_off"));
        var on = json(shape.path("switch_module_1x1_on"));
        assertEquals(off.get("elements"), on.get("elements"), "on only swaps the texture");
        assertNotEquals(off.get("textures"), on.get("textures"));
        var guard = cubes(off).stream().filter(c -> vector(c, "from")[1] >= LEVER_PIVOT_Y).toList();
        assertFalse(guard.isEmpty(), "the guard is part of the housing models");
        // Sweep every lever cube through its travel and sample its surface: no point inside a guard cube.
        for (var cube : cubes(lever)) {
            var from = vector(cube, "from");
            var to = vector(cube, "to");
            for (double angle = -LEVER_TRAVEL; angle <= LEVER_TRAVEL + 1e-9; angle += 1) {
                double r = Math.toRadians(angle), cos = Math.cos(r), sin = Math.sin(r);
                for (double x = from[0]; x <= to[0] + 1e-9; x += 0.25)
                    for (double y = from[1]; y <= to[1] + 1e-9; y += 0.25)
                        for (double z = from[2]; z <= to[2] + 1e-9; z += 0.25) {
                            double dy = y - LEVER_PIVOT_Y, dz = z - LEVER_PIVOT_Z;
                            double[] p = {x, LEVER_PIVOT_Y + dy * cos - dz * sin, LEVER_PIVOT_Z + dy * sin + dz * cos};
                            for (var g : guard) {
                                var gf = vector(g, "from");
                                var gt = vector(g, "to");
                                boolean inside = true;
                                for (int axis = 0; axis < 3; axis++)
                                    inside &= p[axis] > gf[axis] + 1e-6 && p[axis] < gt[axis] - 1e-6;
                                assertFalse(inside, String.format("%s at %.0f° crosses %s at (%.2f, %.2f, %.2f)",
                                        cube.get("name").getAsString(), angle, g.get("name").getAsString(), p[0], p[1], p[2]));
                            }
                        }
            }
        }
        // The overlay is the default one, lit with the variant's own lit atlas.
        var indicator = json(shape.path("switch_module_1x1_indicator"));
        var standardIndicator = json("models/block/switch_module_1x1_indicator.json");
        assertEquals(cubes(standardIndicator).size(), cubes(indicator).size());
        for (int i = 0; i < cubes(indicator).size(); i++) {
            var mine = cubes(indicator).get(i);
            var theirs = cubes(standardIndicator).get(i);
            assertEquals(theirs.get("from"), mine.get("from"));
            assertEquals(theirs.get("to"), mine.get("to"));
            assertEquals(theirs.getAsJsonObject("faces").keySet(), mine.getAsJsonObject("faces").keySet());
            for (var face : mine.getAsJsonObject("faces").entrySet()) {
                assertEquals(theirs.getAsJsonObject("faces").getAsJsonObject(face.getKey()).get("uv"),
                        face.getValue().getAsJsonObject().get("uv"), "same overlay UVs");
                assertEquals("switch_module_on", sprite(indicator, face.getValue().getAsJsonObject()));
            }
        }
    }

    // --- Button: the cap sinks 1 unit when pressed -----------------------------------------------------------------

    @Test
    void mushroomCapSinksOneUnitWithoutTouchingTheHousing() throws Exception {
        var shape = SHAPES.get(4);
        var off = json(shape.path("button_module_1x1_cap_off"));
        var on = json(shape.path("button_module_1x1_cap_on"));
        assertEquals(off.get("elements"), on.get("elements"), "pressed keeps the geometry (the renderer moves it)");
        assertNotEquals(off.get("textures"), on.get("textures"), "pressed lights the cap");
        var housing = cubes(json(shape.path("button_module_1x1_housing")));
        double top = bounds(json(shape.path("button_module_1x1_housing")))[3];
        var pressed = new ArrayList<JsonObject>();
        for (var cube : cubes(off)) {
            var moved = cube.deepCopy();
            for (var key : new String[]{"from", "to"}) {
                var array = moved.getAsJsonArray(key);
                array.set(1, new com.google.gson.JsonPrimitive(array.get(1).getAsDouble() - 1));
            }
            pressed.add(moved);
        }
        assertNoCoplanarFaces("pressed mushroom", housing, pressed);
        assertNoCoplanarFaces("released mushroom", housing, cubes(off));
        // The wide cap still clears the housing when pressed: the mushroom silhouette stays.
        double widest = 0, capBottom = 16;
        for (var cube : cubes(off)) {
            double width = vector(cube, "to")[0] - vector(cube, "from")[0];
            if (width > widest) { widest = width; capBottom = vector(cube, "from")[1]; }
        }
        assertEquals(4, widest, "a cap as wide as the housing");
        assertTrue(capBottom - 1 > top, "pressed, the cap floats above the housing");
    }

    // --- Dial: the knob turns about the vertical axis through X/Z 8 ------------------------------------------------

    @Test
    void chickenHeadTurnsAboutTheDefaultAxisAndPointsBySilhouette() throws Exception {
        var shape = SHAPES.get(5);
        var knob = json(shape.path("dial_module_1x1_knob"));
        double housingTop = bounds(json(shape.path("dial_module_1x1_housing")))[3];
        double reach = maxReach(json("models/block/dial_module_1x1_knob.json"));
        assertTrue(maxReach(knob) <= reach + 1e-9, "no corner swings farther from the axis than the default knob's");
        double[] b = bounds(knob);
        assertTrue(b[2] >= housingTop, "the knob turns above the dial plate");
        assertEquals(16, b[0] + b[1], "symmetric about X 8");
        assertTrue(8 - b[4] > b[5] - 8, "asymmetric: reaches further north (the pointer) than south");
        // Mirror-symmetric in X cube by cube, so it turns without wobble.
        var boxes = new ArrayList<List<Double>>();
        for (var cube : cubes(knob)) {
            var f = vector(cube, "from");
            var t = vector(cube, "to");
            boxes.add(List.of(f[0], f[1], f[2], t[0], t[1], t[2]));
        }
        for (var box : boxes)
            assertTrue(boxes.contains(List.of(16 - box.get(3), box.get(1), box.get(2), 16 - box.get(0), box.get(4), box.get(5))),
                    "mirror of " + box);
        // The pointer has a light tip (parchment) on its north face: the angle reads from its colour too.
        var pointer = cube(knob, "knob_pointer");
        assertEquals(b[4], vector(pointer, "from")[2], "knob_pointer is the northmost cube");
    }

    private static double maxReach(JsonObject model) {
        double reach = 0;
        for (var cube : cubes(model)) {
            var f = vector(cube, "from");
            var t = vector(cube, "to");
            for (double x : new double[]{f[0], t[0]}) for (double z : new double[]{f[2], t[2]})
                reach = Math.max(reach, Math.hypot(x - 8, z - 8));
        }
        return reach;
    }

    // --- Gauge: the parchment arc under the renderer's pointer -----------------------------------------------------

    @Test
    void needleDialCarriesThePointerOverParchment() throws Exception {
        var shape = SHAPES.get(6);
        var model = json(shape.path("gauge_module_2x1"));
        var housing = cube(model, "housing");
        assertEquals(NEEDLE_FACE_Y, vector(housing, "to")[1], "dial face plane");
        var hub = cube(model, "needle_hub");
        var hf = vector(hub, "from");
        var ht = vector(hub, "to");
        assertEquals(NEEDLE_FACE_Y, hf[1], "the hub stands on the dial face");
        assertTrue(NEEDLE_PIVOT_X > hf[0] && NEEDLE_PIVOT_X < ht[0] && NEEDLE_PIVOT_Z > hf[2] && NEEDLE_PIVOT_Z < ht[2],
                "the hub covers the pivot");
        // Sample the housing top texture under the pointer, from where it leaves the hub to the tip.
        var up = housing.getAsJsonObject("faces").getAsJsonObject("up");
        var image = texture(model.getAsJsonObject("textures").get(up.get("texture").getAsString().substring(1)).getAsString());
        var uv = up.getAsJsonArray("uv");
        var from = vector(housing, "from");
        var to = vector(housing, "to");
        for (double angle = NEEDLE_MIN_DEGREES; angle <= NEEDLE_MAX_DEGREES + 1e-9; angle += 5) {
            double r = Math.toRadians(angle), dx = Math.sin(r), dz = -Math.cos(r);
            double tipX = NEEDLE_PIVOT_X + dx * NEEDLE_RADIUS, tipZ = NEEDLE_PIVOT_Z + dz * NEEDLE_RADIUS;
            assertTrue(tipX >= DIAL_WINDOW[0] && tipX <= DIAL_WINDOW[1] && tipZ >= DIAL_WINDOW[2] - 1e-9 && tipZ <= DIAL_WINDOW[3],
                    "tip inside the parchment window at " + angle + "°");
            double visible = 0;
            for (double s = 0; s <= NEEDLE_RADIUS + 1e-9; s += 0.05) {
                double x = NEEDLE_PIVOT_X + dx * s, z = NEEDLE_PIVOT_Z + dz * s;
                if (x >= hf[0] - 1e-6 && x <= ht[0] + 1e-6 && z >= hf[2] - 1e-6 && z <= ht[2] + 1e-6) continue; // under the hub
                visible += 0.05;
                int u = (int) Math.floor(uv.get(0).getAsDouble() + (x - from[0]) * (uv.get(2).getAsDouble() - uv.get(0).getAsDouble()) / (to[0] - from[0]));
                int v = (int) Math.floor(uv.get(1).getAsDouble() + (z - from[2]) * (uv.get(3).getAsDouble() - uv.get(1).getAsDouble()) / (to[2] - from[2]));
                int rgb = image.getRGB(Math.min(15, u), Math.min(15, v)) & 0xFFFFFF;
                assertTrue(DIAL_RGB.contains(rgb), String.format("pointer over #%06X at %.0f°, (%.2f, %.2f): not the dial", rgb, angle, x, z));
            }
            assertTrue(visible >= 1, "at least 1 unit of pointer shows at " + angle + "°");
        }
    }

    // --- Helpers ---------------------------------------------------------------------------------------------------

    /**
     * Guide §3: no two faces turned the same way in the same plane over an area (they z-fight), within or between the
     * given cube sets. Back-to-back faces of touching cubes (the guard cheek and the lever side) never show together.
     */
    private static void assertNoCoplanarFaces(String name, List<JsonObject> first, List<JsonObject> second) {
        for (var a : first) for (var b : second) {
            if (a == b) continue;
            for (var fa : a.getAsJsonObject("faces").keySet()) for (var fb : b.getAsJsonObject("faces").keySet()) {
                if (!fa.equals(fb)) continue;
                int axis = NORMAL.get(fa);
                double pa = vector(a, TO_SIDE.contains(fa) ? "to" : "from")[axis];
                double pb = vector(b, TO_SIDE.contains(fb) ? "to" : "from")[axis];
                if (Math.abs(pa - pb) > 1e-9) continue;
                double area = 1;
                for (int other = 0; other < 3; other++) {
                    if (other == axis) continue;
                    double lo = Math.max(vector(a, "from")[other], vector(b, "from")[other]);
                    double hi = Math.min(vector(a, "to")[other], vector(b, "to")[other]);
                    area *= Math.max(0, hi - lo);
                }
                assertEquals(0, area, 1e-9, name + ": " + a.get("name").getAsString() + "." + fa + " and "
                        + b.get("name").getAsString() + "." + fb + " share a plane");
            }
        }
    }
}
