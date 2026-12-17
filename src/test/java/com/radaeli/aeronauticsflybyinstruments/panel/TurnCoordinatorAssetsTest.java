package com.radaeli.aeronauticsflybyinstruments.panel;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Turn Coordinator (blockbench/turn-coordinator-module-1x1, turn-coordinator-module-2x2 and altitude-instrument-items,
 * guide §9.2 and §9.4). The table models are the housings of the Altimeter Module with the VSI's plain front (the
 * dial is drawn by TurnCoordinatorDisplayLayout); the items are pocket gauges with their own painted dial.
 */
class TurnCoordinatorAssetsTest {
    private static final String ROOT = "/assets/aeronautics_fly_by_instruments/";
    private static final String NS = "aeronautics_fly_by_instruments:block/";

    private JsonObject json(String path) throws Exception {
        try (var input = getClass().getResourceAsStream(ROOT + path)) {
            assertNotNull(input, path);
            return JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private BufferedImage atlas(String path) throws Exception {
        try (var input = getClass().getResourceAsStream(ROOT + "textures/block/" + path + ".png")) {
            assertNotNull(input, path);
            return ImageIO.read(input);
        }
    }

    private JsonObject block(String name) throws Exception {
        return json("models/block/" + name + ".json");
    }

    private static String texture(JsonObject model) {
        return model.getAsJsonObject("textures").get("0").getAsString();
    }

    @Test
    void tableModelsAreTheAltitudeHousings() throws Exception {
        // Same geometry as the VSI (the same lenses in TurnCoordinatorDisplayRenderer), own atlas.
        for (var pair : List.of(List.of("turn_coordinator_module_1x1", "vertical_speed_indicator_module_1x1"),
                List.of("turn_coordinator_module_1x1_desk", "vertical_speed_indicator_module_1x1_desk"),
                List.of("turn_coordinator_2x2_desk", "vertical_speed_indicator_2x2_desk"),
                List.of("turn_coordinator_2x2_wall", "vertical_speed_indicator_2x2_wall"))) {
            var turn = block(pair.get(0));
            assertEquals(block(pair.get(1)).get("elements"), turn.get("elements"), pair.get(0) + ": shared housing");
            String expected = pair.get(0).contains("2x2") ? "turn_coordinator_2x2_module" : "turn_coordinator_module";
            assertEquals(NS + expected, texture(turn), pair.get(0));
        }
    }

    @Test
    void atlasesAreOpaqueAndTheTwoByTwoLensIsItsOwn() throws Exception {
        var small = atlas("turn_coordinator_module");
        var big = atlas("turn_coordinator_2x2_module");
        assertEquals(16, small.getWidth());
        assertEquals(32, big.getWidth());
        for (var image : List.of(small, big)) {
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    assertEquals(255, image.getRGB(x, y) >>> 24, "opaque at " + x + "," + y);
                }
            }
        }
        // The 2x2 differs from the VSI only in the 8 x 8 lens (screen face 1..8, 1..8: LENS.turn).
        var vsi = atlas("vertical_speed_indicator_2x2_module");
        int lens = 0;
        for (int y = 0; y < 32; y++) {
            for (int x = 0; x < 32; x++) {
                if (big.getRGB(x, y) == vsi.getRGB(x, y)) continue;
                assertTrue(x >= 1 && x < 9 && y >= 1 && y < 9, "only the lens changes, not " + x + "," + y);
                lens++;
            }
        }
        assertTrue(lens >= 6, "the turn lens has its wings and tube (" + lens + " px)");
    }

    @Test
    void itemsHandTheTableItsHousingsThroughCustomModelData() throws Exception {
        var small = json("models/item/turn_coordinator_module.json");
        var big = json("models/item/turn_coordinator_2x2_module.json");
        assertEquals(NS + "turn_coordinator_item", small.get("parent").getAsString());
        assertEquals(NS + "turn_coordinator_2x2_item", big.get("parent").getAsString());
        assertEquals(Map.of(1, "turn_coordinator_module_1x1", 2, "turn_coordinator_module_1x1_desk"), byData(small));
        assertEquals(Map.of(1, "turn_coordinator_2x2_wall", 2, "turn_coordinator_2x2_desk"), byData(big));
        for (var item : List.of(small, big)) {
            assertEquals("front", item.get("gui_light").getAsString());
            assertEquals(90, item.getAsJsonObject("display").getAsJsonObject("gui").getAsJsonArray("rotation")
                    .get(0).getAsInt(), "the inventory shows the painted dial");
        }
        // Finishes of the 2x2 (brass 1, andesite 2) for the icon and both housings.
        for (var finish : List.of("brass", "andesite")) {
            for (var model : List.of("turn_coordinator_2x2_desk", "turn_coordinator_2x2_wall", "turn_coordinator_2x2_item")) {
                assertNotNull(getClass().getResourceAsStream(ROOT + "models/block/variants/" + finish + "/" + model + ".json"),
                        finish + "/" + model);
            }
            assertTrue(big.toString().contains("block/variants/" + finish + "/turn_coordinator_2x2_desk"), finish);
        }
    }

    @Test
    void pocketGaugesShareTheAltitudeShapesWithTheirOwnDial() throws Exception {
        assertEquals(block("altimeter_item").get("elements"), block("turn_coordinator_item").get("elements"), "round");
        assertEquals(block("altimeter_2x2_item").get("elements"), block("turn_coordinator_2x2_item").get("elements"),
                "square");
        assertEquals(NS + "turn_coordinator_item", texture(block("turn_coordinator_item")));
        assertEquals(NS + "turn_coordinator_item", texture(block("turn_coordinator_2x2_item")));
        // The dial (round lens at 15,1, 10 x 10) reads apart from the altimeter's and the VSI's.
        var turn = atlas("turn_coordinator_item");
        for (var other : List.of("altimeter_item", "vertical_speed_indicator_item")) {
            var image = atlas(other);
            int differ = 0;
            for (int y = 1; y < 11; y++) {
                for (int x = 15; x < 25; x++) if (turn.getRGB(x, y) != image.getRGB(x, y)) differ++;
            }
            assertTrue(differ >= 20, "the turn coordinator and " + other + " dials read apart (" + differ + " px)");
        }
    }

    @Test
    void theAttitudeThreeByThreeAndTheNavigationDisplayUseThePocketGauges() throws Exception {
        // 2026-12-17: the small Navigation Display is round like the other small instruments with a big version; the
        // Attitude Indicator 3x3 is the square gauge with the Attitude Indicator's painted horizon.
        assertEquals(block("altimeter_item").get("elements"), block("navigation_display_item").get("elements"), "round");
        assertEquals(block("altimeter_2x2_item").get("elements"), block("attitude_indicator_3x3_item").get("elements"),
                "square");
        assertEquals(block("altimeter_2x2_item").get("elements"), block("navigation_display_3x3_item").get("elements"),
                "square");
        assertEquals(NS + "navigation_display_item", json("models/item/navigation_display_module.json").get("parent").getAsString());
        assertEquals(NS + "attitude_indicator_3x3_item",
                json("models/item/attitude_indicator_3x3_module.json").get("parent").getAsString());
        // The horizon: sky over ground on the square lens (15,15, 10 x 10): the top row lens blue-grey, the bottom wood.
        var horizon = atlas("attitude_indicator_3x3_item");
        assertEquals(0x464C5F, horizon.getRGB(20, 17) & 0xFFFFFF, "sky");
        assertEquals(0x4F3118, horizon.getRGB(20, 23) & 0xFFFFFF, "ground");
        for (var finish : List.of("brass", "andesite")) {
            for (var model : List.of("navigation_display_item", "navigation_display_3x3_item", "attitude_indicator_3x3_item")) {
                assertNotNull(getClass().getResourceAsStream(ROOT + "models/block/variants/" + finish + "/" + model + ".json"),
                        finish + "/" + model);
            }
        }
    }

    /** custom_model_data -> block model name of the overrides without a variant predicate. */
    private static Map<Integer, String> byData(JsonObject item) {
        var map = new HashMap<Integer, String>();
        for (var o : item.getAsJsonArray("overrides")) {
            var predicate = o.getAsJsonObject().getAsJsonObject("predicate");
            if (predicate.size() != 1 || !predicate.has("custom_model_data")) continue;
            map.put(predicate.get("custom_model_data").getAsInt(),
                    o.getAsJsonObject().get("model").getAsString().substring(NS.length()));
        }
        return map;
    }
}
