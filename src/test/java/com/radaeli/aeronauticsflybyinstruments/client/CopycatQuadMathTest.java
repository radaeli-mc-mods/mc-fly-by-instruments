package com.radaeli.aeronauticsflybyinstruments.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The plane geometry of re-texturing a table quad from a material's quad. */
class CopycatQuadMathTest {
    private static void assertUv(float u, float v, float[] actual) {
        assertEquals(u, actual[0], 1e-5f, "u");
        assertEquals(v, actual[1], 1e-5f, "v");
    }

    @Test
    void theNormalAxisDropsOutOfAPosition() {
        assertArrayEquals(new float[]{2, 3}, CopycatQuadMath.project(new float[]{1, 2, 3}, 0));
        assertArrayEquals(new float[]{1, 3}, CopycatQuadMath.project(new float[]{1, 2, 3}, 1));
        assertArrayEquals(new float[]{1, 2}, CopycatQuadMath.project(new float[]{1, 2, 3}, 2));
    }

    /** A full-face material quad on the up face: x along u, z along v, UVs 0..16 in an atlas offset by (100, 200). */
    @Test
    void aStandardFaceMapsPositionToTheSameRelativeTexel() {
        float[][] planar = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};
        float[][] uv = {{100, 200}, {116, 200}, {116, 216}, {100, 216}};
        var map = CopycatQuadMath.uvMap(planar, uv);
        assertNotNull(map);
        assertUv(100, 200, map.at(0, 0));
        assertUv(116, 216, map.at(1, 1));
        // The 12x12 centre of the table samples texels 2..14 of the material.
        assertUv(102, 202, map.at(2 / 16f, 2 / 16f));
        assertUv(114, 214, map.at(14 / 16f, 14 / 16f));
        assertUv(108, 208, map.at(.5f, .5f));
    }

    @Test
    void aSideSliceSamplesTheBottomFourTexelsOfAFullFace() {
        // North face of a full cube: x along u, y down the v axis (v grows downward on the texture, y up in the world).
        float[][] planar = {{0, 1}, {1, 1}, {1, 0}, {0, 0}}; // (x, y): top-left, top-right, bottom-right, bottom-left
        float[][] uv = {{0, 0}, {16, 0}, {16, 16}, {0, 16}};
        var map = CopycatQuadMath.uvMap(planar, uv);
        assertNotNull(map);
        // The table's side spans y 0..4/16: texture rows 12..16, the UV the static model's side face uses.
        assertUv(0, 16, map.at(0, 0));
        assertUv(0, 12, map.at(0, 4 / 16f));
        assertUv(16, 12, map.at(1, 4 / 16f));
    }

    @Test
    void aRotatedUvStillFollowsThePositions() {
        // The face's texture is turned a quarter: u runs along the plane's second axis.
        float[][] planar = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};
        float[][] uv = {{0, 16}, {0, 0}, {16, 0}, {16, 16}};
        var map = CopycatQuadMath.uvMap(planar, uv);
        assertNotNull(map);
        assertUv(0, 16, map.at(0, 0));
        assertUv(0, 0, map.at(1, 0));
        assertUv(8, 8, map.at(.5f, .5f));
        assertUv(2, 2, map.at(14 / 16f, 2 / 16f));
    }

    @Test
    void aDegenerateQuadHasNoMap() {
        assertNull(CopycatQuadMath.uvMap(new float[][]{{0, 0}, {1, 1}, {2, 2}, {0, 0}}, new float[4][2]));
    }

    @Test
    void bilinearFindsPointsOfTheQuad() {
        // A face with u along +x and v along +z at y = 4/16.
        float[][][] corner = new float[2][2][];
        corner[0][0] = new float[]{0, .25f, 0};
        corner[1][0] = new float[]{1, .25f, 0};
        corner[0][1] = new float[]{0, .25f, 1};
        corner[1][1] = new float[]{1, .25f, 1};
        assertArrayEquals(new float[]{.125f, .25f, .875f}, CopycatQuadMath.bilinear(corner, 2 / 16f, 14 / 16f), 1e-6f);
        assertArrayEquals(corner[1][1], CopycatQuadMath.bilinear(corner, 1, 1), 1e-6f);
    }
}
