package com.radaeli.aeronauticsflybyinstruments.sensor.terrain;

/**
 * A square of terrain around a point, in world-aligned cells (X east, Z south), each holding the highest surface found
 * in it. The cells snap to multiples of their size in world coordinates, so the same terrain falls in the same cell as
 * the aircraft moves and the picture does not shimmer between samples; the display only moves and turns it.
 *
 * <p>Each cell takes the maximum of up to {@link #MAX_SAMPLE_SPACING}-block sub-samples, so a narrow peak does not
 * vanish between two samples. {@code maxReads} bounds the work: past it the sub-samples thin out, down to one per
 * cell. A cell with no loaded column is {@link TerrainColumns#UNKNOWN}; one with some is the highest of those.
 */
public final class TerrainGrid {
    /** Widest gap between two sub-samples of a cell, in blocks, while the read budget allows. */
    public static final int MAX_SAMPLE_SPACING = 2;

    private final int originX, originZ, cellSize, size, reads;
    private final int[] surfaces;

    private TerrainGrid(int originX, int originZ, int cellSize, int size, int reads, int[] surfaces) {
        this.originX = originX;
        this.originZ = originZ;
        this.cellSize = cellSize;
        this.size = size;
        this.reads = reads;
        this.surfaces = surfaces;
    }

    /**
     * Samples the terrain within {@code range} blocks of ({@code centerX}, {@code centerZ}) in about {@code cells}
     * cells per side (one more, so the snapped square still covers the whole range).
     */
    public static TerrainGrid sample(TerrainColumns columns, double centerX, double centerZ, int range, int cells,
                                     int maxReads) {
        if (range < 1 || cells < 1 || maxReads < 1) throw new IllegalArgumentException("Invalid terrain grid");
        int cellSize = Math.max(1, (int) Math.ceil(2.0 * range / cells));
        int size = cells + 1;
        int originX = Math.floorDiv((int) Math.floor(centerX) - range, cellSize) * cellSize;
        int originZ = Math.floorDiv((int) Math.floor(centerZ) - range, cellSize) * cellSize;
        int perAxis = (cellSize + MAX_SAMPLE_SPACING - 1) / MAX_SAMPLE_SPACING;
        while (perAxis > 1 && (long) size * size * perAxis * perAxis > maxReads) perAxis--;

        int[] surfaces = new int[size * size];
        int reads = 0;
        for (int j = 0; j < size; j++) {
            int cellZ = originZ + j * cellSize;
            for (int i = 0; i < size; i++) {
                int cellX = originX + i * cellSize;
                int highest = TerrainColumns.UNKNOWN;
                for (int b = 0; b < perAxis; b++) {
                    int z = cellZ + (int) ((b + 0.5) * cellSize / perAxis);
                    for (int a = 0; a < perAxis; a++) {
                        int x = cellX + (int) ((a + 0.5) * cellSize / perAxis);
                        int surface = columns.surfaceAt(x, z);
                        reads++;
                        if (surface != TerrainColumns.UNKNOWN && surface > highest) highest = surface;
                    }
                }
                surfaces[j * size + i] = highest;
            }
        }
        return new TerrainGrid(originX, originZ, cellSize, size, reads, surfaces);
    }

    /** World X of the west edge of the first column of cells. */
    public int originX() { return originX; }
    /** World Z of the north edge of the first row of cells. */
    public int originZ() { return originZ; }
    /** Side of one cell, in blocks. */
    public int cellSize() { return cellSize; }
    /** Cells per side. */
    public int size() { return size; }
    /** Columns read to build this grid. */
    public int reads() { return reads; }

    /** Highest surface in cell {@code i} (along X), {@code j} (along Z), or {@link TerrainColumns#UNKNOWN}. */
    public int surface(int i, int j) {
        return surfaces[j * size + i];
    }

    public TerrainClearance clearance(int i, int j, double referenceY) {
        return TerrainClearance.of(referenceY, surface(i, j));
    }
}
