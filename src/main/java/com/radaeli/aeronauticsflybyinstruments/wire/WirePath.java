package com.radaeli.aeronauticsflybyinstruments.wire;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Reads the node blocks of a route from the level and builds its centre line, in block units from the holder. */
public final class WirePath {
    private WirePath() {}

    public static List<Vec3> centreLine(Level level, BlockPos holder, WireRoute route) {
        return WireGeometry.centreLine(nodes(level, holder, route));
    }

    /** The same line in one piece per span, in the order of the route's anchors. */
    public static List<List<Vec3>> sections(Level level, BlockPos holder, WireRoute route) {
        return WireGeometry.sections(nodes(level, holder, route));
    }

    private static List<WireGeometry.Node> nodes(Level level, BlockPos holder, WireRoute route) {
        var anchors = new ArrayList<WireLayout.Anchor>(route.anchors().size());
        for (int i = 0; i < route.anchors().size(); i++) {
            var anchor = route.anchors().get(i);
            boolean end = i == 0 || i == route.anchors().size() - 1;
            anchors.add(anchor(level, holder, anchor.offset(), end, anchor.lane()));
        }
        return WireLayout.nodes(anchors);
    }

    /** Centre line through absolute positions (route in progress), in absolute block coordinates. */
    public static List<Vec3> centreLine(Level level, List<BlockPos> positions, List<Integer> lanes) {
        var anchors = new ArrayList<WireLayout.Anchor>(positions.size());
        for (int i = 0; i < positions.size(); i++) {
            boolean end = i == 0 || i == positions.size() - 1;
            anchors.add(anchor(level, BlockPos.ZERO, positions.get(i), end, lanes.get(i)));
        }
        return WireGeometry.centreLine(WireLayout.nodes(anchors));
    }

    /** Route in progress plus a loose end at {@code freeEnd} (absolute coordinates), for the placement preview. */
    public static List<Vec3> previewLine(Level level, List<BlockPos> positions, List<Integer> lanes, Vec3 freeEnd) {
        var anchors = new ArrayList<WireLayout.Anchor>(positions.size());
        for (int i = 0; i < positions.size(); i++) {
            anchors.add(anchor(level, BlockPos.ZERO, positions.get(i), i == 0, lanes.get(i)));
        }
        var nodes = new ArrayList<>(WireLayout.nodes(anchors));
        nodes.add(new WireGeometry.Node(freeEnd, null));
        return WireGeometry.centreLine(nodes);
    }

    /** How a wire is drawn along one span: alone, as the thick cable of its bundle, or not at all (another draws it). */
    public enum Span { SINGLE, BUNDLE, COVERED }

    /** How {@code route}, held at {@code holder}, is drawn between its anchors {@code index} and {@code index + 1}. */
    public static Span span(Level level, BlockPos holder, WireRoute route, int index) {
        BlockPos from = route.anchors().get(index).offset(), to = route.anchors().get(index + 1).offset();
        BlockPos start = holder.offset(from);
        if (!(nodeAt(level, start) instanceof WireNodeBlockEntity a)
                || !(nodeAt(level, holder.offset(to)) instanceof WireNodeBlockEntity b)) return Span.SINGLE;
        BlockPos step = to.subtract(from);
        var sharing = a.routes().stream().filter(other -> other.hasSpan(BlockPos.ZERO, step)).toList();
        if (!WireRules.bundled(sharing.size(), a.routes().size(), b.routes().size())) return Span.SINGLE;
        // One wire draws the cable for all: the first whose own connector, which draws it, is here.
        var drawer = sharing.stream().filter(other -> nodeAt(level, start.offset(other.anchors().getFirst().offset())) != null)
                .map(WireRoute::id).min(java.util.Comparator.naturalOrder());
        return drawer.isEmpty() || drawer.get().equals(route.id()) ? Span.BUNDLE : Span.COVERED;
    }

    private static WireNodeBlockEntity nodeAt(Level level, BlockPos pos) {
        return level.isLoaded(pos) && level.getBlockEntity(pos) instanceof WireNodeBlockEntity node ? node : null;
    }

    static WireLayout.Anchor anchor(Level level, BlockPos origin, BlockPos offset, boolean connector, int lane) {
        BlockPos pos = origin.offset(offset);
        if (!level.isLoaded(pos)) return WireLayout.Anchor.unknown(offset, connector);
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof WireNodeBlock)) return WireLayout.Anchor.unknown(offset, connector);
        boolean isConnector = WireNodeBlock.isConnector(state);
        int slot = lane;
        if (level.getBlockEntity(pos) instanceof WireNodeBlockEntity node) {
            var used = new ArrayList<>(node.usedLanes());
            if (!isConnector && !used.contains(lane)) used.add(lane); // the wire being placed
            slot = WireRules.slot(lane, used);
        }
        return new WireLayout.Anchor(offset, state.getValue(WireNodeBlock.FACING), isConnector, slot,
                WireNodeBlock.socketOffset(level, pos, state), true);
    }
}
