package com.radaeli.aeronauticsflybyinstruments.io.device;

import com.radaeli.aeronauticsflybyinstruments.avionics.VelocitySensorEndpoint;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ValueRange;
import dev.simulated_team.simulated.content.blocks.velocity_sensor.VelocitySensorBlockEntity;

/** Simulated's Velocity Sensor. Outside a sublevel it measures nothing, which is not a speed of zero. */
final class VelocitySensorAdapter extends SensorAdapter<VelocitySensorBlockEntity> {
    VelocitySensorAdapter() {
        super(VelocitySensorBlockEntity.class);
    }

    @Override
    void pins(DeviceContext context, VelocitySensorBlockEntity sensor, DevicePins pins) {
        var reading = VelocitySensorEndpoint.reading(sensor, context.now());
        boolean operating = operating(context, VelocitySensorEndpoint.availability(reading));
        NoReading missing = missing(reading.status(), operating);
        // The sensor keeps the direction it was set for in the sign.
        int full = Math.abs(sensor.getMaxSpeed().getValue());
        pins.common(missing == null, READING_STATUSES, id(reading.status()), operating, 0L);
        pins.number("speed", "m/s", full > 0 ? new ValueRange(-full, full) : null,
                measured(missing, reading.value().orElse(Double.NaN)));
        pins.number("speed_max", "m/s", new ValueRange(1, 50), full);
        pins.number("signal", "", ValueRange.REDSTONE, sensor.getRedstoneStrength());
    }
}
