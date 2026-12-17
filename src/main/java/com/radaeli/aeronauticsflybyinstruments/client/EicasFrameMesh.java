package com.radaeli.aeronauticsflybyinstruments.client;

import java.util.ArrayList;
import java.util.List;

/**
 * The fused EICAS carcass of 2+ cells as a 9-slice of the {@code eicas_frame} atlas (32 x 32), face for face what
 * {@code blockbench/eicas-screen-tile/frame.mjs} builds for the review renders (docs/eicas-plan.md §11, guide §9).
 * Pure: the renderer turns the faces into quads.
 *
 * <p>Carcass of n cells per axis: the largest even size {@code <= 16n/3 - 0.5} (1 -> 4, 2 -> 10, 3 -> 14, 4 -> 20,
 * 5 -> 26, 6 -> 30), 2 high, centred on the cell rectangle; a 1-unit rim round the lens. Faces are in carcass-local
 * model units (0..cx, 0..2, 0..cz) with uv in atlas pixels; edges and lens are tiled in pieces of at most 8 units, so
 * every face keeps 1 texel per unit.
 */
final class EicasFrameMesh {
    static final int ATLAS = 32, TILE = 8, HEIGHT = 2;
    private static final int[] CARCASS = {0, 4, 10, 14, 20, 26, 30};
    /** Atlas regions (u, v): top ring 10 x 10 with the first lens tile, plain lens, bottom, lit and shaded sides. */
    static final int TOP_U = 0, TOP_V = 0, LENS_U = 10, LENS_V = 8, BOTTOM_U = 10, BOTTOM_V = 0,
            LIT_U = 0, LIT_V = 10, SHADE_U = 0, SHADE_V = 12;

    enum Side { UP, DOWN, NORTH, SOUTH, WEST, EAST }

    /** One flat face: box corners (from, to), uv rectangle in atlas pixels (u0 > u1 mirrors). */
    record Face(Side side, float x0, float y0, float z0, float x1, float y1, float z1, float u0, float v0, float u1,
                float v1) {}

    private EicasFrameMesh() {}

    /** Carcass size in units for {@code cells} on one axis (1..6). */
    static int carcass(int cells) {
        return CARCASS[Math.max(1, Math.min(6, cells))];
    }

    /** Gap between the cell span and the carcass on one side, model units. */
    static float inset(int cells) {
        return (16f * cells / 3 - carcass(cells)) / 2;
    }

    /** Lens rectangle {x0, z0, x1, z1} in carcass-local units: the whole top of the lone tile, inside the rim else. */
    static float[] lens(int cellsW, int cellsH) {
        if (cellsW == 1 && cellsH == 1) return new float[]{0, 0, 4, 4};
        return new float[]{1, 1, carcass(cellsW) - 1, carcass(cellsH) - 1};
    }

    static List<Face> faces(int cellsW, int cellsH) {
        int cx = carcass(cellsW), cz = carcass(cellsH);
        var out = new ArrayList<Face>();
        int y = HEIGHT;
        // Top: corners, edges, lens.
        up(out, 0, 0, 1, 1, TOP_U, TOP_V);
        up(out, cx - 1, 0, cx, 1, TOP_U + 9, TOP_V);
        up(out, 0, cz - 1, 1, cz, TOP_U, TOP_V + 9);
        up(out, cx - 1, cz - 1, cx, cz, TOP_U + 9, TOP_V + 9);
        for (int a = 1; a < cx - 1; a += TILE) {
            int b = Math.min(cx - 1, a + TILE);
            up(out, a, 0, b, 1, TOP_U + 1, TOP_V);
            up(out, a, cz - 1, b, cz, TOP_U + 1, TOP_V + 9);
        }
        for (int a = 1; a < cz - 1; a += TILE) {
            int b = Math.min(cz - 1, a + TILE);
            up(out, 0, a, 1, b, TOP_U, TOP_V + 1);
            up(out, cx - 1, a, cx, b, TOP_U + 9, TOP_V + 1);
        }
        for (int x0 = 1; x0 < cx - 1; x0 += TILE) {
            for (int z0 = 1; z0 < cz - 1; z0 += TILE) {
                int x1 = Math.min(cx - 1, x0 + TILE), z1 = Math.min(cz - 1, z0 + TILE);
                boolean first = x0 == 1 && z0 == 1;
                up(out, x0, z0, x1, z1, first ? TOP_U + 1 : LENS_U, first ? TOP_V + 1 : LENS_V);
            }
        }
        // Sides (the lit north and west sides are mirrored so the lit end stays north-west) and bottom.
        for (int a = 0; a < cx; a += TILE) {
            int b = Math.min(cx, a + TILE), n = b - a;
            out.add(new Face(Side.NORTH, a, 0, 0, b, y, 0, LIT_U + n, LIT_V, LIT_U, LIT_V + 2));
            out.add(new Face(Side.SOUTH, a, 0, cz, b, y, cz, SHADE_U, SHADE_V, SHADE_U + n, SHADE_V + 2));
        }
        for (int a = 0; a < cz; a += TILE) {
            int b = Math.min(cz, a + TILE), n = b - a;
            out.add(new Face(Side.WEST, 0, 0, a, 0, y, b, LIT_U, LIT_V, LIT_U + n, LIT_V + 2));
            out.add(new Face(Side.EAST, cx, 0, a, cx, y, b, SHADE_U + n, SHADE_V, SHADE_U, SHADE_V + 2));
        }
        for (int x0 = 0; x0 < cx; x0 += TILE) {
            for (int z0 = 0; z0 < cz; z0 += TILE) {
                int x1 = Math.min(cx, x0 + TILE), z1 = Math.min(cz, z0 + TILE);
                out.add(new Face(Side.DOWN, x0, 0, z0, x1, 0, z1, BOTTOM_U, BOTTOM_V, BOTTOM_U + x1 - x0,
                        BOTTOM_V + z1 - z0));
            }
        }
        return out;
    }

    private static void up(List<Face> out, int x0, int z0, int x1, int z1, int u, int v) {
        out.add(new Face(Side.UP, x0, HEIGHT, z0, x1, HEIGHT, z1, u, v, u + x1 - x0, v + z1 - z0));
    }

    /**
     * The four corners of a face, {x, y, z} each, in the order that matches uv (u0,v0) (u1,v0) (u1,v1) (u0,v1): the
     * winding of Minecraft's element faces (render-scene.mjs FACE), seen from outside.
     */
    /**
     * The four corners of a face, counter-clockwise seen from outside (vanilla's winding, so back-face culling keeps
     * the outside): texture top-left, bottom-left, bottom-right, top-right, matching {@link #uv}.
     */
    static float[][] corners(Face f) {
        float ax = f.x0(), ay = f.y0(), az = f.z0(), bx = f.x1(), by = f.y1(), bz = f.z1();
        return switch (f.side()) {
            case UP -> new float[][]{{ax, by, az}, {ax, by, bz}, {bx, by, bz}, {bx, by, az}};
            case DOWN -> new float[][]{{ax, ay, bz}, {ax, ay, az}, {bx, ay, az}, {bx, ay, bz}};
            case NORTH -> new float[][]{{bx, by, az}, {bx, ay, az}, {ax, ay, az}, {ax, by, az}};
            case SOUTH -> new float[][]{{ax, by, bz}, {ax, ay, bz}, {bx, ay, bz}, {bx, by, bz}};
            case WEST -> new float[][]{{ax, by, az}, {ax, ay, az}, {ax, ay, bz}, {ax, by, bz}};
            case EAST -> new float[][]{{bx, by, bz}, {bx, ay, bz}, {bx, ay, az}, {bx, by, az}};
        };
    }

    /** Atlas pixels of the corners of {@link #corners}, in the same order. */
    static float[][] uv(Face f) {
        return new float[][]{{f.u0(), f.v0()}, {f.u0(), f.v1()}, {f.u1(), f.v1()}, {f.u1(), f.v0()}};
    }

    /** Outward normal of a side. */
    static float[] normal(Side side) {
        return switch (side) {
            case UP -> new float[]{0, 1, 0};
            case DOWN -> new float[]{0, -1, 0};
            case NORTH -> new float[]{0, 0, -1};
            case SOUTH -> new float[]{0, 0, 1};
            case WEST -> new float[]{-1, 0, 0};
            case EAST -> new float[]{1, 0, 0};
        };
    }

    /** Minecraft's directional shade for block faces: top 1, bottom 0.5, north/south 0.8, east/west 0.6. */
    static float shade(Side side) {
        return switch (side) {
            case UP -> 1f;
            case DOWN -> 0.5f;
            case NORTH, SOUTH -> 0.8f;
            case WEST, EAST -> 0.6f;
        };
    }
}
