package com.radaeli.aeronauticsflybyinstruments.block;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Copycat Modular Table (v0.5.0-beta.6): the base table's slab and blockstate, empty in Create's own copycat texture
 * (create:block/copycat_base, cut out) laid out as Create's copycat panel: a 2 px band next to the front showing the
 * texture's top edge and a 2 px band next to the back showing its bottom edge. The client model re-textures the same
 * bands and the front partition from the materials, or from Create's copycat base block when a part is bare.
 */
class CopycatModularTableAssetsTest {
    private static final String NS = "aeronautics_fly_by_instruments";
    private static final String ROOT = "/assets/" + NS + "/";
    private static final String COPYCAT_BASE = "create:block/copycat_base";

    private static JsonObject json(String path) throws Exception {
        try (var input = CopycatModularTableAssetsTest.class.getResourceAsStream(ROOT + path)) {
            assertNotNull(input, path);
            return JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    @Test
    void slabIsTheBaseTablesInTwoCopycatBands() throws Exception {
        var model = json("models/block/copycat_modular_table.json");
        var base = json("models/block/modular_table_base.json");
        assertEquals("minecraft:cutout", model.get("render_type").getAsString(), "the copycat base is cut out");
        var textures = model.getAsJsonObject("textures");
        for (var entry : textures.entrySet()) assertEquals(COPYCAT_BASE, entry.getValue().getAsString(), entry.getKey());
        var elements = model.getAsJsonArray("elements");
        assertEquals(2, elements.size());
        var back = elements.get(0).getAsJsonObject();
        var front = elements.get(1).getAsJsonObject();
        var baseCube = base.getAsJsonArray("elements").get(0).getAsJsonObject();
        assertEquals(baseCube.get("from"), back.get("from"), "same slab as modular_table_base");
        assertEquals(baseCube.get("to"), front.get("to"), "same 4 px thickness (PanelCoordinates.SURFACE)");
        assertEquals("[16,2,16]", back.get("to").toString());
        assertEquals("[0,2,0]", front.get("from").toString());
        // Each band shows one edge of the copycat texture, 1 texel per unit: front band rows 0-2, back band 14-16.
        for (var band : new JsonObject[]{back, front}) {
            boolean isFront = band == front;
            var faces = band.getAsJsonObject("faces");
            assertEquals(5, faces.size(), "no face between the bands");
            for (var face : faces.entrySet()) {
                var faceJson = face.getValue().getAsJsonObject();
                var uv = faceJson.getAsJsonArray("uv");
                boolean flat = face.getKey().equals("up") || face.getKey().equals("down");
                if (flat) assertEquals(isFront ? "up" : "down", face.getKey(), "front band carries the front");
                assertEquals(16, uv.get(2).getAsDouble() - uv.get(0).getAsDouble(), face.getKey());
                if (flat) {
                    assertEquals(16, uv.get(3).getAsDouble() - uv.get(1).getAsDouble(), face.getKey());
                } else {
                    assertEquals(isFront ? 0 : 14, uv.get(1).getAsDouble(), face.getKey() + " band rows");
                    assertEquals(2, uv.get(3).getAsDouble() - uv.get(1).getAsDouble(), face.getKey() + ": 1 texel per unit");
                }
                assertEquals(face.getKey().equals("down"), faceJson.has("cullface"), "only the bottom culls, as the base");
            }
        }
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
}
