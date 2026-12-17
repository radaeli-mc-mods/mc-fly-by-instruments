package com.radaeli.aeronauticsflybyinstruments.sensor.terrain;

import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * {@link TerrainColumns} over a level's {@code MOTION_BLOCKING} heightmap. Reads only chunks that are already loaded
 * and never asks for one; consecutive lookups in the same chunk reuse it. One instance per pass, on the thread that
 * owns the level (the server thread or the render thread): it is not thread-safe.
 */
public final class LevelTerrainColumns implements TerrainColumns {
    private final Level level;
    private long cachedChunk = Long.MIN_VALUE;
    private LevelChunk chunk;

    public LevelTerrainColumns(Level level) {
        this.level = level;
    }

    @Override
    public int surfaceAt(int x, int z) {
        int chunkX = x >> 4, chunkZ = z >> 4;
        long key = ChunkPos.asLong(chunkX, chunkZ);
        if (key != cachedChunk) {
            cachedChunk = key;
            chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
        }
        if (chunk == null) return UNKNOWN;
        return chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) + 1;
    }
}
