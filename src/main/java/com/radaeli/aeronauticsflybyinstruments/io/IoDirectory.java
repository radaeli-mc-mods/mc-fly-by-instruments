package com.radaeli.aeronauticsflybyinstruments.io;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;

/**
 * The labels of the ports of one network. A label should name one channel; after two networks are joined it can name
 * two, and then it is reported as ambiguous instead of picking one.
 */
public final class IoDirectory<P> {
    /** A channel of a port. */
    public record Target<P>(P port, String channel) {
    }

    public enum Status { OK, UNKNOWN, AMBIGUOUS }

    public record Lookup<P>(Status status, Target<P> target) {
    }

    private final Map<String, List<Target<P>>> byLabel = new HashMap<>();

    public void add(P port, Map<String, String> labelsByChannel) {
        labelsByChannel.forEach((channel, label) -> byLabel
                .computeIfAbsent(IoLabels.key(label), key -> new ArrayList<>()).add(new Target<>(port, channel)));
    }

    public Lookup<P> find(String label) {
        List<Target<P>> found = byLabel.getOrDefault(IoLabels.key(label), List.of());
        if (found.size() == 1) return new Lookup<>(Status.OK, found.getFirst());
        return new Lookup<>(found.isEmpty() ? Status.UNKNOWN : Status.AMBIGUOUS, null);
    }

    /** The comparison keys of the labels used more than once. */
    public Set<String> duplicates() {
        Set<String> result = new HashSet<>();
        byLabel.forEach((label, targets) -> {
            if (targets.size() > 1) result.add(label);
        });
        return result;
    }

    public static IoDirectory<IoPortBlockEntity> of(List<IoPortBlockEntity> ports) {
        IoDirectory<IoPortBlockEntity> directory = new IoDirectory<>();
        for (IoPortBlockEntity port : ports) directory.add(port, port.publishedLabels());
        return directory;
    }
}
