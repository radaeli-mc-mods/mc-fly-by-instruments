package com.radaeli.aeronauticsflybyinstruments.block;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import javax.imageio.ImageIO;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Navigation Display 2x2 and 3x3 (v0.6 beta 2, proposal A "twin of the Attitude"): the same carcass as the Attitude
 * Indicator of the same size, cube for cube and UV for UV, so the guide checks of {@link AttitudeIndicatorAssetsTest}
 * and {@link AttitudeIndicator3x3AssetsTest} hold for it too. Only the atlas differs: the lens carries a compass ring
 * and a brass lubber mark instead of the plain glint.
 */
class NavigationDisplayAssetsTest {
    private static final String NS = "aeronautics_fly_by_instruments";
    /** Guide §5 ramps used by the atlas: industrial iron, dark metal, brass, dark lens. */
    private static final Set<Integer> PALETTE = Set.of(
            0x353438, 0x3F3E42, 0x4F4F4F, 0x595858, 0x676161, 0x757171,
            0x2B2B2B, 0x353535, 0x3B3B3C, 0x464647,
            0x592424, 0x724731, 0x9E6947, 0xBF8E55, 0xCEA05A, 0xE4B763, 0xF7CB6C, 0xFFEB8C,
            0x13161D, 0x171B23, 0x20232A, 0x282C37, 0x333846, 0x464C5F, 0x5371C6, 0x5059AB);

    private static JsonObject json(String path) throws Exception {
        try (var input = NavigationDisplayAssetsTest.class.getResourceAsStream("/assets/" + NS + "/" + path)) {
            assertNotNull(input, path);
            return JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    @ParameterizedTest
    @CsvSource({"navigation_display, attitude_indicator", "navigation_display_3x3, attitude_indicator_3x3"})
    void carcassIsTheAttitudeTwin(String nav, String attitude) throws Exception {
        for (String shape : new String[]{"_desk", "_wall"}) {
            var model = json("models/block/" + nav + shape + ".json");
            var twin = json("models/block/" + attitude + shape + ".json");
            assertEquals(twin.get("elements"), model.get("elements"), nav + shape + ": same cubes and UVs as " + attitude);
            assertEquals("create:block/industrial_iron_block", model.getAsJsonObject("textures").get("particle").getAsString());
            assertEquals(NS + ":block/" + nav + "_module", model.getAsJsonObject("textures").get("0").getAsString());
        }
    }

    @ParameterizedTest
    @CsvSource({"navigation_display, 32", "navigation_display_3x3, 64"})
    void atlasIsSquareOpaqueInThePaletteAndHasTheLubberMark(String nav, int size) throws Exception {
        try (var input = NavigationDisplayAssetsTest.class.getResourceAsStream(
                "/assets/" + NS + "/textures/block/" + nav + "_module.png")) {
            assertNotNull(input);
            var image = ImageIO.read(input);
            assertEquals(size, image.getWidth());
            assertEquals(size, image.getHeight());
            for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
                int argb = image.getRGB(x, y);
                assertEquals(255, argb >>> 24, "opaque at " + x + "," + y);
                assertTrue(PALETTE.contains(argb & 0xFFFFFF), "palette colour at " + x + "," + y + ": "
                        + Integer.toHexString(argb & 0xFFFFFF));
            }
            // The lens (inside the 1 px frame of the screen face) carries brass on its top row: the lubber mark.
            int lensWidth = size == 32 ? 8 : 12;
            boolean brass = false;
            for (int x = 1; x <= lensWidth; x++) brass |= (image.getRGB(x, 2) & 0xFFFFFF) == 0xCEA05A;
            assertTrue(brass, "lubber mark on the lens");
        }
    }

    @ParameterizedTest
    @CsvSource({"navigation_display", "navigation_display_3x3"})
    void itemShowsThePlateAndTheTableAsksForWedgeAndPlate(String nav) throws Exception {
        var item = json("models/item/" + nav + "_module.json");
        // The icons are the pocket gauges (blockbench/altitude-instrument-items): round 2x2, square 3x3.
        assertEquals(NS + ":block/" + nav + "_item", item.get("parent").getAsString());
        var overrides = new HashMap<Integer, String>();
        var variants = new HashMap<Integer, Integer>();
        for (var entry : item.getAsJsonArray("overrides")) {
            var predicate = entry.getAsJsonObject().getAsJsonObject("predicate");
            if (predicate.has(NS + ":variant")) {
                variants.merge(predicate.get(NS + ":variant").getAsInt(), 1, Integer::sum);
                continue;
            }
            overrides.put(predicate.get("custom_model_data").getAsInt(), entry.getAsJsonObject().get("model").getAsString());
        }
        assertEquals(Map.of(1, NS + ":block/" + nav + "_wall", 2, NS + ":block/" + nav + "_desk"), overrides);
        assertEquals(Map.of(1, 3, 2, 3), variants, "brass and andesite: icon, plate and wedge each");
        for (String finish : new String[]{"brass", "andesite"}) {
            for (String shape : new String[]{"_desk", "_wall"}) {
                var child = json("models/block/variants/" + finish + "/" + nav + shape + ".json");
                assertEquals(NS + ":block/" + nav + shape, child.get("parent").getAsString());
            }
        }
    }
}
