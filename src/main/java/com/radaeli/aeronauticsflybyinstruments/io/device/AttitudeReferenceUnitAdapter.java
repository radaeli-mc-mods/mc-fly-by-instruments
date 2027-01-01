package com.radaeli.aeronauticsflybyinstruments.io.device;

import com.radaeli.aeronauticsflybyinstruments.attitude.AttitudeDamping;
import com.radaeli.aeronauticsflybyinstruments.attitude.AttitudeMath;
import com.radaeli.aeronauticsflybyinstruments.attitude.AttitudeReading;
import com.radaeli.aeronauticsflybyinstruments.attitude.AttitudeReferenceUnitBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ValueRange;
import net.minecraft.core.Direction;

import java.util.List;

final class AttitudeReferenceUnitAdapter extends SensorAdapter<AttitudeReferenceUnitBlockEntity> {
    private static final ValueRange OFFSET = new ValueRange(-AttitudeMath.CALIBRATION_LIMIT, AttitudeMath.CALIBRATION_LIMIT);
    private static final List<String> FACES = ids(Direction.values());

    AttitudeReferenceUnitAdapter() {
        super(AttitudeReferenceUnitBlockEntity.class);
    }

    @Override
    void pins(DeviceContext context, AttitudeReferenceUnitBlockEntity unit, DevicePins pins) {
        var reading = unit.reading();
        boolean operating = operating(context, unit.sensorAvailability());
        NoReading missing = reading.hasValues() && operating ? null : NoReading.UNAVAILABLE;
        NoReading noAltitude = reading.hasAltitude() ? missing : NoReading.UNAVAILABLE;
        pins.common(missing == null, ids(AttitudeReading.Status.values()), id(reading.status()), operating,
                age(context, reading.gameTime()));
        pins.number("pitch", "°", new ValueRange(-90, 90), measured(missing, reading.pitch()));
        pins.number("roll", "°", new ValueRange(-180, 180), measured(missing, reading.roll()));
        pins.number("heading", "°", new ValueRange(0, 360), measured(missing, reading.heading()));
        pins.number("turn_rate", "°/s", null, measured(missing, reading.turnRate()));
        pins.number("vertical_speed", "m/s", null, measured(missing, reading.verticalSpeed()));
        pins.number("slip", "°", null, measured(missing, reading.slip()));
        pins.number("altitude", "m", null, measured(noAltitude, reading.altitude() - unit.seaLevel()));
        pins.number("altitude_raw", "m", null, measured(noAltitude, reading.altitude()));
        pins.number("sea_level", "m", null, unit.seaLevel());
        pins.flag("on_ground", missing == null ? DeviceValue.of(reading.status() == AttitudeReading.Status.GROUND)
                : DeviceValue.none(missing));
        pins.number("pitch_offset", "°", OFFSET, unit.pitchOffset());
        pins.number("roll_offset", "°", OFFSET, unit.rollOffset());
        pins.option("damping", ids(AttitudeDamping.values()), unit.damping().id());
        pins.option("nose", FACES, unit.orientation().nose().getName());
        pins.option("up", FACES, unit.orientation().up().getName());
    }
}
