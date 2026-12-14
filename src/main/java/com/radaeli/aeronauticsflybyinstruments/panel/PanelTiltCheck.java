package com.radaeli.aeronauticsflybyinstruments.panel;

import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import com.radaeli.aeronauticsflybyinstruments.block.ModularTableBaseBlock;
import com.radaeli.aeronauticsflybyinstruments.block.TableHolderBlock;
import com.radaeli.aeronauticsflybyinstruments.block.TableSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Whether a panel may take a tilt: it hangs on Table Holders only, the tilt is on the disc, every holder's rod reaches,
 * and nothing of the tilted panel (tables, modules) shares volume with a block around it. Run by the server before it
 * applies a tilt and now and then while the panel stays tilted, and by the tilt screen for its live answer.
 */
public final class PanelTiltCheck {
    private PanelTiltCheck() {}

    public enum Result {
        OK, NO_HOLDER, RESTING, TOO_STEEP, RODS, BLOCKED, UNLOADED;

        public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    /** The answer, and the block in the way for {@link Result#BLOCKED}. */
    public record Outcome(Result result, @Nullable BlockPos blocker) {
        public boolean ok() { return result == Result.OK; }
        static Outcome of(Result result) { return new Outcome(result, null); }
    }

    /** Room left between the tilted panel and a block: a pixel, so a panel resting against a wall can still turn. */
    static final double MARGIN = 1 / 16.0;

    /** The holders carrying the panel, in the members' order (one per table held by a holder). */
    public static List<BlockPos> holders(BlockGetter level, TablePanel panel) {
        var holders = new ArrayList<BlockPos>();
        for (var member : panel.members()) {
            var state = member.getBlockState();
            BlockPos support = ModularTableBaseBlock.support(state, member.getBlockPos());
            if (TableSupport.heldByHolder(state, level.getBlockState(support))) holders.add(support);
        }
        return holders;
    }

    /** The frame of {@code panel} at the disc vector {@code x}, {@code y} (degrees). */
    public static PanelTiltFrame frame(BlockGetter level, TablePanel panel, double x, double y) {
        if (panel.members().isEmpty()) return PanelTiltFrame.IDENTITY;
        var facing = panel.leader().getBlockState().getValue(ModularTableBaseBlock.FACING);
        return new PanelTiltFrame(facing, holders(level, panel), x, y);
    }

    /** A fingerprint of the panel's tables and holders: a tilt holds only while it is unchanged. */
    public static long signature(BlockGetter level, TablePanel panel) {
        // Relative to the leader: a panel moved whole (Sable assembly) keeps its tilt.
        if (panel.members().isEmpty()) return 0;
        BlockPos origin = panel.leader().getBlockPos();
        long hash = 1;
        for (var member : panel.members()) hash = hash * 31 + member.getBlockPos().subtract(origin).asLong();
        for (var holder : holders(level, panel)) hash = hash * 31 + holder.subtract(origin).asLong() * 7;
        return hash;
    }

    public static Outcome check(Level level, TablePanel panel, PanelTilt tilt, int max) {
        if (!tilt.valid(max)) return Outcome.of(Result.TOO_STEEP);
        var holders = holders(level, panel);
        if (holders.isEmpty()) return Outcome.of(Result.NO_HOLDER);
        Set<BlockPos> holderSet = new HashSet<>(holders);
        for (var member : panel.members()) {
            var state = member.getBlockState();
            BlockPos support = ModularTableBaseBlock.support(state, member.getBlockPos());
            if (holderSet.contains(support)) continue;
            // A table lying on a block (the Avionics Computer included) keeps the panel down; the small nodes of the
            // allowlist do not (the clearance below still refuses a tilt that would cut into one).
            var supportState = level.getBlockState(support);
            if (!lowNode(supportState) && !supportState.getCollisionShape(level, support).isEmpty()) {
                return Outcome.of(Result.RESTING);
            }
        }
        if (tilt.isZero()) return Outcome.of(Result.OK);
        var frame = new PanelTiltFrame(panel.leader().getBlockState().getValue(ModularTableBaseBlock.FACING),
                holders, tilt.x(), tilt.y());
        if (!frame.rodsFit()) return Outcome.of(Result.RODS);
        return clearance(level, panel, frame, holderSet);
    }

    /**
     * Blocks a table may sit on and still tilt: our own small wire nodes and Create's Redstone Link, low enough to stay
     * clear of the turning panel. A strict list on purpose; anything else under a table keeps the panel down.
     */
    static boolean lowNode(BlockState state) {
        return state.is(ModBlocks.WIRE_CONNECTOR.get()) || state.is(ModBlocks.WIRE_SUPPORT.get())
                || state.is(ModBlocks.SYSTEM_PROBE.get()) || state.is(com.simibubi.create.AllBlocks.REDSTONE_LINK.get());
    }

    /** Whether the panel drawn by {@code frame} stays clear of every block around it. */
    static Outcome clearance(Level level, TablePanel panel, PanelTiltFrame frame, Set<BlockPos> holders) {
        var boxes = new ArrayList<Obb>();
        Set<BlockPos> members = new HashSet<>();
        AABB reach = null;
        for (var member : panel.members()) {
            members.add(member.getBlockPos());
            var shape = ModularTableBaseBlock.flatShape(member.getBlockState(), level, member.getBlockPos());
            for (AABB box : shape.toAabbs()) {
                var obb = Obb.of(box.move(member.getBlockPos()), frame, MARGIN);
                boxes.add(obb);
                reach = reach == null ? obb.bounds() : reach.minmax(obb.bounds());
            }
        }
        if (reach == null) return Outcome.of(Result.OK);
        Direction facing = frame.facing();
        var foot = TableHolderBlock.footShape(facing).bounds();
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(reach.minX, reach.minY, reach.minZ),
                BlockPos.containing(reach.maxX, reach.maxY, reach.maxZ))) {
            if (members.contains(pos)) continue;
            if (!level.isLoaded(pos)) return new Outcome(Result.UNLOADED, pos.immutable());
            List<AABB> solids;
            if (holders.contains(pos)) {
                // The panel's own holders: only the foot stays put, the rest moves with the panel.
                solids = List.of(foot);
            } else {
                var state = level.getBlockState(pos);
                if (state.isAir() || state.canBeReplaced()) continue;
                solids = state.getShape(level, pos).toAabbs();
            }
            for (AABB solid : solids) {
                var block = Obb.of(solid.move(pos));
                for (Obb box : boxes) {
                    if (box.overlaps(block)) return new Outcome(Result.BLOCKED, pos.immutable());
                }
            }
        }
        return Outcome.of(Result.OK);
    }
}
