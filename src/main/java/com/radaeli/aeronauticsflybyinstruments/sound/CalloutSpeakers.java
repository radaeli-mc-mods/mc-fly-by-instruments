package com.radaeli.aeronauticsflybyinstruments.sound;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Which Aural Warning Module speaks for an avionics network: exactly one, so several modules never say the same
 * callout twice. The rule is deterministic and does not depend on the order the network was walked:
 *
 * <ol>
 *   <li>modules turned down to volume 0 never speak;</li>
 *   <li>the module closest to the Avionics Computer speaks (distance between their world positions);</li>
 *   <li>ties go to the table with the lowest block position ({@code BlockPos.asLong}), then to the module highest on
 *       the panel (row), then the leftmost (column).</li>
 * </ol>
 */
public final class CalloutSpeakers {
    private CalloutSpeakers() {}

    /** One candidate module; {@code handle} is whatever the caller needs to reach it again. */
    public record Candidate<T>(T handle, double distanceSq, long tablePosition, int row, int column, int volume) {}

    public static <T> Optional<Candidate<T>> elect(List<Candidate<T>> candidates) {
        return candidates.stream().filter(candidate -> candidate.volume() > 0
                        && Double.isFinite(candidate.distanceSq()))
                .min(Comparator.<Candidate<T>>comparingDouble(Candidate::distanceSq)
                        .thenComparingLong(Candidate::tablePosition)
                        .thenComparingInt(Candidate::row)
                        .thenComparingInt(Candidate::column));
    }
}
