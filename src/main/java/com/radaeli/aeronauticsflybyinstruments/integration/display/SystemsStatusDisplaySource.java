package com.radaeli.aeronauticsflybyinstruments.integration.display;

import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsComputerBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemAlerts;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.simibubi.create.content.redstone.displayLink.target.DisplayTargetStats;
import com.simibubi.create.foundation.gui.ModularGuiLineBuilder;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;

/**
 * Systems alerts of the Avionics Computer, apart from the GPWS: the first row is the worst one
 * ({@code WARNING: Fuel}), the next rows the others; {@code SYSTEMS: NORMAL} when quiet.
 */
public final class SystemsStatusDisplaySource extends LineBlockDisplaySource {
    @Override
    public List<MutableComponent> provideText(DisplayLinkContext context, DisplayTargetStats stats) {
        if (!(context.getSourceBlockEntity() instanceof AvionicsComputerBlockEntity computer)) return EMPTY;
        boolean live = DisplayText.fresh(computer.latestSample().gameTime(), context.level().getGameTime(),
                DisplayText.maxAge());
        return format(computer.systemEvaluation(), live, compact(context), stats.maxRows());
    }

    static List<MutableComponent> format(SystemAlerts.Evaluation evaluation, boolean live, boolean compact,
                                         int maxRows) {
        String level = live ? evaluation.level() : "inop";
        if (compact) return List.of(DisplayText.tr("systems.compact." + level));
        List<MutableComponent> alerts = new ArrayList<>();
        if (live) for (SystemAlerts.Alert alert : evaluation.alerts()) alerts.add(alert(alert));
        if (alerts.isEmpty()) return List.of(DisplayText.tr("systems." + level));
        int rows = Math.min(Math.max(1, maxRows), GpwsStatusDisplaySource.MAX_ROWS);
        List<MutableComponent> lines = new ArrayList<>();
        if (alerts.size() <= rows) {
            lines.addAll(alerts);
        } else {
            lines.addAll(alerts.subList(0, rows - 1));
            lines.add(DisplayText.tr("gpws.more", alerts.size() - (rows - 1)));
        }
        return block(rows, lines);
    }

    private static MutableComponent alert(SystemAlerts.Alert alert) {
        String level = alert.severity() >= 3 ? "warning" : "caution";
        MutableComponent name = alert.label().isEmpty() ? DisplayText.tr("systems.alert." + alert.id())
                : DisplayText.literal(alert.label());
        return DisplayText.tr("gpws." + level, name);
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void initConfigurationWidgets(DisplayLinkContext context, ModularGuiLineBuilder builder,
                                         boolean isFirstLine) {
        if (isFirstLine) DisplayConfigWidgets.format(builder);
    }
}
