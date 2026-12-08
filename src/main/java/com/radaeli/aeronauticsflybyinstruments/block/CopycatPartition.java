package com.radaeli.aeronauticsflybyinstruments.block;

import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.List;

/**
 * Which material each part of a Copycat Modular Table shows, free of the world and of the renderer so it can be
 * tested (contract: {@code blockbench/copycat-modular-table/README.md}, "partição da face").
 *
 * <p>The front face is 16x16 texels, split into nine regions: the 12x12 centre is always {@link CopycatPart#TOP};
 * each 2 px edge strip is TOP when a table is joined past that edge and RIM otherwise; each 2x2 corner is TOP only
 * when both of its edges and the diagonal between them are joined. That reproduces the five states of
 * {@link TableConnections#tile}: the rim is 2 px wide, has no end caps, and the concave corner of an L is exactly
 * the 2x2 square of rim left where the two edges join and the diagonal does not. Sides facing a joined table are
 * dropped, the others and the bottom are RIM.</p>
 *
 * <p>Axes are the face's own {@code u} and {@code v} (texture axes; {@code du, dv} in -1..1 name the neighbour in that
 * direction). The same partition serves the model, which finds the world direction of {@code u} and {@code v} from the
 * quad, and interaction, which uses the panel columns and rows: the result is the same on both, since a region
 * depends only on which neighbours are joined, not on how the axes are named.</p>
 */
public final class CopycatPartition {
    /** Width of the rim strips and corners, in texels. */
    public static final int EDGE = 2;
    public static final int SIZE = 16;

    /** A rectangle of the front face in texels, {@code [u0,u1) x [v0,v1)}, and the material it shows. */
    public record Region(int u0, int v0, int u1, int v1, CopycatPart part) {
        public boolean contains(double u, double v) {
            return u >= u0 && u < u1 && v >= v0 && v < v1;
        }
    }

    /** Whether the table past an edge ({@code du, dv}: -1, 0 or 1 each) is joined to this one. */
    @FunctionalInterface
    public interface Joined {
        boolean at(int du, int dv);
    }

    private CopycatPartition() {}

    /** The nine regions of the front face, centre first, then the strips (-v, +v, -u, +u), then the corners. */
    public static List<Region> front(Joined joined) {
        boolean negU = joined.at(-1, 0), posU = joined.at(1, 0), negV = joined.at(0, -1), posV = joined.at(0, 1);
        int low = EDGE, high = SIZE - EDGE;
        var regions = new ArrayList<Region>(9);
        regions.add(new Region(low, low, high, high, CopycatPart.TOP));
        regions.add(new Region(low, 0, high, low, part(negV)));
        regions.add(new Region(low, high, high, SIZE, part(posV)));
        regions.add(new Region(0, low, low, high, part(negU)));
        regions.add(new Region(high, low, SIZE, high, part(posU)));
        regions.add(new Region(0, 0, low, low, part(negU && negV && joined.at(-1, -1))));
        regions.add(new Region(high, 0, SIZE, low, part(posU && negV && joined.at(1, -1))));
        regions.add(new Region(0, high, low, SIZE, part(negU && posV && joined.at(-1, 1))));
        regions.add(new Region(high, high, SIZE, SIZE, part(posU && posV && joined.at(1, 1))));
        return regions;
    }

    private static CopycatPart part(boolean top) {
        return top ? CopycatPart.TOP : CopycatPart.RIM;
    }

    /** The material at a texel position of the front face ({@code u, v} in 0-16; outside is clamped to the edge). */
    public static CopycatPart frontPart(Joined joined, double u, double v) {
        double cu = Math.max(0, Math.min(SIZE - 1e-6, u)), cv = Math.max(0, Math.min(SIZE - 1e-6, v));
        for (var region : front(joined)) {
            if (region.contains(cu, cv)) return region.part();
        }
        return CopycatPart.TOP;
    }

    /** Whether the front face is the plain one: no neighbour joined, so only the centre is TOP. */
    public static boolean isolated(Joined joined) {
        for (int du = -1; du <= 1; du++) for (int dv = -1; dv <= 1; dv++) {
            if ((du != 0 || dv != 0) && joined.at(du, dv)) return false;
        }
        return true;
    }

    /** A 4 px side is dropped where a table is joined to it; otherwise it is all RIM. */
    public static boolean sideShown(boolean joined) {
        return !joined;
    }

    /**
     * The part a click lands on, in the table's panel frame ({@code panelX}, {@code panelZ} in 0-1 along the panel's
     * columns and rows, see {@code PanelCoordinates}). Sides and the bottom are RIM; on the front, the partition
     * decides, so the 2 px rim is there only along edges that no table is joined to.
     *
     * @param mask the table's {@link TableConnections#mask joined neighbours}
     */
    public static CopycatPart zoneAt(Direction facing, Direction hitFace, double panelX, double panelZ, int mask) {
        if (hitFace != facing) return CopycatPart.RIM;
        return frontPart(panelJoined(facing, mask), panelX * SIZE, panelZ * SIZE);
    }

    /** The joined neighbours of a table on {@code facing} in its panel frame: {@code u} along the columns, {@code v} along the rows. */
    public static Joined panelJoined(Direction facing, int mask) {
        var column = com.radaeli.aeronauticsflybyinstruments.panel.TablePanel.columnAxis(facing);
        var row = com.radaeli.aeronauticsflybyinstruments.panel.TablePanel.rowAxis(facing);
        return (du, dv) -> TableConnections.joined(mask,
                column.getX() * du + row.getX() * dv, column.getY() * du + row.getY() * dv,
                column.getZ() * du + row.getZ() * dv);
    }
}
