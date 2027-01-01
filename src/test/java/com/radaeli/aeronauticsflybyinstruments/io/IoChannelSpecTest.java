package com.radaeli.aeronauticsflybyinstruments.io;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ChannelSpec;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.IoCatalog;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.IoContext;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ValueRange;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ValueType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.EntityBlock;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What the I/O Port says a block can read, without a world: every channel typed, named and with its words translated. */
class IoChannelSpecTest {
    private static final String ID = "aeronautics_fly_by_instruments";

    private static JsonObject json(String path) throws Exception {
        try (var input = IoChannelSpecTest.class.getResourceAsStream(path)) {
            assertNotNull(input, path);
            return JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static Map<String, List<ChannelSpec>> everyMountedBlock() throws Exception {
        Map<String, List<ChannelSpec>> result = new TreeMap<>();
        for (String key : json("/data/" + ID + "/data_maps/block/io_mount.json").getAsJsonObject("values").keySet()) {
            if (key.startsWith("#")) continue;
            var block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(key));
            var state = block.defaultBlockState();
            net.minecraft.world.level.block.entity.BlockEntity entity;
            try {
                entity = block instanceof EntityBlock maker ? maker.newBlockEntity(BlockPos.ZERO, state) : null;
            } catch (IllegalStateException needsConfig) {
                // A few of other mods' blocks ask the server config, not loaded here; the game test covers every one.
                assertTrue(needsConfig.getMessage().contains("config"), key + ": " + needsConfig);
                continue;
            }
            result.put(key, IoCatalog.describe(new IoContext(null, BlockPos.ZERO, state, entity, Direction.UP)));
        }
        return result;
    }

    @Test
    void everyChannelHasANameAndItsOptionsToo() throws Exception {
        var languages = List.of(json("/assets/" + ID + "/lang/en_us.json"), json("/assets/" + ID + "/lang/pt_br.json"));
        var missing = new TreeSet<String>();
        var blocks = everyMountedBlock();
        for (var specs : blocks.values()) {
            for (ChannelSpec spec : specs) {
                for (var language : languages) {
                    String channel = "gui." + ID + ".io.channel." + spec.id();
                    if (!language.has(channel)) missing.add(channel);
                    for (String option : spec.options()) {
                        String key = "gui." + ID + ".io.option." + spec.id() + "." + option;
                        if (!language.has(key)) missing.add(key);
                    }
                }
            }
        }
        assertTrue(missing.isEmpty(), () -> String.join("\n", missing));
        assertTrue(blocks.size() > 120, "blocks described: " + blocks.size());
    }

    @Test
    void aBlockIsDescribedWithNothingToRead() throws Exception {
        var blocks = everyMountedBlock();
        var mode = blocks.get("minecraft:comparator").stream().filter(spec -> spec.id().equals("mode")).findFirst().orElseThrow();
        assertEquals(ValueType.OPTION, mode.type());
        assertEquals(List.of("compare", "subtract"), mode.options());
        var delay = blocks.get("minecraft:repeater").stream().filter(spec -> spec.id().equals("delay")).findFirst().orElseThrow();
        assertEquals(new ValueRange(1, 4), delay.range());
        var boiler = blocks.get("create:steam_engine").stream().filter(spec -> spec.id().equals("boiler_heat")).findFirst();
        assertTrue(boiler.isPresent(), "listed without a boiler");
    }

    @Test
    void rangesFollowTheOtherNumbersOfTheBlock() {
        assertEquals(new ValueRange(-45, 45), IoRanges.range("angle", Map.of("angle_limit", 45.0)));
        assertEquals(new ValueRange(0, 360), IoRanges.range("angle", Map.of()));
        assertEquals(new ValueRange(-256, 256), IoRanges.range("rpm", Map.of()));
        assertEquals(new ValueRange(-20, 20), IoRanges.range("speed", Map.of("speed_max", 20.0)));
        assertEquals(ValueRange.REDSTONE, IoRanges.range("output", Map.of()));
        assertNull(IoRanges.range("speed", Map.of()));
        assertNull(IoRanges.range("level", Map.of("level_min", 5.0, "level_max", 5.0)), "an empty range is none");
        assertNull(IoRanges.scale("relative_angle", 90, Map.of()), "a direction is no level: gauges show it as before");
    }

    @Test
    void onlyAnOptionListsWords() {
        assertThrows(IllegalArgumentException.class, () -> ChannelSpec.option("mode", List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> new ChannelSpec("x", ValueType.TEXT, "", new ValueRange(0, 1), List.of()));
    }
}
