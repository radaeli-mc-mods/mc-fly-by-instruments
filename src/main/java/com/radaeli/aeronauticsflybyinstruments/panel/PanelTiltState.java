package com.radaeli.aeronauticsflybyinstruments.panel;

import com.radaeli.aeronauticsflybyinstruments.block.ModularTableBaseBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

/**
 * The tilt one table of a panel carries (every member carries the same): the set tilt, where the last change started
 * from and when, the panel fingerprint it was set for and the holders it hangs on. All of it is saved and sent to
 * clients, so every member plays the same animation from the level clock and the frame never needs a panel lookup.
 */
public final class PanelTiltState {
    private PanelTilt tilt = PanelTilt.ZERO;
    private double fromX, fromY;
    private long changedAt;
    private long signature;
    /** The holders carrying the panel, relative to this table (Sable assembly moves the whole panel). */
    private List<BlockPos> holders = List.of();
    /** The collision of the tilted slab, rebuilt on change; read from any thread. */
    private volatile VoxelShape collision;

    public PanelTilt tilt() { return tilt; }
    public long changedAt() { return changedAt; }
    public long signature() { return signature; }
    /** The holders, in level coordinates, for the table at {@code self}. */
    public List<BlockPos> holders(BlockPos self) {
        return holders.stream().map(offset -> offset.offset(self)).toList();
    }

    /** Whether the tilt or its animation leaves the rest pose at {@code now}. */
    public boolean moving(double now) {
        return !tilt.isZero() || now - changedAt < PanelTilt.ANIMATION_TICKS && (fromX != 0 || fromY != 0);
    }

    /** The disc vector shown at {@code now} (game ticks, partial allowed). */
    public double[] shown(double now) {
        double t = Math.clamp((now - changedAt) / PanelTilt.ANIMATION_TICKS, 0, 1);
        double eased = t * t * (3 - 2 * t);
        return new double[]{fromX + (tilt.x() - fromX) * eased, fromY + (tilt.y() - fromY) * eased};
    }

    public PanelTiltFrame frame(Direction facing, BlockPos self, double now) {
        double[] shown = shown(now);
        return new PanelTiltFrame(facing, holders(self), shown[0], shown[1]);
    }

    public PanelTiltFrame target(Direction facing, BlockPos self) {
        return new PanelTiltFrame(facing, holders(self), tilt.x(), tilt.y());
    }

    /** Starts a change to {@code target} at {@code now}, from wherever the panel is drawn then. */
    public void set(PanelTilt target, long now, long signature, List<BlockPos> holders, BlockPos self) {
        double[] shown = shown(now);
        fromX = shown[0];
        fromY = shown[1];
        tilt = target;
        changedAt = now;
        this.signature = signature;
        this.holders = holders.stream().map(holder -> holder.subtract(self)).toList();
        collision = null;
    }

    /** The collision of the tilted slab inside the table's own cell, built once per tilt. */
    public VoxelShape collision(Direction facing, BlockPos pos) {
        var cached = collision;
        if (cached == null) collision = cached = slabInCell(facing, pos, target(facing, pos));
        return cached;
    }

    /** Pieces of the slab (4 by 4 across the face), each as the box around its tilted corners, cut to the cell. */
    static VoxelShape slabInCell(Direction facing, BlockPos pos, PanelTiltFrame frame) {
        AABB slab = ModularTableBaseBlock.slabShape(facing).bounds();
        if (frame.isIdentity()) return ModularTableBaseBlock.slabShape(facing);
        int pieces = 4;
        VoxelShape shape = Shapes.empty();
        Vec3 origin = Vec3.atLowerCornerOf(pos);
        Direction.Axis normal = facing.getAxis();
        for (int a = 0; a < pieces; a++) {
            for (int b = 0; b < pieces; b++) {
                AABB piece = piece(slab, normal, a, b, pieces);
                AABB around = null;
                for (int corner = 0; corner < 8; corner++) {
                    Vec3 point = new Vec3((corner & 1) == 0 ? piece.minX : piece.maxX,
                            (corner & 2) == 0 ? piece.minY : piece.maxY, (corner & 4) == 0 ? piece.minZ : piece.maxZ);
                    Vec3 drawn = frame.apply(point.add(origin)).subtract(origin);
                    around = around == null ? new AABB(drawn, drawn) : around.minmax(new AABB(drawn, drawn));
                }
                double minX = Math.max(0, around.minX), minY = Math.max(0, around.minY), minZ = Math.max(0, around.minZ);
                double maxX = Math.min(1, around.maxX), maxY = Math.min(1, around.maxY), maxZ = Math.min(1, around.maxZ);
                if (maxX - minX > 1e-4 && maxY - minY > 1e-4 && maxZ - minZ > 1e-4) {
                    shape = Shapes.or(shape, Shapes.box(minX, minY, minZ, maxX, maxY, maxZ));
                }
            }
        }
        return shape.optimize();
    }

    private static AABB piece(AABB slab, Direction.Axis normal, int a, int b, int pieces) {
        double[] min = {slab.minX, slab.minY, slab.minZ}, max = {slab.maxX, slab.maxY, slab.maxZ};
        int first = normal == Direction.Axis.X ? 1 : 0, second = normal == Direction.Axis.Z ? 1 : 2;
        double firstSize = (max[first] - min[first]) / pieces, secondSize = (max[second] - min[second]) / pieces;
        min[first] += a * firstSize;
        max[first] = min[first] + firstSize;
        min[second] += b * secondSize;
        max[second] = min[second] + secondSize;
        return new AABB(min[0], min[1], min[2], max[0], max[1], max[2]);
    }

    public void save(CompoundTag tag) {
        if (tilt.isZero() && fromX == 0 && fromY == 0 && holders.isEmpty()) return;
        var entry = new CompoundTag();
        entry.putInt("X", tilt.x());
        entry.putInt("Y", tilt.y());
        entry.putDouble("FromX", fromX);
        entry.putDouble("FromY", fromY);
        entry.putLong("ChangedAt", changedAt);
        entry.putLong("Signature", signature);
        entry.putLongArray("Holders", holders.stream().mapToLong(BlockPos::asLong).toArray());
        tag.put("Tilt", entry);
    }

    public void load(CompoundTag tag) {
        collision = null;
        if (!tag.contains("Tilt", Tag.TAG_COMPOUND)) {
            tilt = PanelTilt.ZERO;
            fromX = fromY = 0;
            changedAt = signature = 0;
            holders = List.of();
            return;
        }
        var entry = tag.getCompound("Tilt");
        tilt = new PanelTilt(entry.getInt("X"), entry.getInt("Y"));
        fromX = entry.getDouble("FromX");
        fromY = entry.getDouble("FromY");
        changedAt = entry.getLong("ChangedAt");
        signature = entry.getLong("Signature");
        var list = new ArrayList<BlockPos>();
        for (long packed : entry.getLongArray("Holders")) list.add(BlockPos.of(packed));
        holders = List.copyOf(list);
    }
}
