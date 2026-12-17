package com.radaeli.aeronauticsflybyinstruments.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The fused EICAS carcass (docs/eicas-plan.md §11): sizes, centring and 1 texel per unit on every face. */
class EicasFrameMeshTest {
    @Test
    void carcassIsTheLargestEvenSizeWithAGap() {
        int[] expected = {0, 4, 10, 14, 20, 26, 30};
        for (int n = 1; n <= 6; n++) {
            assertEquals(expected[n], EicasFrameMesh.carcass(n));
            assertEquals(0, EicasFrameMesh.carcass(n) % 2, "even, so it centres on whole units");
            float gap = EicasFrameMesh.inset(n);
            assertTrue(gap >= 1 / 3f - 1e-4 && gap <= 1 + 1e-4, "gap " + gap + " for " + n);
        }
    }

    @Test
    void everyFaceKeepsOneTexelPerUnitInsideTheAtlas() {
        for (int w = 1; w <= 6; w++) {
            for (int h = 1; h <= 6; h++) {
                if (w == 1 && h == 1) continue;
                int cx = EicasFrameMesh.carcass(w), cz = EicasFrameMesh.carcass(h);
                float top = 0;
                for (var f : EicasFrameMesh.faces(w, h)) {
                    float sx = f.x1() - f.x0(), sy = f.y1() - f.y0(), sz = f.z1() - f.z0();
                    float du = Math.abs(f.u1() - f.u0()), dv = Math.abs(f.v1() - f.v0());
                    switch (f.side()) {
                        case UP, DOWN -> { assertEquals(sx, du, 1e-6); assertEquals(sz, dv, 1e-6); }
                        case NORTH, SOUTH -> { assertEquals(sx, du, 1e-6); assertEquals(sy, dv, 1e-6); }
                        case WEST, EAST -> { assertEquals(sz, du, 1e-6); assertEquals(sy, dv, 1e-6); }
                    }
                    assertTrue(du <= EicasFrameMesh.TILE && dv <= EicasFrameMesh.TILE + 2, "tiled");
                    for (float u : new float[]{f.u0(), f.u1()}) assertTrue(u >= 0 && u <= EicasFrameMesh.ATLAS);
                    for (float v : new float[]{f.v0(), f.v1()}) assertTrue(v >= 0 && v <= EicasFrameMesh.ATLAS);
                    assertTrue(f.x0() >= 0 && f.x1() <= cx && f.z0() >= 0 && f.z1() <= cz && f.y1() <= 2);
                    if (f.side() == EicasFrameMesh.Side.UP) top += sx * sz;
                }
                assertEquals(cx * cz, top, 1e-3, "the top is covered once (" + w + "x" + h + ")");
            }
        }
    }

    /** Back-face culling keeps a quad whose corners turn counter-clockwise seen from its outward normal. */
    @Test
    void everyFaceFacesOutward() {
        for (int w = 1; w <= 6; w++) {
            for (int h = 1; h <= 6; h++) {
                if (w == 1 && h == 1) continue;
                for (var face : EicasFrameMesh.faces(w, h)) {
                    float[][] c = EicasFrameMesh.corners(face);
                    float[] a = {c[1][0] - c[0][0], c[1][1] - c[0][1], c[1][2] - c[0][2]};
                    float[] b = {c[2][0] - c[0][0], c[2][1] - c[0][1], c[2][2] - c[0][2]};
                    float[] cross = {a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
                    float[] n = EicasFrameMesh.normal(face.side());
                    float dot = cross[0] * n[0] + cross[1] * n[1] + cross[2] * n[2];
                    assertTrue(dot > 0, w + "x" + h + " " + face + " winds inward");
                }
            }
        }
    }

    @Test
    void lensSitsInsideTheRim() {
        assertArrayEquals(new float[]{0, 0, 4, 4}, EicasFrameMesh.lens(1, 1));
        assertArrayEquals(new float[]{1, 1, 13, 9}, EicasFrameMesh.lens(3, 2));
    }
}
