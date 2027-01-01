package com.radaeli.aeronauticsflybyinstruments.io.flow;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.DynamicOps;
import org.slf4j.Logger;

/**
 * Reads documents of every version of the mod. A document of a newer one is read as far as it can be: node types it
 * does not know are kept as they are.
 */
public final class FlowMigrations {
    private static final Logger LOGGER = LogUtils.getLogger();

    private FlowMigrations() {
    }

    public static <T> FlowDocument read(DynamicOps<T> ops, T data) {
        // Format 1 is the first. A later one changes the data here, step by step, before it is decoded.
        return FlowDocument.CODEC.parse(ops, data).resultOrPartial(problem -> LOGGER.warn("Flow not read: {}", problem))
                .orElse(FlowDocument.EMPTY);
    }
}
