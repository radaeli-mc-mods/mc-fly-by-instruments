package com.radaeli.aeronauticsflybyinstruments.io.flow;

import java.util.List;
import javax.annotation.Nullable;

/** What the nodes of a document refer to: the devices of the network, and the variables and subflows of the document. */
public interface FlowContext {
    List<DeviceInfo> devices();

    FlowDocument document();

    /** The device a node points to, or null when it is not on the network. */
    @Nullable
    default DeviceInfo device(@Nullable FlowDevice device) {
        if (device == null) return null;
        List<DeviceInfo> same = devices().stream().filter(info -> info.ref().id().equals(device.ref().id())).toList();
        if (same.size() <= 1) return same.isEmpty() ? null : same.getFirst();
        return same.stream().filter(info -> info.ref().offset().equals(device.ref().offset())).findFirst().orElse(null);
    }

    static FlowContext of(FlowDocument document, List<DeviceInfo> devices) {
        List<DeviceInfo> all = List.copyOf(devices);
        return new FlowContext() {
            @Override public List<DeviceInfo> devices() { return all; }
            @Override public FlowDocument document() { return document; }
        };
    }
}
