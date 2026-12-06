package com.radaeli.aeronauticsflybyinstruments.integration.display;

import com.radaeli.aeronauticsflybyinstruments.avionics.AlertChannel;
import com.radaeli.aeronauticsflybyinstruments.avionics.AlertReading;
import com.radaeli.aeronauticsflybyinstruments.avionics.AlertSeverity;
import com.radaeli.aeronauticsflybyinstruments.avionics.AlertState;
import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsComputerStatus;
import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsSensor;
import com.radaeli.aeronauticsflybyinstruments.avionics.NetworkStatus;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GpwsStatusDisplaySourceTest {
    private static final RenderedText EN = RenderedText.of("en_us");

    private static AvionicsSensor sensor(String type, String status) {
        return new AvionicsSensor(type, "auxiliary", 0, 0, 0, status, OptionalDouble.empty(), "blocks",
                AvionicsSensor.ISSUE_NONE);
    }

    private static final List<AvionicsSensor> HEALTHY = List.of(sensor("radar_altimeter", AvionicsSensor.OK),
            sensor("terrain_scanner", AvionicsSensor.OK));

    private static Map<AlertChannel, AlertReading> alerts(Object... channelsAndSeverities) {
        Map<AlertChannel, AlertReading> result = new EnumMap<>(AlertChannel.class);
        for (int i = 0; i < channelsAndSeverities.length; i += 2) {
            var channel = (AlertChannel) channelsAndSeverities[i];
            result.put(channel, new AlertReading(channel, AlertState.ACTIVE,
                    (AlertSeverity) channelsAndSeverities[i + 1], 0));
        }
        return result;
    }

    private static List<String> lines(Map<AlertChannel, AlertReading> alerts, List<AvionicsSensor> sensors,
                                      NetworkStatus network, boolean testing, boolean compact, int rows) {
        var status = AvionicsComputerStatus.of(alerts, network, testing);
        return EN.lines(GpwsStatusDisplaySource.format(status, alerts, sensors, true, compact, rows));
    }

    private static List<String> flying(Map<AlertChannel, AlertReading> alerts, int rows) {
        return lines(alerts, HEALTHY, NetworkStatus.CONNECTED, false, false, rows);
    }

    @Test
    void headlineIsTheMostUrgentAlert() {
        assertEquals(List.of("GPWS: NORMAL"), flying(alerts(), 1));
        assertEquals(List.of("CAUTION: TERRAIN"), flying(alerts(AlertChannel.TERRAIN, AlertSeverity.CAUTION), 1));
        assertEquals(List.of("WARNING: PULL UP"), flying(alerts(AlertChannel.SINK_RATE, AlertSeverity.CAUTION,
                AlertChannel.PULL_UP, AlertSeverity.WARNING), 1));
    }

    @Test
    void boardsListTheOtherAlertsAndTheSensorHealthInAFixedBlock() {
        assertEquals(List.of("GPWS: NORMAL", "SENSORS: 2 OK", "", ""), flying(alerts(), 6));
        assertEquals(List.of("WARNING: PULL UP", "CAUTION: SINK RATE", "SENSORS: 2 OK", ""),
                flying(alerts(AlertChannel.SINK_RATE, AlertSeverity.CAUTION,
                        AlertChannel.PULL_UP, AlertSeverity.WARNING), 4));
    }

    @Test
    void inhibitedAndInactiveAlertsAreNotListed() {
        var alerts = alerts();
        alerts.put(AlertChannel.TOO_LOW,
                new AlertReading(AlertChannel.TOO_LOW, AlertState.INHIBITED, AlertSeverity.ADVISORY, 0));
        assertEquals(List.of("GPWS: NORMAL", "SENSORS: 2 OK"), flying(alerts, 2));
    }

    @Test
    void overflowIsCountedInTheLastRow() {
        var many = alerts(AlertChannel.PULL_UP, AlertSeverity.WARNING, AlertChannel.TERRAIN, AlertSeverity.WARNING,
                AlertChannel.TOO_LOW, AlertSeverity.CAUTION, AlertChannel.SINK_RATE, AlertSeverity.CAUTION,
                AlertChannel.BANK_ANGLE, AlertSeverity.CAUTION);
        assertEquals(List.of("WARNING: PULL UP", "WARNING: TERRAIN", "CAUTION: TOO LOW", "+3 MORE"), flying(many, 4));
        assertEquals(List.of("WARNING: PULL UP", "WARNING: TERRAIN"), flying(many, 2));
    }

    @Test
    void faultySensorsAreNamed() {
        var sensors = List.of(sensor("radar_altimeter", AvionicsSensor.STALE),
                sensor("terrain_scanner_advanced", AvionicsSensor.OK));
        assertEquals(List.of("GPWS: INOP", "SENSORS: 1/2 FAULT", "ALTIMETER: STALE", ""),
                lines(alerts(AlertChannel.SENSOR_FAIL, AlertSeverity.CAUTION), sensors, NetworkStatus.CONNECTED, false,
                        false, 4));
    }

    @Test
    void disconnectedComputersReportInop() {
        assertEquals(List.of("GPWS: INOP", "SENSORS: NONE", "", ""),
                lines(alerts(), List.of(), NetworkStatus.INCOMPLETE, false, false, 4));
    }

    @Test
    void aStalledComputerNeverKeepsItsLastState() {
        var warning = alerts(AlertChannel.PULL_UP, AlertSeverity.WARNING);
        var status = AvionicsComputerStatus.of(warning, NetworkStatus.CONNECTED, false);
        assertEquals(List.of("GPWS: INOP", "", "", ""),
                EN.lines(GpwsStatusDisplaySource.format(status, warning, HEALTHY, false, false, 4)));
        assertEquals(List.of("INOP"),
                EN.lines(GpwsStatusDisplaySource.format(status, warning, HEALTHY, false, true, 4)));
    }

    @Test
    void selfTestShowsOnlyTheTestAndTheSensors() {
        var forced = alerts(AlertChannel.PULL_UP, AlertSeverity.WARNING, AlertChannel.TERRAIN, AlertSeverity.WARNING);
        assertEquals(List.of("GPWS: TEST", "SENSORS: 2 OK", "", ""),
                lines(forced, HEALTHY, NetworkStatus.CONNECTED, true, false, 4));
    }

    @Test
    void compactModeFitsTwoNixieTubes() {
        assertEquals(List.of("OK"), lines(alerts(), HEALTHY, NetworkStatus.CONNECTED, false, true, 1));
        assertEquals(List.of("WARN"), lines(alerts(AlertChannel.PULL_UP, AlertSeverity.WARNING), HEALTHY,
                NetworkStatus.CONNECTED, false, true, 4));
        for (var level : AvionicsComputerStatus.Level.values()) {
            for (String language : List.of("en_us", "pt_br")) {
                String text = RenderedText.of(language).text(GpwsStatusDisplaySource.format(
                        new AvionicsComputerStatus(level, AlertChannel.TERRAIN), alerts(), HEALTHY, true, true, 1)
                        .getFirst());
                assertEquals(true, text.length() <= 4, language + " " + level + " " + text);
            }
        }
    }
}
