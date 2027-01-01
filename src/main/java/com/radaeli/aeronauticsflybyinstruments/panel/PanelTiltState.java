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
 * The tilt one table of a panel carries (every member carries the same): the set tilt, when it was set, the panel
 * fingerprint it was set for and the holders it hangs on. All of it is saved and sent to clients, so the frame never
 * needs a panel lookup. Each client plays the turn itself (TiltMotion).
 */
public final class PanelTiltState {
    private PanelTilt tilt = PanelTilt.ZERO;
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

    /** The frame of the panel drawn at the disc vector {@code x}, {@code y}, on its way to the tilt. */
    public PanelTiltFrame frame(Direction facing, BlockPos self, double x, double y) {
        return new PanelTiltFrame(facing, holders(self), x, y);
    }

    public PanelTiltFrame target(Direction facing, BlockPos self) {
        return frame(facing, self, tilt.x(), tilt.y());
    }

    /** Sets the tilt to {@code target} at the server tick {@code now}. */
    public void set(PanelTilt target, long now, long signature, List<BlockPos> holders, BlockPos self) {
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
        if (tilt.isZero() && holders.isEmpty()) return;
        var entry = new CompoundTag();
        entry.putInt("X", tilt.x());
        entry.putInt("Y", tilt.y());
        entry.putLong("ChangedAt", changedAt);
        entry.putLong("Signature", signature);
        entry.putLongArray("Holders", holders.stream().mapToLong(BlockPos::asLong).toArray());
        tag.put("Tilt", entry);
    }

    public void load(CompoundTag tag) {
        collision = null;
        if (!tag.contains("Tilt", Tag.TAG_COMPOUND)) {
            tilt = PanelTilt.ZERO;
            changedAt = signature = 0;
            holders = List.of();
            return;
        }
        var entry = tag.getCompound("Tilt");
        tilt = new PanelTilt(entry.getInt("X"), entry.getInt("Y"));
        changedAt = entry.getLong("ChangedAt");
        signature = entry.getLong("Signature");
        var list = new ArrayList<BlockPos>();
        for (long packed : entry.getLongArray("Holders")) list.add(BlockPos.of(packed));
        holders = List.copyOf(list);
    }
}
