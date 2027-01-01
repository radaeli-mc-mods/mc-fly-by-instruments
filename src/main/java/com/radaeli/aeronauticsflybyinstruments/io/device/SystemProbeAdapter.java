package com.radaeli.aeronauticsflybyinstruments.io.device;

import com.radaeli.aeronauticsflybyinstruments.io.catalog.ValueRange;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemProbeBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemProbeConfig;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemProbeReading;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** The unit of the amounts follows what the probe finds: mB, FE or slots. */
final class SystemProbeAdapter extends SensorAdapter<SystemProbeBlockEntity> {
    private static final ValueRange PERCENT = new ValueRange(0, 100);
    private static final List<String> SEVERITIES = List.of("normal", "caution", "warning");

    SystemProbeAdapter() {
        super(SystemProbeBlockEntity.class);
    }

    @Override
    void refresh(SystemProbeBlockEntity probe) {
        probe.sample();
    }

    @Override
    void pins(DeviceContext context, SystemProbeBlockEntity probe, DevicePins pins) {
        var reading = probe.reading();
        var config = probe.config();
        boolean operating = operating(context, probe.sensorAvailability());
        NoReading missing = missing(reading, operating);
        String unit = unit(reading, config);
        var content = reading.displayCapacity() > 0 ? new ValueRange(0, reading.displayCapacity()) : null;
        pins.common(missing == null, ids(SystemProbeReading.Status.values()), reading.status().id(), operating,
                age(context, reading.gameTime()));
        pins.number("percent", "%", PERCENT, measured(missing, reading.ratio() * 100));
        pins.number("amount", unit, content, measured(missing, reading.displayAmount()));
        pins.number("capacity", unit, null, measured(missing, reading.displayCapacity()));
        pins.number("free", unit, content, measured(missing, Math.max(0, reading.displayCapacity() - reading.displayAmount())));
        pins.option("kind", ids(SystemProbeReading.Kind.values()), reading.kind().id());
        pins.option("severity", SEVERITIES, missing == null ? DeviceValue.of(severity(probe.severity()))
                : DeviceValue.none(missing));
        pins.number("signal", "", ValueRange.REDSTONE, probe.outputPower());
        pins.number("caution", "%", PERCENT, config.cautionPercent());
        pins.number("warning", "%", PERCENT, config.warningPercent());
        pins.flag("inverted", config.inverted());
        pins.option("mode", ids(SystemProbeConfig.Mode.values()), config.mode().id());
        pins.text("label", probe.label());
    }

    @Nullable
    private static NoReading missing(SystemProbeReading reading, boolean operating) {
        if (reading.status() == SystemProbeReading.Status.NO_TARGET) return NoReading.NO_TARGET;
        return reading.ok() && operating ? null : NoReading.UNAVAILABLE;
    }

    /** With nothing to read, the unit of what the probe is set to look for; empty in auto. */
    private static String unit(SystemProbeReading reading, SystemProbeConfig config) {
        return (switch (config.mode()) {
            case FLUID -> SystemProbeReading.Kind.FLUID;
            case ENERGY -> SystemProbeReading.Kind.ENERGY;
            case ITEMS -> SystemProbeReading.Kind.ITEMS;
            case AUTO -> reading.kind();
        }).unit();
    }

    private static String severity(int severity) {
        return SEVERITIES.get(severity >= 3 ? 2 : severity >= 2 ? 1 : 0);
    }
}
