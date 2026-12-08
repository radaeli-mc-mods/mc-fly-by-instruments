package com.radaeli.aeronauticsflybyinstruments.block;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Copycat Modular Table (v0.5.0-beta.6): the base table's slab and blockstate with an empty look in the andesite ramp
 * (our take on Create's copycat base). The client model re-textures the front face by the partition in
 * blockbench/copycat-modular-table/README.md: centre 12x12 = top, 2 px edge strips and 2x2 corners = rim unless joined.
 */
class CopycatModularTableAssetsTest {
    private static final String NS = "aeronautics_fly_by_instruments";
    private static final String ROOT = "/assets/" + NS + "/";
    /** Andesite ramp (guide §5). */
    private static final Set<Integer> PALETTE = Set.of(0x505351, 0x60635F, 0x686C68, 0x707570, 0x828784, 0x8F9691,
            0x9AA49D, 0xA8B3AB);

    private static JsonObject json(String path) throws Exception {
        try (var input = CopycatModularTableAssetsTest.class.getResourceAsStream(ROOT + path)) {
            assertNotNull(input, path);
            return JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static BufferedImage texture(String name) throws Exception {
        try (var input = CopycatModularTableAssetsTest.class.getResourceAsStream(ROOT + "textures/block/" + name + ".png")) {
            assertNotNull(input, name);
            return ImageIO.read(input);
        }
    }

    @Test
    void slabIsTheBaseTablesAndKeepsOneTexelPerUnit() throws Exception {
        var model = json("models/block/copycat_modular_table.json");
        var base = json("models/block/modular_table_base.json");
        var elements = model.getAsJsonArray("elements");
        assertEquals(1, elements.size());
        var cube = elements.get(0).getAsJsonObject();
        var baseCube = base.getAsJsonArray("elements").get(0).getAsJsonObject();
        assertEquals(baseCube.get("from"), cube.get("from"), "same slab as modular_table_base");
        assertEquals(baseCube.get("to"), cube.get("to"), "same 4 px thickness (PanelCoordinates.SURFACE)");
        assertEquals("[16,4,16]", cube.get("to").toString());
        var textures = model.getAsJsonObject("textures");
        Map<String, String> sprite = new HashMap<>();
        for (var face : cube.getAsJsonObject("faces").entrySet()) {
            var faceJson = face.getValue().getAsJsonObject();
            var id = textures.get(faceJson.get("texture").getAsString().substring(1)).getAsString();
            assertTrue(id.startsWith(NS + ":block/"), id);
            sprite.put(face.getKey(), id.substring(id.indexOf('/') + 1));
            var uv = faceJson.getAsJsonArray("uv");
            boolean flat = face.getKey().equals("up") || face.getKey().equals("down");
            assertEquals(16, uv.get(2).getAsDouble() - uv.get(0).getAsDouble(), face.getKey());
            assertEquals(flat ? 16 : 4, uv.get(3).getAsDouble() - uv.get(1).getAsDouble(), face.getKey() + ": 1 texel per unit");
            if (!flat) assertEquals(12, uv.get(1).getAsDouble(), "sides use rows 12-16 (default UV of y 0..4)");
            assertEquals(face.getKey().equals("down"), faceJson.has("cullface"), "only the bottom culls, as the base");
        }
        // The client model's fallbacks: these sprite names are the contract (README).
        assertEquals("copycat_modular_table", sprite.get("up"));
        assertEquals("copycat_modular_table_top", sprite.get("down"));
        for (var side : new String[]{"north", "south", "east", "west"}) assertEquals("copycat_modular_table_side", sprite.get(side));
        assertEquals(NS + ":block/copycat_modular_table", textures.get("particle").getAsString());
    }

    @Test
    void blockstateCopiesTheBaseTablesStructure() throws Exception {
        var variants = json("blockstates/copycat_modular_table.json").getAsJsonObject("variants");
        var base = json("blockstates/modular_table_base.json").getAsJsonObject("variants");
        assertEquals(base.keySet(), variants.keySet());
        for (var key : base.keySet()) {
            var expected = base.getAsJsonObject(key).deepCopy();
            expected.addProperty("model", NS + ":block/copycat_modular_table");
            assertEquals(expected, variants.getAsJsonObject(key), key);
        }
        assertEquals(NS + ":block/copycat_modular_table",
                json("models/item/copycat_modular_table.json").get("parent").getAsString());
    }

    @Test
    void texturesAreOpaqueSixteenPixelsInTheAndesiteRamp() throws Exception {
        for (var name : new String[]{"copycat_modular_table", "copycat_modular_table_top", "copycat_modular_table_side"}) {
            var image = texture(name);
            assertEquals(16, image.getWidth(), name);
            assertEquals(16, image.getHeight(), name);
            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
                int argb = image.getRGB(x, y);
                assertEquals(0xFF, argb >>> 24, name + " opaque");
                assertTrue(PALETTE.contains(argb & 0xFFFFFF), name + " palette at " + x + "," + y);
            }
        }
    }

    @Test
    void emptyPartsJoinSeamlesslyAcrossThePartition() throws Exception {
        var front = texture("copycat_modular_table");
        var top = texture("copycat_modular_table_top");
        // The centre 12x12 of the empty front is the empty top: a TOP region looks the same on either sprite.
        for (int y = 2; y < 14; y++) for (int x = 2; x < 14; x++) {
            assertEquals(top.getRGB(x, y), front.getRGB(x, y), "centre at " + x + "," + y);
        }
        // The empty top is an X whose diagonals run corner to corner, so joined tables continue it as a lattice.
        int diagonal = top.getRGB(0, 0);
        for (int i = 0; i < 16; i++) {
            assertEquals(diagonal, top.getRGB(i, i), "diagonal at " + i);
            assertEquals(diagonal, top.getRGB(i, 15 - i), "anti-diagonal at " + i);
        }
        // Edge strips have no end caps: each rim row/column is one colour along the strip (2..13).
        for (int line : new int[]{0, 1, 14, 15}) for (int i = 2; i < 14; i++) {
            assertEquals(front.getRGB(2, line), front.getRGB(i, line), "rim row " + line);
            assertEquals(front.getRGB(line, 2), front.getRGB(line, i), "rim column " + line);
        }
        // The four 2x2 corners are the same bracket, so a corner reads the same whatever its edges join.
        for (int dy = 0; dy < 2; dy++) for (int dx = 0; dx < 2; dx++) {
            int nw = front.getRGB(dx, dy);
            assertEquals(nw, front.getRGB(14 + dx, dy));
            assertEquals(nw, front.getRGB(dx, 14 + dy));
            assertEquals(nw, front.getRGB(14 + dx, 14 + dy));
        }
        // Side band: rows 12-15 (the static UV) repeat the band of rows 0-3, without end caps.
        var side = texture("copycat_modular_table_side");
        for (int y = 0; y < 4; y++) for (int x = 0; x < 16; x++) assertEquals(side.getRGB(x, y), side.getRGB(x, 12 + y));
    }
}
