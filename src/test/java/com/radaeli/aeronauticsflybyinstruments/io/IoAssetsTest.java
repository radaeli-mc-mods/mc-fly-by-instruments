package com.radaeli.aeronauticsflybyinstruments.io;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The I/O Port models, its blockstate and its mount table agree with each other and with the blocks they name. */
class IoAssetsTest {
    private static final String ID = "aeronautics_fly_by_instruments";
    private static final String ROOT = "/assets/" + ID + "/";
    private static final String DATA = "/data/" + ID + "/";
    private static final Pattern ENTRY = Pattern.compile("x|[0-5][dunswe]?");

    private JsonObject json(String path) throws Exception {
        try (var input = getClass().getResourceAsStream(path)) {
            assertNotNull(input, path);
            return JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private JsonObject model(String reference) throws Exception {
        return json(ROOT + "models/" + reference.substring(reference.indexOf(':') + 1) + ".json");
    }

    private JsonArray elements(JsonObject model) throws Exception {
        return model.has("elements") ? model.getAsJsonArray("elements")
                : elements(model(model.get("parent").getAsString()));
    }

    private static int[] ints(JsonArray array) {
        return new int[]{array.get(0).getAsInt(), array.get(1).getAsInt(), array.get(2).getAsInt()};
    }

    @Test
    void theModelCuboidsAreTheCollisionBoxes() throws Exception {
        var elements = elements(model(ID + ":block/io_port"));
        assertEquals(IoPortBlock.BOXES.length, elements.size());
        for (int i = 0; i < elements.size(); i++) {
            int[] box = IoPortBlock.BOXES[i];
            var cube = elements.get(i).getAsJsonObject();
            assertArrayEquals(new int[]{box[0], box[2], box[0]}, ints(cube.getAsJsonArray("from")));
            assertArrayEquals(new int[]{box[1], box[3], box[1]}, ints(cube.getAsJsonArray("to")));
        }
    }

    @Test
    void everyStateHasAModelSeatedByItsDepthAndShift() throws Exception {
        var variants = json(ROOT + "blockstates/io_port.json").getAsJsonObject("variants");
        assertEquals(6 * (IoMounts.MAX_DEPTH + 1) * IoShift.values().length * 2, variants.size());
        var flat = elements(model(ID + ":block/io_port"));
        for (Direction facing : Direction.values()) {
            for (int depth = 0; depth <= IoMounts.MAX_DEPTH; depth++) {
                for (IoShift shift : IoShift.values()) {
                    for (boolean powered : new boolean[]{false, true}) {
                        String key = "depth=" + depth + ",facing=" + facing.getName() + ",powered=" + powered
                                + ",shift=" + shift.getSerializedName();
                        var variant = variants.getAsJsonObject(key);
                        assertNotNull(variant, key);
                        var moved = elements(model(variant.get("model").getAsString()));
                        var step = shift.model();
                        for (int i = 0; i < flat.size(); i++) {
                            int[] from = ints(flat.get(i).getAsJsonObject().getAsJsonArray("from"));
                            if (step != null) {
                                from[0] += step.getStepX() * IoShift.PIXELS;
                                from[2] += step.getStepZ() * IoShift.PIXELS;
                            }
                            from[1] -= depth;
                            assertArrayEquals(from, ints(moved.get(i).getAsJsonObject().getAsJsonArray("from")), key);
                        }
                        // The turns of the blockstate take the model's shift where the code says it goes.
                        int x = variant.has("x") ? variant.get("x").getAsInt() : 0;
                        int y = variant.has("y") ? variant.get("y").getAsInt() : 0;
                        assertArrayEquals(normal(facing), turn(Direction.UP, x, y), key);
                        if (step != null) assertArrayEquals(normal(shift.toWorld(facing)), turn(step, x, y), key);
                    }
                }
            }
        }
    }

    private static int[] normal(Direction direction) {
        return new int[]{direction.getStepX(), direction.getStepY(), direction.getStepZ()};
    }

    /** Minecraft's blockstate rotation: x first (about X), then y (about Y), both clockwise in its convention. */
    private static int[] turn(Direction direction, int x, int y) {
        int[] v = normal(direction);
        for (int i = 0; i < (x / 90) % 4; i++) v = new int[]{v[0], v[2], -v[1]};
        for (int i = 0; i < (y / 90) % 4; i++) v = new int[]{-v[2], v[1], v[0]};
        return v;
    }

    @Test
    void theMountTableNamesRealStatesAndCoversEveryOne() throws Exception {
        var values = json(DATA + "data_maps/block/io_mount.json").getAsJsonObject("values");
        List<String> problems = new ArrayList<>();
        int blocks = 0;
        for (var row : values.entrySet()) {
            Map<String, String> states = new LinkedHashMap<>();
            row.getValue().getAsJsonObject().getAsJsonObject("states").entrySet()
                    .forEach(e -> states.put(e.getKey(), e.getValue().getAsString()));
            for (var entry : states.values()) {
                String[] faces = entry.split(" ");
                if (faces.length != 6) problems.add(row.getKey() + ": " + entry);
                for (int i = 0; i < faces.length; i++) {
                    if (!ENTRY.matcher(faces[i]).matches()) problems.add(row.getKey() + ": " + faces[i]);
                    var mount = IoMounts.Mount.parse(faces[i]);
                    // A shift moves within the face, never along it.
                    if (mount != null && mount.shift() != null
                            && IoShift.towards(Direction.from3DDataValue(i), mount.shift()) == IoShift.NONE) {
                        problems.add(row.getKey() + ": shift off the face " + entry);
                    }
                }
            }
            if (row.getKey().startsWith("#")) continue;
            var id = ResourceLocation.parse(row.getKey());
            if (!BuiltInRegistries.BLOCK.containsKey(id)) {
                problems.add("no block " + id);
                continue;
            }
            blocks++;
            Block block = BuiltInRegistries.BLOCK.get(id);
            var data = new IoMountData(states);
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                if (data.entry(state, Direction.UP) == null) {
                    problems.add("no entry for " + state);
                    break;
                }
            }
        }
        assertTrue(problems.isEmpty(), () -> String.join("\n", problems));
        assertTrue(blocks > 130, "blocks checked: " + blocks);
    }

    /** The engine's two pipes must not hold a side port away from its body: that leaves a gap seen from the front. */
    @Test
    void aPortOnAPortableEngineSideRestsOnTheBody() throws Exception {
        var values = json(DATA + "data_maps/block/io_mount.json").getAsJsonObject("values");
        var states = values.getAsJsonObject("simulated:red_portable_engine").getAsJsonObject("states");
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            var entry = states.entrySet().stream().filter(e -> e.getKey().contains("facing=" + facing.getName()))
                    .findFirst().orElseThrow().getValue().getAsString().split(" ");
            for (Direction side : new Direction[]{facing.getClockWise(), facing.getCounterClockWise()}) {
                assertEquals("3", entry[side.get3DDataValue()], facing + " " + side);
            }
        }
    }

    /** On a holder the port sits under the foot or beside it, on its lower half, never by the ball joint. */
    @Test
    void aPortOnATableHolderKeepsToTheFoot() throws Exception {
        var states = json(DATA + "data_maps/block/io_mount.json").getAsJsonObject("values")
                .getAsJsonObject(ID + ":table_holder").getAsJsonObject("states");
        assertEquals(6, states.size());
        for (Direction facing : Direction.values()) {
            String[] faces = states.get("facing=" + facing.getName()).getAsString().split(" ");
            for (Direction face : Direction.values()) {
                var mount = IoMounts.Mount.parse(faces[face.get3DDataValue()]);
                if (face == facing) {
                    assertEquals(null, mount, facing + " " + face);
                    continue;
                }
                assertEquals(0, mount.depth(), facing + " " + face);
                assertEquals(face == facing.getOpposite() ? null : facing.getOpposite(), mount.shift(), facing + " " + face);
            }
        }
    }

    @Test
    void bothBlocksAreMarkedExperimental() throws Exception {
        for (String language : new String[]{"en_us", "pt_br"}) {
            var names = json(ROOT + "lang/" + language + ".json");
            for (String name : new String[]{"io_port", "io_manager"}) {
                assertTrue(names.get("block." + ID + "." + name).getAsString().endsWith("(Experimental)"), language + " " + name);
            }
        }
    }

    @Test
    void theManagerIsAFullCube() throws Exception {
        var elements = elements(model(ID + ":block/io_manager"));
        assertEquals(1, elements.size());
        var cube = elements.get(0).getAsJsonObject();
        assertArrayEquals(new int[]{0, 0, 0}, ints(cube.getAsJsonArray("from")));
        assertArrayEquals(new int[]{16, 16, 16}, ints(cube.getAsJsonArray("to")));
        assertEquals(4, json(ROOT + "blockstates/io_manager.json").getAsJsonObject("variants").size());
    }

    @Test
    void lootRecipesTagsItemsAndStringsExist() throws Exception {
        var mineable = json("/data/minecraft/tags/block/mineable/pickaxe.json").getAsJsonArray("values").toString();
        var english = json(ROOT + "lang/en_us.json");
        var portuguese = json(ROOT + "lang/pt_br.json");
        for (String name : new String[]{"io_port", "io_manager"}) {
            json(DATA + "loot_table/blocks/" + name + ".json");
            json(DATA + "recipe/" + name + ".json");
            json(ROOT + "models/item/" + name + ".json");
            assertTrue(mineable.contains(ID + ":" + name), name);
            for (var language : List.of(english, portuguese)) {
                assertTrue(language.has("block." + ID + "." + name), name);
                assertTrue(language.has("block." + ID + "." + name + ".tooltip.summary"), name);
            }
        }
        for (var key : english.keySet()) {
            if (key.contains(".io.") || key.contains("io_port") || key.contains("io_manager")) {
                assertTrue(portuguese.has(key), "pt_br " + key);
            }
        }
    }
}
