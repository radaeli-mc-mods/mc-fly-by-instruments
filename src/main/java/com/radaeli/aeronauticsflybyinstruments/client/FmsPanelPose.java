package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.fms.FmsMountedPose;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelGrid;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.util.function.UnaryOperator;

/**
 * Client view of {@link FmsMountedPose}, through the contraption's interpolated pose. The lens
 * compass and the airship-relative bearing on the screen both read from here.
 */
record FmsPanelPose(Vec3 position, double heading, boolean fromReferenceUnit) {
    static FmsPanelPose of(ModularTableBlockEntity table, PanelGrid.Module module, float partialTick) {
        UnaryOperator<Vec3> toWorldPosition = UnaryOperator.identity(), toWorldNormal = UnaryOperator.identity();
        if (dev.ryanhcode.sable.Sable.HELPER.getContaining(table) instanceof dev.ryanhcode.sable.sublevel.SubLevel subLevel) {
            var pose = subLevel instanceof dev.ryanhcode.sable.sublevel.ClientSubLevel client
                    ? client.renderPose(partialTick) : subLevel.logicalPose();
            toWorldPosition = pose::transformPosition;
            toWorldNormal = pose::transformNormal;
        }
        return from(FmsMountedPose.of(table, module, toWorldPosition, toWorldNormal));
    }

    static FmsPanelPose resolve(Vec3 position, Vec3 nose, Vec3 screenUp, Vec3 screenNormal) {
        return from(FmsMountedPose.resolve(position, nose, screenUp, screenNormal));
    }

    private static FmsPanelPose from(FmsMountedPose pose) {
        return new FmsPanelPose(pose.position(), pose.heading(), pose.fromReferenceUnit());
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
