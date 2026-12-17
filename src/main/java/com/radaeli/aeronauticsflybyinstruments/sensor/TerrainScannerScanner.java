package com.radaeli.aeronauticsflybyinstruments.sensor;

import com.radaeli.aeronauticsflybyinstruments.avionics.ReadingStatus;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

/**
 * Server-side terrain sweep. Contacts are block-collider hits; entities are intentionally excluded. With a phase of 0
 * or more the ray pattern turns from scan to scan and an optional {@link TerrainScanMemory} adds the returns of the
 * last few, so the cone fills in over time at the cost of one scan per interval; a negative phase keeps the fixed
 * pattern.
 */
public final class TerrainScannerScanner {
    private TerrainScannerScanner() {}

    public static TerrainScanSnapshot scan(Level level, TerrainScannerBlockEntity scanner, int maxRange,
                                           boolean advanced, int apertureDegrees, long phase,
                                           TerrainScanMemory memory, int memoryTicks) {
        return scanInternal(level, scanner, maxRange, advanced, apertureDegrees, phase, memory, memoryTicks, false)
                .snapshot();
    }

    public static DebugScan scanDetailed(Level level, TerrainScannerBlockEntity scanner,
                                         int maxRange, boolean advanced, int apertureDegrees, long phase) {
        return scanInternal(level, scanner, maxRange, advanced, apertureDegrees, phase, null, 0, true);
    }

    private static DebugScan scanInternal(Level level, TerrainScannerBlockEntity scanner,
                                          int maxRange, boolean advanced, int apertureDegrees, long phase,
                                          TerrainScanMemory memory, int memoryTicks, boolean includeDebugRays) {
        // The rays turn only while the scanner remembers: without memory the fixed pattern is the more even one.
        boolean rotating = phase >= 0;
        List<TerrainScanGeometry.DirectionVector> directions = advanced
                ? rotating ? TerrainScanGeometry.advancedDirections(apertureDegrees, phase)
                        : TerrainScanGeometry.advancedDirections(apertureDegrees)
                : TerrainScanGeometry.simpleDirections(rotating ? phase : 0);
        int totalRays = directions.size();

        var containing = Sable.HELPER.getContaining(scanner);
        SubLevel host = containing instanceof SubLevel subLevel ? subLevel : null;
        Direction facing = scanner.getBlockState().getValue(AbstractTerrainScannerBlock.FACING);
        Vec3 forward = new Vec3(facing.getStepX(), facing.getStepY(), facing.getStepZ());
        Vec3 localOrigin = Vec3.atCenterOf(scanner.getBlockPos()).add(forward.scale(0.501));
        Vec3 worldOrigin = host == null ? localOrigin : host.logicalPose().transformPosition(localOrigin);

        List<TerrainScanContact> contacts = new ArrayList<>();
        List<TerrainScanMemory.Hit> hits = memory == null ? null : new ArrayList<>();
        List<TerrainScanDebugRay> debugRays = includeDebugRays ? new ArrayList<>(totalRays) : null;
        int sampledRays = 0;
        for (int index = 0; index < totalRays; index++) {
            var localDirection = directions.get(index);
            Vec3 levelDirection = TerrainScanGeometry.toLevelLocal(facing, localDirection);
            Vec3 worldDirection = host == null ? levelDirection : host.logicalPose().transformNormal(levelDirection);
            CollisionRaycaster.Result result = CollisionRaycaster.cast(level, worldOrigin, worldDirection,
                    maxRange, host);
            if (includeDebugRays) {
                double displayLength = result.kind() == CollisionRaycaster.Kind.CLEAR ? maxRange : result.distance();
                debugRays.add(new TerrainScanDebugRay(index + 1, worldOrigin,
                        worldOrigin.add(worldDirection.scale(displayLength)), result.kind()));
            }
            if (result.completed()) sampledRays++;
            if (result.hit()) {
                contacts.add(new TerrainScanContact(index + 1, result.distance(),
                        localDirection.x(), localDirection.y(), localDirection.z()));
                if (hits != null) {
                    hits.add(new TerrainScanMemory.Hit(index + 1,
                            worldOrigin.add(worldDirection.normalize().scale(result.distance()))));
                }
            }
        }

        long gameTime = level.getGameTime();
        if (memory != null) {
            UnaryOperator<Vec3> worldToLevel = host == null ? UnaryOperator.identity()
                    : direction -> host.logicalPose().transformNormalInverse(direction);
            List<TerrainScanContact> remembered = memory.update(hits, gameTime, memoryTicks, worldOrigin,
                    worldToLevel, facing, TerrainScanGeometry.minimumCosine(advanced, apertureDegrees), maxRange,
                    totalRays);
            // Remembered returns only add to a scan that saw something; a dead scan stays unavailable.
            if (sampledRays > 0) contacts.addAll(remembered);
        }
        TerrainScanSnapshot snapshot = sampledRays == 0
                ? TerrainScanSnapshot.unavailable(totalRays, gameTime)
                : new TerrainScanSnapshot(ReadingStatus.VALID, contacts, sampledRays, totalRays, gameTime);
        return new DebugScan(snapshot, includeDebugRays ? List.copyOf(debugRays) : List.of());
    }

    public record DebugScan(TerrainScanSnapshot snapshot, List<TerrainScanDebugRay> rays) {}
}
