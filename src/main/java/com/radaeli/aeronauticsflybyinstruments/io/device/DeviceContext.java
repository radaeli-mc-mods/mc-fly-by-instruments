package com.radaeli.aeronauticsflybyinstruments.io.device;

import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsEndpoints;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * A device in the world: its block entity where it stands.
 *
 * @param module the id of the module of a table that is the device; null for a whole block
 */
public record DeviceContext(Level level, BlockPos pos, BlockState state, BlockEntity entity, @Nullable UUID module) {
    /** Null while the chunk is not loaded or the block has no block entity. Never loads a chunk. */
    @Nullable
    public static DeviceContext at(Level level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) return null;
        BlockEntity entity = level.getBlockEntity(pos);
        return entity == null || entity.isRemoved() ? null : new DeviceContext(level, pos, entity.getBlockState(), entity, null);
    }

    /** Null as above, and when the block there is no longer this device. */
    @Nullable
    public static DeviceContext of(Level level, Device device) {
        DeviceContext context = at(level, device.pos());
        if (context == null) return null;
        if (TableModules.is(device.type())) {
            return TableModules.find(context.entity(), device) == null ? null
                    : new DeviceContext(level, context.pos, context.state, context.entity, device.id());
        }
        return device.type().equals(AvionicsEndpoints.typeOf(context.entity())) ? context : null;
    }

    public long now() {
        return level.getGameTime();
    }
}
