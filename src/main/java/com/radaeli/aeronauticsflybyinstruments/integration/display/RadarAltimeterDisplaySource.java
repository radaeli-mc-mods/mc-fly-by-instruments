package com.radaeli.aeronauticsflybyinstruments.integration.display;

import com.radaeli.aeronauticsflybyinstruments.avionics.ReadingStatus;
import com.radaeli.aeronauticsflybyinstruments.avionics.SensorAvailability;
import com.radaeli.aeronauticsflybyinstruments.avionics.SensorReading;
import com.radaeli.aeronauticsflybyinstruments.sensor.RadarAltimeterBlockEntity;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.simibubi.create.content.redstone.displayLink.target.DisplayTargetStats;
import net.minecraft.network.chat.MutableComponent;

/** Height above terrain: {@code AGL: 48 m}, or {@code 48} for Nixie Tubes. */
public final class RadarAltimeterDisplaySource extends SingleValueDisplaySource {
    @Override
    protected MutableComponent provideLine(DisplayLinkContext context, DisplayTargetStats stats) {
        if (!(context.getSourceBlockEntity() instanceof RadarAltimeterBlockEntity altimeter)) return EMPTY_LINE;
        return format(altimeter.reading(), altimeter.sensorAvailability(), context.level().getGameTime(),
                DisplayText.maxAge(), compact(context));
    }

    static MutableComponent format(SensorReading<Double> reading, SensorAvailability availability, long now,
                                   long maxAge, boolean compact) {
        if (!DisplayText.operating(availability, now, maxAge) || reading.status() == ReadingStatus.FAILED) {
            return compact ? DisplayText.inop() : DisplayText.tr("altimeter.inop");
        }
        if (reading.status() != ReadingStatus.VALID) {
            return compact ? DisplayText.none() : DisplayText.tr("altimeter.none");
        }
        double value = reading.value().orElse(Double.NaN);
        if (!DisplayText.fresh(reading.gameTime(), now, maxAge) || !Double.isFinite(value) || value < 0) {
            return compact ? DisplayText.inop() : DisplayText.tr("altimeter.inop");
        }
        String blocks = Long.toString(Math.round(value));
        return compact ? DisplayText.literal(blocks) : DisplayText.tr("altimeter.value", blocks);
    }
}
