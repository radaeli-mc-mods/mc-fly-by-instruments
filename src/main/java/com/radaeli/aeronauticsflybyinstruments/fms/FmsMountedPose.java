package com.radaeli.aeronauticsflybyinstruments.fms;

import com.radaeli.aeronauticsflybyinstruments.attitude.AttitudeMath;
import com.radaeli.aeronauticsflybyinstruments.block.ModularTableBaseBlock;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelGrid;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.util.OptionalDouble;
import java.util.function.UnaryOperator;

/**
 * Position and heading of a mounted FMS, and the compass math shared by the lens, the FMS screen
 * and the Display Link. The heading is the one of the nose set on a connected Attitude Reference
 * Unit; without one, of the FMS itself. All angles are clockwise from north.
 *
 * @param heading           radians clockwise from north
 * @param fromReferenceUnit whether the heading is the Reference Unit's nose
 */
public record FmsMountedPose(Vec3 position, double heading, boolean fromReferenceUnit) {
    /**
     * @param toWorldPosition moves a point of the table's level into the world (identity off a sublevel)
     * @param toWorldNormal   turns a direction of the table's level into the world
     */
    public static FmsMountedPose of(ModularTableBlockEntity table, PanelGrid.Module module,
                                    UnaryOperator<Vec3> toWorldPosition, UnaryOperator<Vec3> toWorldNormal) {
        var facing = table.getBlockState().getValue(ModularTableBaseBlock.FACING);
        var center = new Vec3((module.column() + module.width() / 2.0) / PanelGrid.SIZE, PanelCoordinates.SURFACE,
                (module.row() + module.height() / 2.0) / PanelGrid.SIZE);
        Vec3 local = PanelCoordinates.fromPanel(facing, center);
        // The top of the screen as mounted, turned with the module.
        Vec3 top = PanelCoordinates.turned(new Vec3(0, 0, -1), PanelCoordinates.moduleTurn(facing, module));
        Vec3 up = PanelCoordinates.fromPanel(facing, center.add(top)).subtract(local);
        Vec3 normal = PanelCoordinates.fromPanel(facing, center.add(0, 1, 0)).subtract(local);
        BlockPos pos = table.getBlockPos();
        Vec3 position = Vec3.atLowerCornerOf(pos).add(local);
        Vec3 nose = table.aircraftNose() == null ? null : Vec3.atLowerCornerOf(table.aircraftNose().getNormal());
        return resolve(toWorldPosition.apply(position), nose == null ? null : toWorldNormal.apply(nose),
                toWorldNormal.apply(up), toWorldNormal.apply(normal));
    }

    /**
     * As {@link #of} with the table's own sublevel pose (the logical one, as the FMS display source does), or the
     * level as it is for a table outside a sublevel. Server and client.
     */
    public static FmsMountedPose ofWorld(ModularTableBlockEntity table, PanelGrid.Module module) {
        var subLevel = FmsLocation.subLevel(table);
        UnaryOperator<Vec3> position = UnaryOperator.identity(), normal = UnaryOperator.identity();
        if (subLevel != null) {
            position = point -> subLevel.logicalPose().transformPosition(point);
            normal = direction -> subLevel.logicalPose().transformNormal(direction);
        }
        return of(table, module, position, normal);
    }

    /**
     * @param nose world direction of the Reference Unit's nose, or null without a unit; a vertical nose
     *             has no heading, so the FMS's own is used then too
     */
    public static FmsMountedPose resolve(Vec3 position, Vec3 nose, Vec3 screenUp, Vec3 screenNormal) {
        var aircraft = nose == null ? OptionalDouble.empty() : AttitudeMath.heading(nose);
        return aircraft.isPresent()
                ? new FmsMountedPose(position, Math.toRadians(aircraft.getAsDouble()), true)
                : new FmsMountedPose(position, heading(screenUp, screenNormal), false);
    }

    /**
     * Heading in radians, clockwise from north (Minecraft: north is -Z, east is +X).
     * @param screenUp     world direction of the top of the FMS screen
     * @param screenNormal world direction the screen faces
     * Uses the top of the screen when the panel lies flat; on a wall or a steep tilt the top of the
     * screen points up, so the heading is the way into the panel, where a pilot facing it looks.
     */
    public static double heading(Vec3 screenUp, Vec3 screenNormal) {
        double x = screenUp.x, z = screenUp.z;
        if (x * x + z * z < 0.25) {
            x = -screenNormal.x;
            z = -screenNormal.z;
        }
        return Math.atan2(x, -z);
    }

    /** Bearing in radians from one world point to another, clockwise from north. */
    public static double bearing(double fromX, double fromZ, double toX, double toZ) {
        return Math.atan2(toX - fromX, -(toZ - fromZ));
    }

    /** Turn from a heading to a bearing in whole degrees, -179..180, positive to the right. */
    public static int relativeDegrees(double bearing, double heading) {
        int degrees = (int) Math.floorMod(Math.round(Math.toDegrees(bearing - heading)), 360L);
        return degrees > 180 ? degrees - 360 : degrees;
    }
}
