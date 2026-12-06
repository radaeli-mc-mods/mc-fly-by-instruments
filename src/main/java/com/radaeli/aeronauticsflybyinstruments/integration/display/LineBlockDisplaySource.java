package com.radaeli.aeronauticsflybyinstruments.integration.display;

import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A source that may fill several rows of its target. It always writes the same number of rows for a
 * given target and configuration, so a row that no longer applies is blanked instead of keeping old
 * text on the display.
 */
abstract class LineBlockDisplaySource extends DisplaySource {
    @Override public int getPassiveRefreshTicks() { return DisplayText.REFRESH_TICKS; }

    static boolean compact(DisplayLinkContext context) {
        return context.sourceConfig().getInt(DisplayText.FORMAT) == 1;
    }

    /** Exactly {@code rows} lines: the given ones, then blank ones. */
    static List<MutableComponent> block(int rows, List<MutableComponent> lines) {
        List<MutableComponent> result = new ArrayList<>(lines.subList(0, Math.min(rows, lines.size())));
        while (result.size() < rows) result.add(DisplayText.literal(""));
        return Collections.unmodifiableList(result);
    }

    /** The lines side by side, for targets with a single row such as Nixie Tubes. */
    static MutableComponent joined(MutableComponent first, MutableComponent second) {
        return DisplayText.literal("").append(first).append(" ").append(second);
    }
}
