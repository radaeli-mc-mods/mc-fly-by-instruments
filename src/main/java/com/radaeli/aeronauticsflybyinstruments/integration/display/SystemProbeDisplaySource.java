package com.radaeli.aeronauticsflybyinstruments.integration.display;

import com.radaeli.aeronauticsflybyinstruments.systems.SystemProbeBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemProbeReading;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.simibubi.create.content.redstone.displayLink.target.DisplayTargetStats;
import net.minecraft.network.chat.MutableComponent;

import java.util.Locale;

/** A System Probe's level under its own name: {@code Fuel: 45%}, or {@code 45} for Nixie Tubes. */
public final class SystemProbeDisplaySource extends SingleValueDisplaySource {
    @Override
    protected MutableComponent provideLine(DisplayLinkContext context, DisplayTargetStats stats) {
        if (!(context.getSourceBlockEntity() instanceof SystemProbeBlockEntity probe)) return EMPTY_LINE;
        boolean live = DisplayText.operating(probe.sensorAvailability(), context.level().getGameTime(),
                DisplayText.maxAge());
        return format(probe.label(), probe.reading(), live, compact(context));
    }

    static MutableComponent format(String label, SystemProbeReading reading, boolean live, boolean compact) {
        if (!live || reading.status() == SystemProbeReading.Status.UNAVAILABLE) {
            return compact ? DisplayText.inop() : DisplayText.tr("system_probe.value", label, DisplayText.inop());
        }
        if (!reading.ok()) {
            return compact ? DisplayText.none() : DisplayText.tr("system_probe.value", label, DisplayText.none());
        }
        String percent = String.format(Locale.ROOT, "%.0f", reading.ratio() * 100);
        return compact ? DisplayText.literal(percent)
                : DisplayText.tr("system_probe.value", label, DisplayText.literal(percent + "%"));
    }
}
