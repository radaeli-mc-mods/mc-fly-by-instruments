package com.radaeli.aeronauticsflybyinstruments.io.catalog;

import com.radaeli.aeronauticsflybyinstruments.block.TableHolderBlock;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelTilt;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelTiltControl;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

import java.util.function.ToDoubleFunction;

/** This mod's own blocks: the Table Holder. */
final class InstrumentReaders {
    private InstrumentReaders() {
    }

    static void read(IoContext context, IoSink sink) {
        if (!(context.state().getBlock() instanceof TableHolderBlock)) return;
        PanelTilt tilt = tilt(context);
        sink.number("tilt", "°", () -> of(tilt, PanelTilt::angle));
        sink.number("tilt_x", "°", () -> of(tilt, PanelTilt::x));
        sink.number("tilt_y", "°", () -> of(tilt, PanelTilt::y));
        sink.number("tilt_max", "°", PanelTiltControl::limit);
    }

    /** The set tilt of the panel the holder carries, as {@code getPanelTilt} reports it; null without a table on it. */
    @Nullable
    private static PanelTilt tilt(IoContext context) {
        var level = context.level();
        BlockPos table = TableHolderBlock.mountedTablePos(context.state(), context.pos());
        if (!level.hasChunkAt(table) || TableHolderBlock.resolveMountedTable(level, context.pos()) == null) return null;
        return level.getBlockEntity(table) instanceof ModularTableBlockEntity entity ? entity.tiltState().tilt() : null;
    }

    @Nullable
    private static Double of(@Nullable PanelTilt tilt, ToDoubleFunction<PanelTilt> part) {
        return tilt == null ? null : part.applyAsDouble(tilt);
    }
}
