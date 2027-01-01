package com.radaeli.aeronauticsflybyinstruments.io.device;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.radaeli.aeronauticsflybyinstruments.avionics.NetworkStatus;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Finding a remembered device, holding the list over a chunk border, and samples that never turn nothing into zero. */
class DeviceRulesTest {
    private static final UUID ID = new UUID(1, 2);

    private static Device device(UUID id, int x) {
        return new Device("radar_altimeter", id, new BlockPos(100 + x, 64, 100), new BlockPos(x, 0, 0));
    }

    @Test
    void theIdFindsTheDeviceWhereverItIs() {
        var moved = device(ID, 7);
        var match = new DeviceRef(ID, new BlockPos(1, 0, 0)).find(List.of(device(new UUID(3, 4), 1), moved));
        assertEquals(DeviceRef.Status.FOUND, match.status());
        assertEquals(moved, match.device());
        assertEquals(new BlockPos(7, 0, 0), match.device().ref().offset(), "the reference to keep has the new position");
    }

    @Test
    void thePositionDecidesBetweenCopiesAndNothingIsGuessed() {
        var copies = List.of(device(ID, 1), device(ID, 9));
        assertEquals(copies.get(1), new DeviceRef(ID, new BlockPos(9, 0, 0)).find(copies).device());
        var unsure = new DeviceRef(ID, new BlockPos(5, 0, 0)).find(copies);
        assertEquals(DeviceRef.Status.AMBIGUOUS, unsure.status());
        assertEquals(null, unsure.device());
        assertEquals(DeviceRef.Status.MISSING, new DeviceRef(new UUID(8, 8), new BlockPos(1, 0, 0)).find(copies).status(),
                "a position alone is never enough");
    }

    @Test
    void aReferenceSurvivesSaving() {
        var ref = new DeviceRef(ID, new BlockPos(-3, 4, 12));
        var saved = DeviceRef.CODEC.encodeStart(JsonOps.INSTANCE, ref).getOrThrow();
        assertEquals(ref, DeviceRef.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow());
    }

    @Test
    void anIncompleteNetworkKeepsTheLastListForTwoSeconds() {
        var roster = new DeviceRoster();
        var near = device(ID, 1);
        var far = device(new UUID(3, 4), 30);
        roster.network(NetworkStatus.CONNECTED, () -> List.of(near, far), 100);
        roster.tick(100, device -> false);
        assertEquals(List.of(near, far), roster.devices(), "a complete list is not questioned");
        roster.network(NetworkStatus.INCOMPLETE, () -> { throw new AssertionError("not searched"); }, 110);
        roster.tick(110, near::equals);
        assertEquals(List.of(near), roster.devices(), "only what is still loaded");
        assertTrue(roster.holding());
        roster.network(NetworkStatus.INCOMPLETE, List::of, 140);
        roster.tick(149, device -> true);
        assertEquals(List.of(near), roster.devices());
        roster.tick(150, device -> true);
        assertTrue(roster.devices().isEmpty(), "the time counts from the first incomplete search");
        assertFalse(roster.holding());
        roster.network(NetworkStatus.CONNECTED, () -> List.of(near, far), 160);
        assertEquals(2, roster.devices().size());
        roster.network(NetworkStatus.DISCONNECTED, List::of, 170);
        assertTrue(roster.devices().isEmpty(), "a cut cable is not held");
    }

    @Test
    void aSampleGivesAReasonInsteadOfAZero() {
        var sample = DeviceSample.of(Map.of("altitude", DeviceValue.none(NoReading.NO_TARGET)));
        assertEquals(NoReading.NO_TARGET, sample.value("altitude").missing());
        assertEquals(NoReading.NO_CHANNEL, sample.value("gone").missing());
        assertEquals(NoReading.OFF_NETWORK, DeviceSample.none(NoReading.OFF_NETWORK).value("altitude").missing());
        assertEquals(NoReading.FAILED, DeviceValue.of(Double.NaN).missing());
        assertThrows(IllegalArgumentException.class, () -> new DeviceValue(null, null));
        assertSame(sample, sample.with(Map.of("contact", 3.0)), "no inputs, nothing to pick");
    }

    @Test
    void theInputsPickFromTheSameMoment() {
        var sample = DeviceSample.of(Map.of("contacts", DeviceValue.of(2.0)),
                inputs -> Map.of("picked", DeviceValue.of(inputs.getOrDefault("contact", 1.0))));
        assertEquals(1.0, sample.value("picked").value());
        assertEquals(5.0, sample.with(Map.of("contact", 5.0)).value("picked").value());
        assertEquals(2.0, sample.with(Map.of("contact", 5.0)).value("contacts").value());
    }

    /** The autopilot will use the devices and the commands without the editor. */
    @Test
    void theLowerLayersDoNotKnowTheFlows() throws Exception {
        Path io = Path.of(System.getProperty("fbi.sources", "src/main/java"),
                "com/radaeli/aeronauticsflybyinstruments/io");
        if (!Files.isDirectory(io)) io = Path.of("..", "..").resolve(io);
        assertTrue(Files.isDirectory(io.resolve("device")), "sources at " + io.toAbsolutePath());
        List<String> problems = new ArrayList<>();
        for (var layer : Map.of("catalog", List.of("io.device", "io.command", "io.flow", "client."),
                "device", List.of("io.command", "io.flow", "client."),
                "command", List.of("io.axis", "io.flow", "client."),
                "axis", List.of("io.flow", "client.")).entrySet()) {
            Path folder = io.resolve(layer.getKey());
            if (!Files.isDirectory(folder)) continue;
            try (var files = Files.walk(folder)) {
                for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                    String source = Files.readString(file);
                    for (String forbidden : layer.getValue()) {
                        if (source.contains("aeronauticsflybyinstruments." + forbidden)) problems.add(file + " uses " + forbidden);
                    }
                }
            }
        }
        assertTrue(problems.isEmpty(), () -> String.join("\n", problems));
    }

    @Test
    void schematicsKeepTheSettingsOfTheBlocksWithoutWires() throws Exception {
        try (var input = getClass().getResourceAsStream("/data/create/tags/block/safe_nbt.json")) {
            assertNotNull(input);
            var tag = JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
            assertFalse(tag.get("replace").getAsBoolean(), "adds to Create's own list");
            Set<String> ids = new TreeSet<>();
            tag.getAsJsonArray("values").forEach(value -> ids.add(value.getAsString().replaceFirst(".*:", "")));
            // The I/O Port and the System Probe hold wires: they write their own schematic data, without them.
            assertEquals(new TreeSet<>(Set.of("io_manager", "radar_altimeter", "terrain_scanner",
                    "terrain_scanner_advanced", "attitude_reference_unit")), ids);
        }
    }
}
