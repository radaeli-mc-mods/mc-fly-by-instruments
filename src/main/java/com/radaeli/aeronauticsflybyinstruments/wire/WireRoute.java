package com.radaeli.aeronauticsflybyinstruments.wire;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

/**
 * A placed wire: connector, zero or more supports, connector. Every node on the route keeps its own copy with
 * offsets relative to itself, so the data survives Sable assembly and contraption moves unchanged.
 */
public record WireRoute(UUID id, List<WireAnchor> anchors) {
    public static final Codec<WireRoute> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(WireRoute::id),
            WireAnchor.CODEC.listOf().fieldOf("anchors").forGetter(WireRoute::anchors)).apply(instance, WireRoute::new));

    public WireRoute {
        anchors = List.copyOf(anchors);
        if (anchors.size() < 2) throw new IllegalArgumentException("A wire needs two connectors");
        var seen = new HashSet<BlockPos>();
        for (var anchor : anchors) {
            if (!seen.add(anchor.offset())) throw new IllegalArgumentException("Repeated anchor " + anchor.offset());
        }
    }

    /** Builds a route from absolute positions, stored relative to its first connector. */
    public static WireRoute of(UUID id, List<BlockPos> positions, List<Integer> lanes) {
        BlockPos origin = positions.getFirst();
        var anchors = new ArrayList<WireAnchor>(positions.size());
        for (int i = 0; i < positions.size(); i++) {
            anchors.add(new WireAnchor(positions.get(i).subtract(origin), lanes.get(i)));
        }
        return new WireRoute(id, anchors);
    }

    /** The same route as seen from the anchor at {@code offset} (relative to the current holder). */
    public WireRoute rebasedTo(BlockPos offset) {
        return new WireRoute(id, anchors.stream()
                .map(anchor -> new WireAnchor(anchor.offset().subtract(offset), anchor.lane())).toList());
    }

    /** Rotates/mirrors offsets when a contraption is placed back in a different orientation. */
    public WireRoute transformed(UnaryOperator<BlockPos> rotation) {
        return new WireRoute(id, anchors.stream()
                .map(anchor -> new WireAnchor(rotation.apply(anchor.offset()), anchor.lane())).toList());
    }

    public boolean ownedByHolder() {
        return anchors.getFirst().offset().equals(BlockPos.ZERO);
    }

    @Nullable
    public WireAnchor self() {
        for (var anchor : anchors) if (anchor.offset().equals(BlockPos.ZERO)) return anchor;
        return null;
    }

    /** Offset of the opposite connector when the holder is one of the two ends; supports have none. */
    @Nullable
    public BlockPos farEnd() {
        if (anchors.getFirst().offset().equals(BlockPos.ZERO)) return anchors.getLast().offset();
        if (anchors.getLast().offset().equals(BlockPos.ZERO)) return anchors.getFirst().offset();
        return null;
    }

    /**
     * The same wire without the supports that are gone ({@code kept} is asked about every anchor offset), joined
     * straight between their neighbours. Null when an end is gone or a joined span is longer than {@code maxSpan}.
     */
    @Nullable
    public WireRoute spliced(Predicate<BlockPos> kept, int maxSpan) {
        if (!kept.test(anchors.getFirst().offset()) || !kept.test(anchors.getLast().offset())) return null;
        var left = new ArrayList<WireAnchor>(anchors.size());
        boolean joined = false;
        for (var anchor : anchors) {
            if (!kept.test(anchor.offset())) {
                joined = true;
                continue;
            }
            if (joined && left.getLast().offset().distSqr(anchor.offset()) > (double) maxSpan * maxSpan) return null;
            left.add(anchor);
            joined = false;
        }
        return new WireRoute(id, left);
    }

    /** Whether the wire goes straight from one of these anchors to the other, in either direction. */
    public boolean hasSpan(BlockPos a, BlockPos b) {
        for (int i = 1; i < anchors.size(); i++) {
            BlockPos from = anchors.get(i - 1).offset(), to = anchors.get(i).offset();
            if ((from.equals(a) && to.equals(b)) || (from.equals(b) && to.equals(a))) return true;
        }
        return false;
    }

    /** Straight-line length between anchor block centres, used for cost and limits. */
    public double length() {
        return length(anchors.stream().map(WireAnchor::offset).toList());
    }

    public static double length(List<BlockPos> positions) {
        double total = 0;
        for (int i = 1; i < positions.size(); i++) {
            total += Math.sqrt(positions.get(i - 1).distSqr(positions.get(i)));
        }
        return total;
    }
}
