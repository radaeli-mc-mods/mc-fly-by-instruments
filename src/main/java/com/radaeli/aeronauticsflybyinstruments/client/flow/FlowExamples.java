package com.radaeli.aeronauticsflybyinstruments.client.flow;

import com.radaeli.aeronauticsflybyinstruments.io.flow.DeviceInfo;
import com.radaeli.aeronauticsflybyinstruments.io.flow.Flow;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowDocument;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowNode;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowNodes;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowType;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowWire;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import static com.radaeli.aeronauticsflybyinstruments.io.flow.FlowNodes.*;

/** Small flows to start from. What the network has is pointed to; the rest says what to look for. */
final class FlowExamples {
    static final List<String> ALL = List.of("tank", "throttle", "alarm");

    private FlowExamples() {
    }

    static FlowDocument of(String example, List<DeviceInfo> devices) {
        return switch (example) {
            case "tank" -> document(List.of(
                            new FlowNode(1, INTERVAL, 0, 0).with("ticks", 10),
                            device(2, 0, 80, devices, "probe", info -> info.type().equals("system_probe"), "percent"),
                            new FlowNode(3, REMAP, 224, 104),
                            device(4, 416, 0, devices, "nixie", info -> info.host().contains("nixie_tube"), "")),
                    new FlowWire(1, THEN, 4, RUN), new FlowWire(2, "percent", 3, VALUE), new FlowWire(3, RESULT, 4, "redstone"));
            case "throttle" -> burners(devices);
            default -> {
                FlowNode low = new FlowNode(1, CROSSED, 0, 24).with(CHANNEL, "percent").with("when", "below").with("limit", 20).with("margin", 2);
                DeviceInfo probe = find(devices, info -> info.type().equals("system_probe"));
                if (probe != null) low = low.withDevice(probe.asDevice());
                Predicate<DeviceInfo> lamp = info -> info.host().contains("lamp") || info.host().contains("bulb");
                yield document(List.of(low, device(2, 240, 0, devices, "lamp_on", lamp, "").with("redstone", 15),
                                device(3, 240, 104, devices, "lamp_off", lamp, "").with("redstone", 0)),
                        new FlowWire(1, THEN, 2, RUN), new FlowWire(1, BACK, 3, RUN));
            }
        };
    }

    /** One lever for every burner there is, up to four, one after the other. */
    private static FlowDocument burners(List<DeviceInfo> devices) {
        Predicate<DeviceInfo> burner = info -> info.host().contains("burner");
        List<DeviceInfo> found = devices.stream().filter(burner).limit(4).toList();
        List<FlowNode> nodes = new ArrayList<>(List.of(
                new FlowNode(1, INTERVAL, 0, 0).with("ticks", 2),
                device(2, 0, 80, devices, "lever", info -> info.host().contains("lever"), "position")));
        List<FlowWire> wires = new ArrayList<>();
        for (int i = 0; i < Math.max(1, found.size()); i++) {
            int id = 3 + i;
            nodes.add(device(id, 240 + 224 * i, 0, found.isEmpty() ? devices : List.of(found.get(i)), "burner", burner, ""));
            wires.add(new FlowWire(i == 0 ? 1 : id - 1, THEN, id, RUN));
            wires.add(new FlowWire(2, "position", id, "redstone"));
        }
        return document(nodes, wires.toArray(FlowWire[]::new));
    }

    private static FlowDocument document(List<FlowNode> nodes, FlowWire... wires) {
        return new FlowDocument(FlowDocument.FORMAT, List.of(new Flow("example", "", true, nodes, List.of(wires), List.of(), List.of(), List.of())),
                List.of(), List.of());
    }

    private static DeviceInfo find(List<DeviceInfo> devices, Predicate<DeviceInfo> wanted) {
        return devices.stream().filter(wanted).findFirst().orElse(null);
    }

    private static FlowNode device(int id, int x, int y, List<DeviceInfo> devices, String name, Predicate<DeviceInfo> wanted, String reads) {
        DeviceInfo info = find(devices, wanted);
        FlowNode node = new FlowNode(id, FlowNodes.DEVICE, x, y);
        if (info != null) return node.withDevice(info.asDevice());
        // Without the device its pins are only known by the wires, and these say what kind they are.
        return node.with(FlowNode.TITLE, FlowText.str("example.need." + name)).withSeen(reads.isEmpty()
                ? List.of(new FlowNode.Seen("redstone", false, FlowType.NUMBER), new FlowNode.Seen(RUN, false, FlowType.FLOW))
                : List.of(new FlowNode.Seen(reads, true, FlowType.NUMBER)));
    }

}
