package com.radaeli.aeronauticsflybyinstruments.panel;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.util.List;

/**
 * Where a tilted panel is drawn: one rigid motion of every table of the panel and of the heads of its Table Holders.
 * The panel turns about the centre of the holders' balls (axis in the panel plane, angle the tilt's length), then
 * lifts along its rest normal just enough that no holder's ball sinks below its rest height. Each holder's ball
 * follows the panel; its telescopic rod reaches from the foot to the ball and limits the motion (extension and lean).
 *
 * <p>Holder geometry, authored facing UP in pixels: the foot's top centre at height 8, the ball's centre at 12.</p>
 */
public final class PanelTiltFrame {
    /** Pixels above the holder's base: the foot's top (the rod's pivot) and the ball's centre at rest. */
    public static final double FOOT_TOP = 8 / 16.0, BALL = 12 / 16.0;
    /** How far the rod telescopes out past its rest length, in blocks, and how far it may lean, in degrees. */
    public static final double MAX_EXTENSION = 12 / 16.0, MAX_LEAN = 30;

    public static final PanelTiltFrame IDENTITY = new PanelTiltFrame(Direction.UP, List.of(), 0, 0);

    private final Direction facing;
    private final List<BlockPos> holders;
    private final Quaterniond rotation;
    private final Vec3 pivot, lift;
    private final double angle;

    /**
     * @param facing  the panel's face
     * @param holders the holders carrying the panel (all with the panel's facing); empty turns about the origin
     * @param x       tilt to the right of someone facing the panel, degrees
     * @param y       tilt upwards for that viewer (north on floor and ceiling panels), degrees
     */
    public PanelTiltFrame(Direction facing, List<BlockPos> holders, double x, double y) {
        this.facing = facing;
        this.holders = List.copyOf(holders);
        this.angle = Math.hypot(x, y);
        Vec3 normal = normal(facing);
        if (angle < 1e-6) {
            rotation = new Quaterniond();
        } else {
            Vec3 lean = right(facing).scale(x).add(up(facing).scale(y)).normalize();
            Vec3 axis = normal.cross(lean).normalize();
            rotation = new Quaterniond().fromAxisAngleRad(axis.x, axis.y, axis.z, Math.toRadians(angle));
        }
        Vec3 centre = Vec3.ZERO;
        for (BlockPos holder : this.holders) centre = centre.add(ballRest(holder));
        pivot = this.holders.isEmpty() ? Vec3.ZERO : centre.scale(1.0 / this.holders.size());
        double rise = 0;
        for (BlockPos holder : this.holders) {
            Vec3 ball = ballRest(holder);
            rise = Math.max(rise, -turn(ball).subtract(ball).dot(normal));
        }
        lift = normal.scale(rise);
    }

    public Direction facing() { return facing; }
    public List<BlockPos> holders() { return holders; }
    public double angle() { return angle; }
    public boolean isIdentity() { return angle < 1e-6; }
    public Quaterniond rotation() { return new Quaterniond(rotation); }

    public static Vec3 normal(Direction facing) {
        return new Vec3(facing.getStepX(), facing.getStepY(), facing.getStepZ());
    }

    /** Up for someone facing the panel: the sky on a wall, north on a floor or ceiling panel (the disc's up). */
    public static Vec3 up(Direction facing) {
        return facing.getAxis().isHorizontal() ? new Vec3(0, 1, 0) : new Vec3(0, 0, -1);
    }

    /** Right for someone facing the panel (the disc's right): up × normal. */
    public static Vec3 right(Direction facing) {
        return up(facing).cross(normal(facing));
    }

    /** The point {@code height} blocks above the base of the holder at {@code holder}, on its axis. */
    private Vec3 onAxis(BlockPos holder, double height) {
        return Vec3.atCenterOf(holder).add(normal(facing).scale(height - 0.5));
    }

    public Vec3 ballRest(BlockPos holder) { return onAxis(holder, BALL); }

    public Vec3 footTop(BlockPos holder) { return onAxis(holder, FOOT_TOP); }

    private Vec3 turn(Vec3 point) {
        var turned = rotation.transform(new Vector3d(point.x - pivot.x, point.y - pivot.y, point.z - pivot.z));
        return new Vec3(turned.x + pivot.x, turned.y + pivot.y, turned.z + pivot.z);
    }

    /** A level point of the resting panel to where it is drawn. */
    public Vec3 apply(Vec3 point) {
        return turn(point).add(lift);
    }

    /** A direction of the resting panel to the drawn panel's. */
    public Vec3 applyDirection(Vec3 direction) {
        var turned = rotation.transform(new Vector3d(direction.x, direction.y, direction.z));
        return new Vec3(turned.x, turned.y, turned.z);
    }

    /** A drawn point back to the resting panel (the inverse of {@link #apply}). */
    public Vec3 inverse(Vec3 point) {
        Vec3 shifted = point.subtract(lift).subtract(pivot);
        var turned = rotation.transformInverse(new Vector3d(shifted.x, shifted.y, shifted.z));
        return new Vec3(turned.x + pivot.x, turned.y + pivot.y, turned.z + pivot.z);
    }

    /** Where the ball of {@code holder} is drawn. */
    public Vec3 ball(BlockPos holder) { return apply(ballRest(holder)); }

    /** The rod of {@code holder}: from the foot's top to the ball. */
    public Vec3 rod(BlockPos holder) { return ball(holder).subtract(footTop(holder)); }

    /** Blocks the rod of {@code holder} reaches past its rest length (negative: pushed into the foot). */
    public double extension(BlockPos holder) { return rod(holder).length() - (BALL - FOOT_TOP); }

    /** Degrees between the rod of {@code holder} and the holder's axis. */
    public double lean(BlockPos holder) {
        Vec3 rod = rod(holder);
        double length = rod.length();
        if (length < 1e-9) return 0;
        return Math.toDegrees(Math.acos(Math.clamp(rod.dot(normal(facing)) / length, -1, 1)));
    }

    /** Whether every rod stays within its travel and lean. */
    public boolean rodsFit() {
        for (BlockPos holder : holders) {
            double extension = extension(holder);
            if (extension < -1e-6 || extension > MAX_EXTENSION + 1e-6 || lean(holder) > MAX_LEAN + 1e-6) return false;
        }
        return true;
    }

    /**
     * The motion for drawing in the frame of the block at {@code origin} (a block renderer's pose): rotation, then a
     * translation computed in doubles so that far coordinates keep their precision.
     */
    public Matrix4f local(BlockPos origin) {
        Vec3 base = Vec3.atLowerCornerOf(origin);
        Vec3 offset = apply(base).subtract(base);
        var matrix = new Matrix4f().translation((float) offset.x, (float) offset.y, (float) offset.z);
        matrix.rotate(new org.joml.Quaternionf((float) rotation.x, (float) rotation.y, (float) rotation.z,
                (float) rotation.w));
        return matrix;
    }
}
