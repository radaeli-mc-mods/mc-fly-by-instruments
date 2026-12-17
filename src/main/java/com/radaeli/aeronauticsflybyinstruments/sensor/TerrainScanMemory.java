package com.radaeli.aeronauticsflybyinstruments.sensor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;

/**
 * What a Terrain Scanner saw in its last few scans. The rays turn from scan to scan, so together they cover the gaps
 * any one scan leaves; the memory keeps each return as a point in the world (terrain does not move) and hands it back
 * from where the scanner is now, for as long as it is fresh, still inside the cone and within range. One point per
 * block, the latest kept; at most {@code limit} handed back, the nearest first, so the contact list stays about
 * the size of a scan. Pure but for the clock, which the caller passes.
 */
public final class TerrainScanMemory {
    private record Seen(Vec3 point, int rayIndex, long gameTime) {}

    private final Map<Long, Seen> points = new LinkedHashMap<>();

    /**
     * Records this scan's returns and gives back the remembered ones that still count, as contacts in the scanner's
     * frame. {@code worldToLevel} turns a world direction into the scanner's level (the inverse of its sublevel pose);
     * a remembered point in the same block as a fresh return is left out, the fresh one already stands for it.
     */
    public List<TerrainScanContact> update(List<Hit> hits, long now, int maxAgeTicks, Vec3 worldOrigin,
                                           UnaryOperator<Vec3> worldToLevel, Direction facing, double minimumCosine,
                                           double maxRange, int limit) {
        Set<Long> fresh = new HashSet<>(hits.size());
        for (Hit hit : hits) fresh.add(BlockPos.containing(hit.point()).asLong());

        List<TerrainScanContact> remembered = new ArrayList<>();
        for (Iterator<Seen> iterator = points.values().iterator(); iterator.hasNext(); ) {
            Seen seen = iterator.next();
            long age = now - seen.gameTime();
            if (age > maxAgeTicks || age < 0) {
                iterator.remove();
                continue;
            }
            if (age == 0 || fresh.contains(BlockPos.containing(seen.point()).asLong())) continue;
            Vec3 offset = seen.point().subtract(worldOrigin);
            double distance = offset.length();
            if (!(distance > 1.0E-6) || distance > maxRange) continue;
            var local = TerrainScanGeometry.toScannerLocal(facing, worldToLevel.apply(offset.scale(1.0 / distance)));
            if (local.z() < minimumCosine - 1.0E-9) continue;
            remembered.add(new TerrainScanContact(seen.rayIndex(), distance, local.x(), local.y(), local.z(),
                    (int) Math.min(Integer.MAX_VALUE, age)));
        }
        remembered.sort(java.util.Comparator.comparingDouble(TerrainScanContact::distance));
        if (remembered.size() > limit) remembered = new ArrayList<>(remembered.subList(0, Math.max(0, limit)));
        if (maxAgeTicks > 0) {
            for (Hit hit : hits) {
                long key = BlockPos.containing(hit.point()).asLong();
                points.remove(key);
                points.put(key, new Seen(hit.point(), hit.rayIndex(), now));
            }
        }
        return remembered;
    }

    public void clear() {
        points.clear();
    }

    int size() {
        return points.size();
    }

    /** One return of the latest scan: where the ray met a collider, in world coordinates. */
    public record Hit(int rayIndex, Vec3 point) {}
}
