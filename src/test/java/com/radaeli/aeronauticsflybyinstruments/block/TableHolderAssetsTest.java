package com.radaeli.aeronauticsflybyinstruments.block;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;

import static com.radaeli.aeronauticsflybyinstruments.sensor.SensorModelChecks.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Table Holder (v0.5.0-beta.6, ball joint since v0.6.0-beta.2): iron foot with data sockets, iron sleeve, brass ball,
 * iron socket collar and mounting flange under the table (blockbench/table-holder/README.md). The parts and socket
 * height are the asset contract; TableHolderBlock exposes them and builds its VoxelShape and CableSocketProvider from
 * them (TableHolderBlockTest); PanelTiltFrame pivots on the ball's centre and the foot's top.
 */
class TableHolderAssetsTest {
    private static final String NS = "aeronautics_fly_by_instruments";
    private static final String ROOT = "/assets/" + NS + "/";
    /** Model cubes {inPlaneMin, inPlaneMax, heightMin, heightMax} in pixels, facing UP, square in the face plane. */
    private static final Map<String, int[]> PARTS = Map.of(
            "foot", new int[]{0, 16, 0, 8}, "sleeve", new int[]{6, 10, 7, 12}, "ball", new int[]{5, 11, 10, 14},
            "collar", new int[]{4, 12, 12, 15}, "head", new int[]{2, 14, 15, 16});
    /** The telescopic rod: only in its part model, hidden inside the foot, sleeve and ball at rest. */
    private static final int[] ROD = {7, 9, 0, 12};
    /** Part models of the ball joint and their cubes (the table renderer draws them while the panel is tilted). */
    private static final Map<String, Set<String>> PART_MODELS = Map.of(
            "table_holder_foot", Set.of("foot"), "table_holder_sleeve", Set.of("sleeve"),
            "table_holder_rod", Set.of("rod"), "table_holder_ball", Set.of("ball"),
            "table_holder_head", Set.of("collar", "flange"));
    /** Side sockets sit this many pixels above the foot's base, centred in the face plane. */
    private static final int SOCKET_HEIGHT = TableHolderBlock.SOCKET_HEIGHT;
    /** Blockstate rotations, end-rod style (the wire nodes use the same). */
    private static final Map<Direction, int[]> ROTATIONS = Map.of(
            Direction.UP, new int[]{0, 0}, Direction.DOWN, new int[]{180, 0}, Direction.NORTH, new int[]{90, 0},
            Direction.SOUTH, new int[]{90, 180}, Direction.WEST, new int[]{90, 270}, Direction.EAST, new int[]{90, 90});
    /** Industrial iron, dark metal and brass ramps (guide §5): nothing else in the atlas. */
    private static final Set<Integer> PALETTE = Set.of(
            0x353438, 0x3F3E42, 0x4F4F4F, 0x595858, 0x676161, 0x757171,
            0x2B2B2B, 0x353535, 0x3B3B3C, 0x464647,
            0x592424, 0x724731, 0x9E6947, 0xBF8E55, 0xCEA05A, 0xE4B763, 0xF7CB6C, 0xFFEB8C);
    private static final int SOCKET_CORE = 0x2B2B2B;

    private static JsonObject json(String path) throws Exception {
        try (var input = TableHolderAssetsTest.class.getResourceAsStream(ROOT + path)) {
            assertNotNull(input, path);
            return JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static BufferedImage atlas() throws Exception {
        try (var input = TableHolderAssetsTest.class.getResourceAsStream(ROOT + "textures/block/table_holder.png")) {
            assertNotNull(input);
            return ImageIO.read(input);
        }
    }

    @Test
    void modelFollowsTheGuideAndMatchesTheShapeParts() throws Exception {
        assertGuideRules("table_holder");
        var model = model("table_holder");
        assertEquals(Set.of(NS + ":block/table_holder"), textureIds(model));
        var elements = model.getAsJsonArray("elements");
        assertEquals(PARTS.size(), elements.size(), "foot, sleeve, ball, collar and flange: five cubes, no rod");
        for (var entry : PARTS.entrySet()) {
            String name = entry.getKey().equals("head") ? "flange" : entry.getKey();
            assertCube(element(model, name), entry.getValue(), name);
        }
        assertEquals(16, PARTS.get("head")[3], "the flange meets the mounted table");
        assertTrue(PARTS.get("head")[0] > 0, "the flange steps in under the table's 4 px rim band");
        // The block's shape parts follow the visible cubes, stacked without gaps from the host face to y = 16.
        int[][] shape = TableHolderBlock.PARTS;
        assertArrayEquals(PARTS.get("foot"), shape[0]);
        assertArrayEquals(PARTS.get("head"), shape[shape.length - 1]);
        assertArrayEquals(PARTS.get("collar"), shape[3]);
        assertEquals(PARTS.get("ball")[0], shape[2][0]);
        assertEquals(PARTS.get("sleeve")[0], shape[1][0]);
        for (int i = 1; i < shape.length; i++) assertEquals(shape[i - 1][3], shape[i][2], "shape part " + i);
        // The tilt pivots where the model has them: the ball's centre and the foot's top.
        int[] ball = PARTS.get("ball");
        assertEquals((ball[2] + ball[3]) / 2.0, com.radaeli.aeronauticsflybyinstruments.panel.PanelTiltFrame.BALL * 16);
        assertEquals(PARTS.get("foot")[3], com.radaeli.aeronauticsflybyinstruments.panel.PanelTiltFrame.FOOT_TOP * 16);
        // The socket cup turns with the panel about the ball's centre: its rim sits at that centre and it is wider than
        // the ball, so it grips the ball at every tilt (a collar above the centre swung off it and left a gap).
        int[] cup = PARTS.get("collar");
        assertEquals(com.radaeli.aeronauticsflybyinstruments.panel.PanelTiltFrame.BALL * 16, cup[2]);
        assertTrue(cup[0] < ball[0] && cup[1] > ball[1] && cup[3] > ball[3], "the cup wraps the ball's top half");
    }

    private static void assertCube(com.google.gson.JsonObject cube, int[] p, String name) {
        assertArrayEquals(new double[]{p[0], p[2], p[0]}, vector(cube.getAsJsonArray("from")), name);
        assertArrayEquals(new double[]{p[1], p[3], p[1]}, vector(cube.getAsJsonArray("to")), name);
    }

    @Test
    void partModelsCutTheJointFromTheSameExport() throws Exception {
        for (var entry : PART_MODELS.entrySet()) {
            var model = json("models/block/" + entry.getKey() + ".json");
            var names = new java.util.HashSet<String>();
            for (var element : model.getAsJsonArray("elements")) names.add(element.getAsJsonObject().get("name").getAsString());
            assertEquals(entry.getValue(), names, entry.getKey());
            assertEquals(NS + ":block/table_holder", model.getAsJsonObject("textures").get("0").getAsString());
        }
        var rod = model("table_holder_rod");
        assertCube(element(rod, "rod"), ROD, "rod");
        // The rod's top is the ball's centre; its length is the rod's whole travel out of the sleeve.
        assertEquals(com.radaeli.aeronauticsflybyinstruments.panel.PanelTiltFrame.BALL * 16, ROD[3]);
        assertEquals(com.radaeli.aeronauticsflybyinstruments.panel.PanelTiltFrame.MAX_EXTENSION * 16, ROD[3] - ROD[2]);
    }

    @Test
    void atlasStaysInTheIronDarkMetalAndBrassRamps() throws Exception {
        var image = atlas();
        assertEquals(32, image.getWidth());
        for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++) {
            int argb = image.getRGB(x, y);
            assertEquals(0xFF, argb >>> 24, "opaque at " + x + "," + y);
            assertTrue(PALETTE.contains(argb & 0xFFFFFF), "palette at " + x + "," + y);
        }
    }

    @Test
    void socketCoresSitWhereTheWireConnectorSeats() throws Exception {
        var image = atlas();
        var foot = element(model("table_holder"), "foot").getAsJsonObject("faces");
        // Side faces: the 2x2 core is centred in the face width and SOCKET_HEIGHT above the base (v grows downwards).
        for (var side : new String[]{"north", "south", "east", "west"}) {
            var uv = foot.getAsJsonObject(side).getAsJsonArray("uv");
            int u0 = (int) (uv.get(0).getAsDouble() * 2), v0 = (int) (uv.get(1).getAsDouble() * 2);
            int top = PARTS.get("foot")[3] - SOCKET_HEIGHT; // texel row of the socket centre
            for (int du = 7; du <= 8; du++) for (int dv = top - 1; dv <= top; dv++) {
                assertEquals(SOCKET_CORE, image.getRGB(u0 + du, v0 + dv) & 0xFFFFFF, side + " socket core");
            }
        }
        // Bottom face (opposite to the table): core in the middle.
        var uv = foot.getAsJsonObject("down").getAsJsonArray("uv");
        int u0 = (int) (uv.get(0).getAsDouble() * 2), v0 = (int) (uv.get(1).getAsDouble() * 2);
        for (int du = 7; du <= 8; du++) for (int dv = 7; dv <= 8; dv++) {
            assertEquals(SOCKET_CORE, image.getRGB(u0 + du, v0 + dv) & 0xFFFFFF, "bottom socket core");
        }
        // The connector's 6x6 flange fits on the foot face around the side socket.
        assertTrue(SOCKET_HEIGHT - 3 >= PARTS.get("foot")[2] && SOCKET_HEIGHT + 3 <= PARTS.get("foot")[3]);
    }

    @Test
    void socketsLieOnTheRotatedFootInEveryFacing() {
        for (var facing : Direction.values()) {
            int[] r = ROTATIONS.get(facing);
            double[][] foot = rotatedBox(PARTS.get("foot"), r[0], r[1]);
            double[][] head = rotatedBox(PARTS.get("head"), r[0], r[1]);
            // The flange ends up on the facing side of the block, where the table sits.
            int axis = facing.getAxis().ordinal();
            assertEquals(facing.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 16 : 0,
                    facing.getAxisDirection() == Direction.AxisDirection.POSITIVE ? head[1][axis] : head[0][axis], 1e-9,
                    facing + ": flange toward the table");
            for (var face : Direction.values()) {
                if (face == facing) continue; // the table covers it
                double[] socket = socket(facing, face);
                int normal = face.getAxis().ordinal();
                double plane = face.getAxisDirection() == Direction.AxisDirection.POSITIVE ? foot[1][normal] : foot[0][normal];
                assertEquals(socket[normal], plane, 1e-9, facing + "/" + face + ": socket on the foot face, flush");
                for (int a = 0; a < 3; a++) {
                    if (a == normal) continue;
                    assertTrue(socket[a] - 3 >= foot[0][a] - 1e-9 && socket[a] + 3 <= foot[1][a] + 1e-9,
                            facing + "/" + face + ": the connector flange fits on the foot");
                }
            }
        }
    }

    /** README contract: face centre on the facing axis; elsewhere SOCKET_HEIGHT above the foot's base. Pixels. */
    static double[] socket(Direction facing, Direction face) {
        double[] p = {8 + 8 * face.getStepX(), 8 + 8 * face.getStepY(), 8 + 8 * face.getStepZ()};
        if (face.getAxis() == facing.getAxis()) return p;
        int axis = facing.getAxis().ordinal();
        p[axis] = facing.getAxisDirection() == Direction.AxisDirection.POSITIVE ? SOCKET_HEIGHT : 16 - SOCKET_HEIGHT;
        return p;
    }

    /** A facing-UP part turned like the blockstate does: x first, then y (see {@link #turn}). */
    private static double[][] rotatedBox(int[] part, int x, int y) {
        double[][] corners = {{part[0], part[2], part[0]}, {part[1], part[3], part[1]}};
        double[] min = {99, 99, 99}, max = {-99, -99, -99};
        for (int i = 0; i < 8; i++) {
            double[] p = {corners[i & 1][0], corners[(i >> 1) & 1][1], corners[(i >> 2) & 1][2]};
            p = turn(p, 0, x);
            p = turn(p, 1, y);
            for (int a = 0; a < 3; a++) { min[a] = Math.min(min[a], p[a]); max[a] = Math.max(max[a], p[a]); }
        }
        return new double[][]{min, max};
    }

    /** Blockstate rotation about the block centre: x = 90 takes UP to NORTH, then y = 90 takes NORTH to EAST. */
    private static double[] turn(double[] p, int axis, int degrees) {
        double r = Math.toRadians(-degrees), c = Math.rint(Math.cos(r)), s = Math.rint(Math.sin(r));
        double x = p[0] - 8, y = p[1] - 8, z = p[2] - 8;
        double[] q = axis == 0 ? new double[]{x, y * c - z * s, y * s + z * c} : new double[]{x * c + z * s, y, -x * s + z * c};
        return new double[]{q[0] + 8, q[1] + 8, q[2] + 8};
    }

    @Test
    void blockstateTurnsTheUpModelToEveryFacingAndTheItemUsesIt() throws Exception {
        var variants = json("blockstates/table_holder.json").getAsJsonObject("variants");
        assertEquals(12, variants.size());
        for (var facing : Direction.values()) {
            for (boolean tilted : new boolean[]{false, true}) {
                var variant = variants.getAsJsonObject("facing=" + facing.getSerializedName() + ",tilted=" + tilted);
                assertNotNull(variant, facing.getSerializedName());
                // A tilted panel's holder keeps only its foot: the table renderer draws the joint.
                assertEquals(NS + ":block/table_holder" + (tilted ? "_foot" : ""), variant.get("model").getAsString());
                int[] r = ROTATIONS.get(facing);
                assertEquals(r[0], variant.has("x") ? variant.get("x").getAsInt() : 0, facing + " x");
                assertEquals(r[1], variant.has("y") ? variant.get("y").getAsInt() : 0, facing + " y");
            }
        }
        // The rotation table itself: UP turned by each entry points to that facing.
        for (var facing : Direction.values()) {
            int[] r = ROTATIONS.get(facing);
            double[] tip = turn(turn(new double[]{8, 16, 8}, 0, r[0]), 1, r[1]);
            assertArrayEquals(new double[]{8 + 8 * facing.getStepX(), 8 + 8 * facing.getStepY(), 8 + 8 * facing.getStepZ()},
                    tip, 1e-9, facing.getSerializedName());
        }
        assertEquals(NS + ":block/table_holder", json("models/item/table_holder.json").get("parent").getAsString());
    }
}
