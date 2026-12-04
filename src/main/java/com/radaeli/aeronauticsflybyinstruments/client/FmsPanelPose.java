package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.attitude.AttitudeMath;
import com.radaeli.aeronauticsflybyinstruments.block.ModularTableBaseBlock;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelCoordinates;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelGrid;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.util.OptionalDouble;

/**
 * World position and heading of a mounted FMS, through the contraption's interpolated pose. The lens
 * compass and the airship-relative bearing on the screen both read from here. The heading is the one of
 * the nose set on a connected Attitude Reference Unit; without one, of the FMS itself.
 *
 * @param heading           radians clockwise from north
 * @param fromReferenceUnit whether the heading is the Reference Unit's nose
 */
record FmsPanelPose(Vec3 position, double heading, boolean fromReferenceUnit) {
    static FmsPanelPose of(ModularTableBlockEntity table, PanelGrid.Module module, float partialTick) {
        var facing = table.getBlockState().getValue(ModularTableBaseBlock.FACING);
        var center = new Vec3((module.column() + module.width() / 2.0) / PanelGrid.SIZE, PanelCoordinates.SURFACE,
                (module.row() + module.height() / 2.0) / PanelGrid.SIZE);
        Vec3 local = PanelCoordinates.fromPanel(facing, center);
        // The top of the screen as mounted, turned with the module.
        Vec3 top = PanelCoordinates.turned(new Vec3(0, 0, -1), PanelCoordinates.moduleTurn(facing, module));
        Vec3 up = PanelCoordinates.fromPanel(facing, center.add(top)).subtract(local);
        Vec3 normal = PanelCoordinates.fromPanel(facing, center.add(0, 1, 0)).subtract(local);
        Vec3 position = Vec3.atLowerCornerOf(table.getBlockPos()).add(local);
        Vec3 nose = table.aircraftNose() == null ? null : Vec3.atLowerCornerOf(table.aircraftNose().getNormal());
        if (dev.ryanhcode.sable.Sable.HELPER.getContaining(table) instanceof dev.ryanhcode.sable.sublevel.SubLevel subLevel) {
            var pose = subLevel instanceof dev.ryanhcode.sable.sublevel.ClientSubLevel client
                    ? client.renderPose(partialTick) : subLevel.logicalPose();
            up = pose.transformNormal(up);
            normal = pose.transformNormal(normal);
            position = pose.transformPosition(position);
            if (nose != null) nose = pose.transformNormal(nose);
        }
        return resolve(position, nose, up, normal);
    }

    /**
     * @param nose world direction of the Reference Unit's nose, or null without a unit; a vertical nose
     *             has no heading, so the FMS's own is used then too
     */
    static FmsPanelPose resolve(Vec3 position, Vec3 nose, Vec3 screenUp, Vec3 screenNormal) {
        var aircraft = nose == null ? OptionalDouble.empty() : AttitudeMath.heading(nose);
        return aircraft.isPresent()
                ? new FmsPanelPose(position, Math.toRadians(aircraft.getAsDouble()), true)
                : new FmsPanelPose(position, FmsCompass.heading(screenUp, screenNormal), false);
    }

    /** Pose of the FMS at a table cell in the client level, or null when it is not loaded there. */
    static FmsPanelPose inWorld(BlockPos position, int column, int row) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null
                || !(minecraft.level.getBlockEntity(position) instanceof ModularTableBlockEntity table)) return null;
        var module = table.grid().at(column, row).filter(found -> found.type().equals("fms")).orElse(null);
        return module == null ? null : of(table, module, minecraft.getTimer().getGameTimeDeltaPartialTick(false));
    }
}
