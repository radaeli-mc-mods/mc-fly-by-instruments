package com.radaeli.aeronauticsflybyinstruments.block;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Sable assembly copies a block entity's NBT into the sub-level and then removes the original block. For blocks in
 * {@code sable:silent_assembly_removal} it removes the original block entity first; without that, the table's
 * onRemove finds its modules still there and drops a copy of each on the ground (the modules also stay on the
 * assembled table: a duplication).
 */
class SableAssemblyTagTest {
    @Test
    void tablesLeaveTheWorldSilentlyWhenASubLevelIsAssembled() throws Exception {
        try (var input = SableAssemblyTagTest.class.getResourceAsStream(
                "/data/sable/tags/block/silent_assembly_removal.json")) {
            assertNotNull(input);
            var tag = JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
            assertFalse(tag.get("replace").getAsBoolean(), "adds to Sable's own list");
            var ids = new HashSet<String>();
            for (var value : tag.getAsJsonArray("values")) {
                var entry = value.getAsJsonObject();
                assertFalse(entry.get("required").getAsBoolean(), "Sable is optional at runtime");
                ids.add(entry.get("id").getAsString());
            }
            assertTrue(ids.contains("aeronautics_fly_by_instruments:modular_table_base"));
            assertTrue(ids.contains("aeronautics_fly_by_instruments:copycat_modular_table"));
        }
    }
}
