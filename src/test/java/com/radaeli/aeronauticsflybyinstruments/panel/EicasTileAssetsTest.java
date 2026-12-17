package com.radaeli.aeronauticsflybyinstruments.panel;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * EICAS Screen Tile assets (blockbench/eicas-screen-tile, docs/eicas-plan.md §11, guide §9.2): the lone tile is one
 * 4 x 4 x 2 cube on the eicas_frame atlas that the renderer also builds the fused 9-slice carcass from; the item is a
 * flat screen; the brass and andesite finishes swap the atlas only.
 */
class EicasTileAssetsTest {
    private static final String ROOT = "/assets/aeronautics_fly_by_instruments/";
    private static final String NS = "aeronautics_fly_by_instruments:";

    private JsonObject json(String path) throws Exception {
        try (var input = getClass().getResourceAsStream(ROOT + path)) {
            assertNotNull(input, path);
            return JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private BufferedImage image(String path) throws Exception {
        try (var input = getClass().getResourceAsStream(ROOT + "textures/block/" + path + ".png")) {
            assertNotNull(input, path);
            return ImageIO.read(input);
        }
    }

    @Test
    void loneTileIsOneFlatCubeWithTheLensOnTop() throws Exception {
        var model = json("models/block/eicas_tile.json");
        var elements = model.getAsJsonArray("elements");
        assertEquals(1, elements.size());
        var cube = elements.get(0).getAsJsonObject();
        assertEquals("[6,0,6]", cube.get("from").toString());
        assertEquals("[10,2,10]", cube.get("to").toString());
        assertTrue(cube.getAsJsonObject("faces").has("up"), "lens");
        assertEquals(NS + "block/eicas_frame", model.getAsJsonObject("textures").get("0").getAsString());
    }

    @Test
    void framesAre32SquareAndOpaque() throws Exception {
        for (var path : List.of("eicas_frame", "variants/brass/eicas_frame", "variants/andesite/eicas_frame")) {
            var frame = image(path);
            assertEquals(32, frame.getWidth(), path);
            assertEquals(32, frame.getHeight(), path);
            for (int y = 0; y < 14; y++) {
                for (int x = 0; x < 18; x++) assertEquals(255, frame.getRGB(x, y) >>> 24, path + " opaque " + x + "," + y);
            }
        }
    }

    @Test
    void finishesKeepTheLens() throws Exception {
        var plain = image("eicas_frame");
        for (var finish : List.of("brass", "andesite")) {
            var other = image("variants/" + finish + "/eicas_frame");
            for (int y = 1; y < 9; y++) for (int x = 1; x < 9; x++) assertEquals(plain.getRGB(x, y), other.getRGB(x, y));
            for (int y = 8; y < 16; y++) for (int x = 10; x < 18; x++) assertEquals(plain.getRGB(x, y), other.getRGB(x, y));
            assertNotEquals(plain.getRGB(0, 0), other.getRGB(0, 0), finish + " repaints the rim");
            var tile = json("models/block/variants/" + finish + "/eicas_tile.json");
            assertEquals(NS + "block/eicas_tile", tile.get("parent").getAsString());
            assertEquals(NS + "block/variants/" + finish + "/eicas_frame",
                    tile.getAsJsonObject("textures").get("0").getAsString());
        }
    }

    @Test
    void itemIsAFlatScreenAndHandsTheTableItsTile() throws Exception {
        var item = json("models/item/eicas_screen_tile.json");
        assertEquals(NS + "block/eicas_screen_tile_item", item.get("parent").getAsString());
        var overrides = item.getAsJsonArray("overrides").toString();
        assertTrue(overrides.contains("\"custom_model_data\":1},\"model\":\"" + NS + "block/eicas_tile\""), overrides);
        for (var finish : List.of("brass", "andesite")) {
            assertTrue(overrides.contains(NS + "block/variants/" + finish + "/eicas_tile"), finish);
            assertTrue(overrides.contains(NS + "item/variants/" + finish + "/eicas_screen_tile"), finish);
            assertNotNull(json("models/item/variants/" + finish + "/eicas_screen_tile.json"));
        }
        var block = json("models/block/eicas_screen_tile_item.json");
        assertEquals(2, block.getAsJsonArray("elements").size());
        assertEquals(16, image("eicas_screen_tile_item").getWidth());
    }
}
