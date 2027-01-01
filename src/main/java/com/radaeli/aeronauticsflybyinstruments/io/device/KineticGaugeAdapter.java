package com.radaeli.aeronauticsflybyinstruments.io.device;

import com.radaeli.aeronauticsflybyinstruments.avionics.ReadingStatus;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ValueRange;
import com.radaeli.aeronauticsflybyinstruments.systems.KineticGaugeEndpoint;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.gauge.StressGaugeBlockEntity;

/** Create's Speedometer and Stressometer. */
final class KineticGaugeAdapter extends SensorAdapter<KineticBlockEntity> {
    private static final ValueRange RPM = new ValueRange(-KineticGaugeEndpoint.MAX_RPM, KineticGaugeEndpoint.MAX_RPM);

    KineticGaugeAdapter() {
        super(KineticBlockEntity.class);
    }

    @Override
    void pins(DeviceContext context, KineticBlockEntity gauge, DevicePins pins) {
        double rpm = KineticGaugeEndpoint.rpm(gauge);
        var status = Double.isFinite(rpm) ? ReadingStatus.VALID : ReadingStatus.FAILED;
        pins.common(status == ReadingStatus.VALID, READING_STATUSES, id(status), true, 0L);
        pins.number("rpm", "RPM", RPM, rpm);
        pins.number("rpm_abs", "RPM", new ValueRange(0, RPM.max()), Math.abs(rpm));
        pins.number("direction", "", new ValueRange(-1, 1), Math.signum(rpm));
        pins.flag("overstressed", gauge.isOverStressed());
        if (!(gauge instanceof StressGaugeBlockEntity stressometer)) return;
        var stress = KineticGaugeEndpoint.stress(stressometer);
        var load = stress.capacity() > 0 ? new ValueRange(0, stress.capacity()) : null;
        pins.number("stress", "su", load, stress.used());
        pins.number("stress_capacity", "su", null, stress.capacity());
        pins.number("stress_free", "su", load, stress.capacity() - stress.used());
        pins.number("stress_percent", "%", new ValueRange(0, 100), stress.ratio() * 100);
    }
}
