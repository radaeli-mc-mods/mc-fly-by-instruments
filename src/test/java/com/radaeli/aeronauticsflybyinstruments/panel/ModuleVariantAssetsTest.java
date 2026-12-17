package com.radaeli.aeronauticsflybyinstruments.panel;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Module variant assets (docs/module-variants.md, guide §9.6): the item overrides on
 * {@code aeronautics_fly_by_instruments:variant}, and the material finishes (brass, andesite, industrial), which are
 * children of the default models that only swap housing textures painted inside the guide palette.
 */
class ModuleVariantAssetsTest {
    private static final String ROOT = "/assets/aeronautics_fly_by_instruments/";
    private static final String MOD = "aeronautics_fly_by_instruments";
    private static final String NS = MOD + ":block/";
    private static final String PREDICATE = MOD + ":variant";
    private static final List<String> FINISHES = List.of("brass", "andesite", "industrial");

    /** Global variant numbers (never change). */
    private static final Map<String, Integer> NUMBERS = Map.ofEntries(
            Map.entry("default", 0), Map.entry("brass", 1), Map.entry("andesite", 2), Map.entry("industrial", 3),
            Map.entry("jewel", 10), Map.entry("annunciator", 11), Map.entry("horn", 12), Map.entry("guarded", 13),
            Map.entry("mushroom", 14), Map.entry("chicken_head", 15), Map.entry("needle", 16));

    /** Item model -> its module's catalog (contract order, default first). */
    private static final Map<String, List<String>> CATALOG = new LinkedHashMap<>();
    /** Item model -> every block model the module draws (renderer parts and item models). */
    private static final Map<String, List<String>> PARTS = new LinkedHashMap<>();

    static {
        catalog("lamp_module", List.of("brass", "andesite", "industrial", "jewel"),
                "lamp_module_1x1_off", "lamp_module_1x1_on", "lamp_module_1x1_amber_off", "lamp_module_1x1_amber_on");
        catalog("lamp_module_2x1", List.of("brass", "andesite", "industrial", "annunciator"),
                "lamp_module_2x1_off", "lamp_module_2x1_on", "lamp_module_2x1_amber_off", "lamp_module_2x1_amber_on");
        catalog("buzzer_module", List.of("brass", "andesite", "industrial", "horn"), "buzzer_module_1x1");
        catalog("switch_module", List.of("brass", "andesite", "industrial", "guarded"),
                "switch_module_1x1_off", "switch_module_1x1_on", "switch_module_1x1_lever",
                "switch_module_1x1_indicator", "switch_module_1x1_item");
        catalog("button_module", List.of("brass", "andesite", "industrial", "mushroom"),
                "button_module_1x1_housing", "button_module_1x1_cap_off", "button_module_1x1_cap_on", "button_module_1x1_item");
        catalog("dial_module", List.of("brass", "andesite", "industrial", "chicken_head"),
                "dial_module_1x1_housing", "dial_module_1x1_knob", "dial_module_1x1_item");
        catalog("gauge_module", List.of("brass", "andesite", "industrial", "needle"), "gauge_module_2x1");
        catalog("fms_module", List.of("brass", "andesite"), "fms_module_2x3");
        catalog("attitude_indicator_module", List.of("brass", "andesite"),
                "attitude_indicator_desk", "attitude_indicator_wall", "attitude_indicator_item");
        catalog("attitude_indicator_3x3_module", List.of("brass", "andesite"),
                "attitude_indicator_3x3_desk", "attitude_indicator_3x3_wall", "attitude_indicator_3x3_item");
    }

    private static void catalog(String item, List<String> variants, String... parts) {
        var list = new ArrayList<String>();
        list.add("default");
        list.addAll(variants);
        CATALOG.put(item, List.copyOf(list));
        PARTS.put(item, List.of(parts));
    }

    /** Create textures a finish may reference by id (never copied: All Rights Reserved). */
    private static final Set<String> CREATE_TEXTURES = Set.of("create:block/brass_casing",
            "create:block/andesite_casing", "create:block/industrial_iron_block");

    /** Sprites the LampModuleRenderer classifies by name: a finish must keep them. */
    private static final Set<String> LAMP_FUNCTIONAL = Set.of(NS + "lamp_glass_red", NS + "lamp_glass_amber",
            NS + "lamp_filament_off", NS + "lamp_filament_on", NS + "lamp_filament_on_amber");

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
            0x13161D, 0x171B23, 0x20232A, 0x282C37, 0x333846, 0x464C5F, 0x5371C6, 0x5059AB
    );

    private JsonObject json(String path) throws Exception {
        try (var input = getClass().getResourceAsStream(ROOT + path)) {
            assertNotNull(input, path);
            return JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private boolean exists(String path) {
        return getClass().getResource(ROOT + path) != null;
    }

    private BufferedImage image(String id) throws Exception {
        assertTrue(id.startsWith(NS), id);
        try (var input = getClass().getResourceAsStream(ROOT + "textures/block/" + id.substring(NS.length()) + ".png")) {
            assertNotNull(input, id);
            return ImageIO.read(input);
        }
    }

    private static String modelPath(String id) {
        assertTrue(id.startsWith(MOD + ":"), id);
        return "models/" + id.substring(MOD.length() + 1) + ".json";
    }

    private static String target(String variant, String name) {
        return variant.equals("default") ? NS + name : NS + "variants/" + variant + "/" + name;
    }

    private static List<String> finishes(String item) {
        return CATALOG.get(item).stream().filter(FINISHES::contains).toList();
    }

    /** Default model of each custom_model_data value of the item (0 = parent). */
    private Map<Integer, String> defaultsByData(JsonObject item) {
        var byData = new TreeMap<Integer, String>();
        byData.put(0, item.get("parent").getAsString().substring(NS.length()));
        for (var override : item.getAsJsonArray("overrides")) {
            var predicate = override.getAsJsonObject().getAsJsonObject("predicate");
            if (predicate.has(PREDICATE)) continue;
            byData.put(predicate.get("custom_model_data").getAsInt(),
                    override.getAsJsonObject().get("model").getAsString().substring(NS.length()));
        }
        return byData;
    }

    @Test
    void itemOverridesCoverTheWholeCatalogInAscendingOrder() throws Exception {
        for (var entry : CATALOG.entrySet()) {
            String item = entry.getKey();
            var model = json("models/item/" + item + ".json");
            assertTrue(model.has("overrides"), item);
            var byData = defaultsByData(model);
            // Expected: plain custom_model_data overrides first, then per variant number every data value.
            var expected = new ArrayList<String>();
            for (int c : byData.keySet()) if (c > 0) expected.add("0/" + c + " -> " + NS + byData.get(c));
            for (String variant : entry.getValue()) {
                if (variant.equals("default")) continue;
                for (int c : byData.keySet()) {
                    expected.add(NUMBERS.get(variant) + "/" + c + " -> " + (c == 0
                            ? MOD + ":item/variants/" + variant + "/" + item
                            : target(variant, byData.get(c))));
                }
            }
            var actual = new ArrayList<String>();
            int lastNumber = -1, lastData = -1;
            for (JsonElement element : model.getAsJsonArray("overrides")) {
                var override = element.getAsJsonObject();
                var predicate = override.getAsJsonObject("predicate");
                for (String key : predicate.keySet()) {
                    assertTrue(key.equals("custom_model_data") || key.equals(PREDICATE), item + ": predicate " + key);
                }
                int number = predicate.has(PREDICATE) ? predicate.get(PREDICATE).getAsInt() : 0;
                int data = predicate.has("custom_model_data") ? predicate.get("custom_model_data").getAsInt() : 0;
                assertTrue(number > lastNumber || (number == lastNumber && data > lastData),
                        item + ": overrides sorted by variant number, then custom_model_data (" + number + "/" + data + ")");
                lastNumber = number;
                lastData = data;
                actual.add(number + "/" + data + " -> " + override.get("model").getAsString());
            }
            assertEquals(expected, actual, item + ": one override per catalog variant and custom_model_data");
        }
    }

    @Test
    void variantIconWrappersKeepTheItemDisplay() throws Exception {
        // An override replaces the whole model: the c = 0 target must carry the item's GUI/hand transforms.
        for (var entry : CATALOG.entrySet()) {
            String item = entry.getKey();
            var model = json("models/item/" + item + ".json");
            String parent = model.get("parent").getAsString().substring(NS.length());
            for (String variant : entry.getValue()) {
                if (variant.equals("default")) continue;
                var wrapper = json("models/item/variants/" + variant + "/" + item + ".json");
                assertEquals(target(variant, parent), wrapper.get("parent").getAsString(), item + "/" + variant);
                assertEquals(model.get("display"), wrapper.get("display"), item + "/" + variant + ": display");
            }
        }
    }

    @Test
    void everyItemOverrideTargetsAModelThatExists() throws Exception {
        // Shape variants (jewel, annunciator, horn, guarded, mushroom, chicken_head, needle) come from their own
        // sources; they are asserted here as well, so a missing shape model fails the integration build.
        for (String item : CATALOG.keySet()) {
            var model = json("models/item/" + item + ".json");
            assertTrue(exists(modelPath(model.get("parent").getAsString())), item + " parent");
            for (JsonElement element : model.getAsJsonArray("overrides")) {
                String target = element.getAsJsonObject().get("model").getAsString();
                assertTrue(exists(modelPath(target)), item + ": override target " + target + " exists");
            }
        }
    }

    @Test
    void everyFinishShipsEveryPartAsATextureOnlyChildOfTheDefault() throws Exception {
        for (String item : CATALOG.keySet()) for (String finish : finishes(item)) for (String name : PARTS.get(item)) {
            String path = "models/block/variants/" + finish + "/" + name + ".json";
            var child = json(path);
            assertEquals(NS + name, child.get("parent").getAsString(), path + ": child of the default model");
            assertFalse(child.has("elements"), path + ": same geometry (no own elements)");
            var parent = json("models/block/" + name + ".json");
            if (parent.has("render_type")) assertEquals(parent.get("render_type"), child.get("render_type"), path);
            var textures = new HashMap<String, String>();
            parent.getAsJsonObject("textures").entrySet().forEach(e -> textures.put(e.getKey(), e.getValue().getAsString()));
            for (var e : child.getAsJsonObject("textures").entrySet()) {
                String id = e.getValue().getAsString();
                assertTrue(parent.getAsJsonObject("textures").has(e.getKey()), path + ": overrides an existing key #" + e.getKey());
                assertTrue(id.startsWith(NS + "variants/" + finish + "/") || CREATE_TEXTURES.contains(id),
                        path + ": #" + e.getKey() + " is a texture of this finish or a Create casing (" + id + ")");
                textures.put(e.getKey(), id);
            }
            // Every face of the default geometry resolves to a texture that exists.
            for (var element : parent.getAsJsonArray("elements")) {
                for (var face : element.getAsJsonObject().getAsJsonObject("faces").entrySet()) {
                    String ref = face.getValue().getAsJsonObject().get("texture").getAsString();
                    assertTrue(ref.startsWith("#"), path + ": face texture by key");
                    String id = textures.get(ref.substring(1));
                    assertNotNull(id, path + ": " + ref + " resolves");
                    if (id.startsWith(NS)) assertNotNull(image(id), id);
                    else assertTrue(CREATE_TEXTURES.contains(id), path + ": unexpected texture " + id);
                }
            }
            String particle = textures.get("particle");
            assertNotNull(particle, path + ": particle");
            if (particle.startsWith(NS)) assertNotNull(image(particle), particle);
            // The lamp renderer separates glass and filament from the housing by sprite name.
            for (var e : parent.getAsJsonObject("textures").entrySet()) {
                if (LAMP_FUNCTIONAL.contains(e.getValue().getAsString())) {
                    assertEquals(e.getValue().getAsString(), textures.get(e.getKey()), path + ": lamp sprite #" + e.getKey() + " kept");
                }
            }
        }
    }

    @Test
    void finishTexturesAreOpaqueOneTexelPerUnitAndStrictlyWithinGuidePalette() throws Exception {
        var checked = new HashMap<String, Boolean>();
        for (String item : CATALOG.keySet()) for (String finish : finishes(item)) for (String name : PARTS.get(item)) {
            var child = json("models/block/variants/" + finish + "/" + name + ".json");
            for (var e : child.getAsJsonObject("textures").entrySet()) {
                String id = e.getValue().getAsString();
                if (!id.startsWith(NS) || checked.putIfAbsent(id, true) != null) continue;
                var img = image(id);
                // Same atlas size as the default texture of the same name (fms_housing replaces a 16x16 Create texture).
                String base = id.substring(id.lastIndexOf('/') + 1);
                int size = exists("textures/block/" + base + ".png") ? image(NS + base).getWidth() : 16;
                assertEquals(size, img.getWidth(), id);
                assertEquals(size, img.getHeight(), id);
                for (int y = 0; y < img.getHeight(); y++) for (int x = 0; x < img.getWidth(); x++) {
                    int argb = img.getRGB(x, y);
                    assertEquals(255, argb >>> 24, id + " opaque at " + x + "," + y);
                    int rgb = argb & 0xFFFFFF;
                    assertTrue(PALETTE_RGB.contains(rgb), String.format("%s pixel (%d,%d) #%06X outside guide palette", id, x, y, rgb));
                }
            }
        }
        assertFalse(checked.isEmpty());
    }

    @Test
    void finishesKeepTheFunctionalPixelsOfTheDefault() throws Exception {
        // Colour with function (guide §6): redstone, amber, parchment and lens pixels never change with a finish.
        Set<Integer> functional = Set.of(0x460000, 0x500101, 0x580101, 0x970000, 0xAE0000, 0xCD0000, 0xFD0000,
                0x676562, 0x949188, 0xD4C2A4, 0xE0D2AE, 0xEEE4CE, 0xF6EDD8, 0xF9F2DE,
                0x13161D, 0x171B23, 0x20232A, 0x282C37, 0x333846, 0x464C5F, 0x5371C6, 0x5059AB);
        for (String item : CATALOG.keySet()) for (String finish : finishes(item)) for (String name : PARTS.get(item)) {
            var child = json("models/block/variants/" + finish + "/" + name + ".json");
            for (var e : child.getAsJsonObject("textures").entrySet()) {
                String id = e.getValue().getAsString();
                if (!id.startsWith(NS)) continue;
                String base = id.substring(id.lastIndexOf('/') + 1);
                if (!exists("textures/block/" + base + ".png")) continue;
                var original = image(NS + base);
                var variant = image(id);
                for (int y = 0; y < original.getHeight(); y++) for (int x = 0; x < original.getWidth(); x++) {
                    int rgb = original.getRGB(x, y) & 0xFFFFFF;
                    if (functional.contains(rgb)) {
                        assertEquals(rgb, variant.getRGB(x, y) & 0xFFFFFF,
                                String.format("%s keeps the functional pixel (%d,%d)", id, x, y));
                    }
                }
            }
        }
    }
}
