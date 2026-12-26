package com.radaeli.aeronauticsflybyinstruments.integration.display;

import com.radaeli.aeronauticsflybyinstruments.io.IoPortBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.IoValue;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.simibubi.create.content.redstone.displayLink.target.DisplayTargetStats;
import com.simibubi.create.foundation.gui.ModularGuiLineBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;

/**
 * What an I/O Port reads, one channel per row: {@code Helm: 45 °}. The labelled channels come first and, when any
 * channel has a label, they are the only ones shown.
 */
public final class IoPortDisplaySource extends LineBlockDisplaySource {
    private static final String CHANNEL_KEY = "gui.aeronautics_fly_by_instruments.io.channel.";
    static final int MAX_ROWS = 8;

    @Override
    public List<MutableComponent> provideText(DisplayLinkContext context, DisplayTargetStats stats) {
        if (!(context.getSourceBlockEntity() instanceof IoPortBlockEntity port)) return EMPTY;
        boolean live = DisplayText.operating(port.sensorAvailability(), context.level().getGameTime(),
                DisplayText.maxAge());
        List<Row> rows = new ArrayList<>();
        for (IoValue value : port.values()) {
            String label = port.label(value.channel());
            if (!label.isEmpty()) rows.add(new Row(label, value));
        }
        if (rows.isEmpty()) {
            for (IoValue value : port.values()) rows.add(new Row("", value));
        }
        return format(rows, live, compact(context), stats.maxRows());
    }

    record Row(String label, IoValue value) {
    }

    static List<MutableComponent> format(List<Row> rows, boolean live, boolean compact, int maxRows) {
        if (rows.isEmpty()) return List.of(live ? DisplayText.none() : DisplayText.inop());
        if (compact) {
            // Nixie Tubes: the number alone.
            IoValue first = rows.getFirst().value();
            if (!live) return List.of(DisplayText.inop());
            return List.of(DisplayText.literal(new IoValue(first.channel(), "", first.value()).format()));
        }
        int count = Math.min(Math.min(Math.max(1, maxRows), MAX_ROWS), rows.size());
        List<MutableComponent> lines = new ArrayList<>();
        for (Row row : rows.subList(0, count)) {
            MutableComponent name = row.label().isEmpty()
                    ? Component.translatable(CHANNEL_KEY + row.value().channel()) : DisplayText.literal(row.label());
            lines.add(DisplayText.tr("io_port.line", name,
                    live ? DisplayText.literal(row.value().format()) : DisplayText.inop()));
        }
        return lines;
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void initConfigurationWidgets(DisplayLinkContext context, ModularGuiLineBuilder builder,
                                         boolean isFirstLine) {
        if (isFirstLine) DisplayConfigWidgets.format(builder);
    }
}
