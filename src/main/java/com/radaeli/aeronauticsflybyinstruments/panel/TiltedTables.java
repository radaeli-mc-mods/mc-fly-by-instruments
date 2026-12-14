package com.radaeli.aeronauticsflybyinstruments.panel;

import com.radaeli.aeronauticsflybyinstruments.block.ModularTableBaseBlock;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * The client's tables that may be drawn tilted, for the tilt picking: tables register when they load or receive
 * data; removed tables and tables back at rest drop out when the list is read.
 */
public final class TiltedTables {
    private TiltedTables() {}

    private static final Set<ModularTableBlockEntity> TABLES = Collections.newSetFromMap(new WeakHashMap<>());

    static void track(ModularTableBlockEntity table) {
        TABLES.add(table);
    }

    /** The live tables whose block is in the tilted state. */
    public static List<ModularTableBlockEntity> tilted() {
        var result = new ArrayList<ModularTableBlockEntity>();
        TABLES.removeIf(table -> table.isRemoved() || table.getLevel() == null);
        for (var table : TABLES) {
            var state = table.getBlockState();
            if (state.hasProperty(ModularTableBaseBlock.TILTED) && state.getValue(ModularTableBaseBlock.TILTED)) {
                result.add(table);
            }
        }
        return result;
    }
}
