package com.radaeli.aeronauticsflybyinstruments.io.device;

import com.radaeli.aeronauticsflybyinstruments.avionics.AlertChannel;
import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsComputerBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsDataChannel;
import com.radaeli.aeronauticsflybyinstruments.avionics.FlightPhase;
import com.radaeli.aeronauticsflybyinstruments.avionics.ReadingStatus;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemAlertChannel;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The Avionics Computer: its alerts one by one, the worst of each kind, and the phase of the flight. */
final class AvionicsComputerAdapter extends SensorAdapter<AvionicsComputerBlockEntity> {
    private static final List<String> SEVERITIES = List.of("normal", "caution", "warning");

    AvionicsComputerAdapter() {
        super(AvionicsComputerBlockEntity.class);
    }

    @Override
    void pins(DeviceContext context, AvionicsComputerBlockEntity computer, DevicePins pins) {
        Map<String, Integer> severities = new HashMap<>();
        for (AvionicsDataChannel<?> channel : computer.avionicsSignals()) {
            if (channel.reading().status() == ReadingStatus.VALID && channel.reading().value().orElse(null) instanceof Integer severity) {
                severities.put(channel.name(), severity);
            }
        }
        pins.option("flight_phase", ids(FlightPhase.values()), id(computer.evaluation().phase()));
        flag(pins, "gpws_active", severities.get("gpws.any"));
        flag(pins, "system_active", severities.get(SystemAlertChannel.ANY));
        pins.flag("low_altitude", computer.configuration().lowAltitude());
        severity(pins, "gpws_severity", severities.get("gpws.any"));
        for (AlertChannel channel : AlertChannel.values()) flag(pins, "gpws_" + channel.id(), severities.get("gpws." + channel.id()));
        severity(pins, "system_severity", severities.get(SystemAlertChannel.ANY));
        for (SystemAlertChannel channel : SystemAlertChannel.values()) {
            flag(pins, "system_" + channel.id(), severities.get(channel.channel()));
        }
    }

    /** No reading without what the alert watches: an alert that cannot sound is not one that is off. */
    private static void flag(DevicePins pins, String id, Integer severity) {
        pins.flag(id, severity == null ? DeviceValue.none(NoReading.UNAVAILABLE) : DeviceValue.of(severity > 0));
    }

    private static void severity(DevicePins pins, String id, Integer severity) {
        pins.option(id, SEVERITIES, severity == null ? DeviceValue.none(NoReading.UNAVAILABLE)
                : DeviceValue.of(severity >= 3 ? "warning" : severity > 0 ? "caution" : "normal"));
    }
}
