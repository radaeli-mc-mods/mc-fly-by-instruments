package com.radaeli.aeronauticsflybyinstruments.client;

import org.jetbrains.annotations.Nullable;

/**
 * The geometry of re-texturing a quad of the Copycat Modular Table from a material's quad, on plain arrays so it can
 * be tested without a renderer. A material's quad covers its whole face (a full cube); the table's quad is a slice of
 * the same plane, so the material's texel under a point of the table is found by the point's position in the plane:
 * "the same relative UV" of the README, whatever the material's UV rotation.
 */
final class CopycatQuadMath {
    private CopycatQuadMath() {}

    /** The two axes (0 = x, 1 = y, 2 = z) that span a plane whose normal is along {@code axis}. */
    static int[] plane(int axis) {
        return switch (axis) {
            case 0 -> new int[]{1, 2};
            case 1 -> new int[]{0, 2};
            default -> new int[]{0, 1};
        };
    }

    /** A position without the component along the plane's normal. */
    static float[] project(float[] position, int axis) {
        int[] spans = plane(axis);
        return new float[]{position[spans[0]], position[spans[1]]};
    }

    /** Affine map from positions in a plane to the UV a quad has there. */
    record UvMap(float x0, float y0, float u0, float v0, float duA, float dvA, float duB, float dvB,
                 float ax, float ay, float bx, float by, float det) {
        /** UV at the plane position {@code (x, y)}. */
        float[] at(float x, float y) {
            float dx = x - x0, dy = y - y0;
            // Solve dx,dy = a * A + b * B.
            float a = (dx * by - dy * bx) / det;
            float b = (ax * dy - ay * dx) / det;
            return new float[]{u0 + a * duA + b * duB, v0 + a * dvA + b * dvB};
        }
    }

    /**
     * The map of a quad given its four vertices' plane positions and UVs, in order around the quad (the first vertex's
     * edges to its two neighbours are the axes). Null when the quad is degenerate.
     */
    @Nullable
    static UvMap uvMap(float[][] planar, float[][] uv) {
        float ax = planar[1][0] - planar[0][0], ay = planar[1][1] - planar[0][1];
        float bx = planar[3][0] - planar[0][0], by = planar[3][1] - planar[0][1];
        float det = ax * by - ay * bx;
        if (Math.abs(det) < 1e-9f) return null;
        return new UvMap(planar[0][0], planar[0][1], uv[0][0], uv[0][1],
                uv[1][0] - uv[0][0], uv[1][1] - uv[0][1], uv[3][0] - uv[0][0], uv[3][1] - uv[0][1],
                ax, ay, bx, by, det);
    }

    /**
     * Point of a quad at fractions {@code (s, t)} of its UV axes: {@code corner[s][t]} are the positions at the four
     * corners of UV space.
     */
    static float[] bilinear(float[][][] corner, float s, float t) {
        float[] result = new float[3];
        for (int axis = 0; axis < 3; axis++) {
            float top = corner[0][0][axis] + (corner[1][0][axis] - corner[0][0][axis]) * s;
            float bottom = corner[0][1][axis] + (corner[1][1][axis] - corner[0][1][axis]) * s;
            result[axis] = top + (bottom - top) * t;
        }
        return result;
    }
}
