package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.sensor.terrain.LevelTerrainColumns;
import com.radaeli.aeronauticsflybyinstruments.sensor.terrain.TerrainGrid;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The terrain map of one Navigation Display, computed on the client from the client's own copy of the heightmap: the
 * server sends nothing but whether the map may draw, so it costs no tick time and no bandwidth. The grid is sampled
 * a few times a second around where the aircraft is; the aircraft's position is read every frame from the table's
 * interpolated pose, so the map moves smoothly between samples. Only loaded chunks are read, never requested.
 */
final class NavTerrainClient {
    /** Time between two samples of the grid. */
    static final long RESAMPLE_NANOS = 250_000_000L;
    /** Cells per side: the Advanced Terrain Scanner gives the fine map, the simple one a coarse one. */
    static final int ADVANCED_CELLS = 48, BASIC_CELLS = 24;
    /** Most heightmap columns one sample reads. */
    static final int MAX_READS = 24_000;
    /** Blink period of the alert frame. */
    static final long FLASH_NANOS = 300_000_000L;

    private TerrainGrid grid;
    private long sampledAt;
    private int range;
    private boolean advanced;

    /** The map to draw now for the table at {@code table}, or null when it is not loaded on this client. */
    NavTerrainView view(BlockPos table, int range, boolean advanced, boolean alert, long now) {
        var minecraft = Minecraft.getInstance();
        Level level = minecraft.level;
        if (level == null) return null;
        Vec3 aircraft = aircraft(level, table, minecraft.getTimer().getGameTimeDeltaPartialTick(false));
        if (aircraft == null) return null;
        if (grid == null || now - sampledAt >= RESAMPLE_NANOS || this.range != range || this.advanced != advanced) {
            // A little past the range, so the edge of the map stays filled while the aircraft flies between samples.
            int reach = (int) Math.ceil(range * 1.1) + 8;
            grid = TerrainGrid.sample(new LevelTerrainColumns(level), aircraft.x, aircraft.z, reach,
                    advanced ? ADVANCED_CELLS : BASIC_CELLS, MAX_READS);
            sampledAt = now;
            this.range = range;
            this.advanced = advanced;
        }
        return new NavTerrainView(grid, aircraft.x, aircraft.z, aircraft.y, alert, now / FLASH_NANOS % 2 == 0);
    }

    void forget() {
        grid = null;
    }

    /** The table's centre in the world this frame, through its sublevel's interpolated pose; null when unloaded. */
    static Vec3 aircraft(Level level, BlockPos table, float partialTick) {
        if (!level.isLoaded(table)) return null;
        var blockEntity = level.getBlockEntity(table);
        if (blockEntity == null) return null;
        Vec3 centre = Vec3.atCenterOf(table);
        if (Sable.HELPER.getContaining(blockEntity) instanceof SubLevel subLevel) {
            var pose = subLevel instanceof ClientSubLevel client ? client.renderPose(partialTick) : subLevel.logicalPose();
            return pose.transformPosition(centre);
        }
        return centre;
    }
}
