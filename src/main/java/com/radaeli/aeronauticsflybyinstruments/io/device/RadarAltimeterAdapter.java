package com.radaeli.aeronauticsflybyinstruments.io.device;

import com.radaeli.aeronauticsflybyinstruments.config.ModConfig;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ValueRange;
import com.radaeli.aeronauticsflybyinstruments.sensor.RadarAltimeterBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.sensor.SensorOutputConfig;

final class RadarAltimeterAdapter extends SensorAdapter<RadarAltimeterBlockEntity> {
    RadarAltimeterAdapter() {
        super(RadarAltimeterBlockEntity.class);
    }

    @Override
    void pins(DeviceContext context, RadarAltimeterBlockEntity radar, DevicePins pins) {
        var channel = SensorOutputConfig.Channel.ALTITUDE;
        var reading = radar.reading();
        boolean operating = operating(context, radar.sensorAvailability());
        NoReading missing = missing(reading.status(), operating);
        var reach = new ValueRange(0, ModConfig.RADAR_ALTIMETER_MAX_RANGE.get());
        pins.common(missing == null, READING_STATUSES, id(reading.status()), operating, age(context, reading.gameTime()));
        pins.number("altitude", "m", reach, measured(missing, reading.value().orElse(Double.NaN)));
        pins.number("last_altitude", "m", reach, radar.lastValidReading().value().map(DeviceValue::of)
                .orElse(DeviceValue.none(NoReading.UNAVAILABLE)));
        pins.number("signal", "", ValueRange.REDSTONE, radar.outputLevels().getOrDefault(channel, 0));
        pins.number("signal_min", "m", reach, radar.outputConfig().range(channel).min());
        pins.number("signal_max", "m", reach, radar.outputConfig().range(channel).max());
        pins.option("output_mode", ids(SensorOutputConfig.Mode.values()), id(radar.outputConfig().mode()));
    }
}
