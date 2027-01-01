package com.radaeli.aeronauticsflybyinstruments.integration;

import com.radaeli.aeronauticsflybyinstruments.attitude.AttitudeReading;
import com.radaeli.aeronauticsflybyinstruments.avionics.AlertChannel;
import com.radaeli.aeronauticsflybyinstruments.avionics.AlertReading;
import com.radaeli.aeronauticsflybyinstruments.avionics.SensorReading;
import com.radaeli.aeronauticsflybyinstruments.fms.FmsSignalSnapshot;
import com.radaeli.aeronauticsflybyinstruments.fms.FmsWaypoint;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelGrid;
import com.radaeli.aeronauticsflybyinstruments.sensor.TerrainScanSnapshot;

import java.util.Map;

/** Domain events consumed by the optional computer integration. Defaults require no integration. */
public final class PeripheralEvents {
    private PeripheralEvents() {}

    public interface Table {
        default void moduleChanged(String action, PanelGrid.Module module) {}
        default void testSignalChanged(String channel, double value) {}
        default void alertOutputsChanged() {}
        default void panelStateChanged(String state, boolean value) {}
        default void fmsWaypointChanged(String action, PanelGrid.Module module, FmsWaypoint waypoint, boolean selected) {}
        default void fmsSignalChanged(ModularTableBlockEntity.FmsModuleAt module, FmsSignalSnapshot previous,
                                      FmsSignalSnapshot snapshot) {}
        default void switchToggled(int column, int row, boolean state) {}
        default void buttonPressed(int column, int row) {}
        default void dialChanged(int column, int row, int value, int maxSteps) {}
        default void eicasPageChanged(int column, int row, int page, String cause) {}
    }

    public interface Computer {
        default void publishStatusChanged() {}
        default void publishSensorsChanged() {}
        default void publishAlertsChanged(Map<AlertChannel, AlertReading> changed, Map<AlertChannel, String> reasons) {}
        default void publishConfigurationChanged() {}
        default void publishGpwsStateChanged(String previousState, String currentState) {}
        default void publishGpwsAlertChanged(String functionId, String previousSeverity, String currentSeverity) {}
        default void publishSystemAlertChanged(String alertId, String previousSeverity, String currentSeverity) {}
        default void publishCalloutPlayed(String callout) {}
    }

    public interface Bridge {
        default void ensureBaseline() {}
        default void refreshNetworkAndNotify() {}
        default void onBridgeUnloaded() {}
    }

    public interface Radar {
        default void publishReading(SensorReading<Double> reading) {}
        default void publishOutputConfiguration() {}
        default void publishOutputs() {}
    }

    public interface IoPort {
        default void publishReading() {}
        default void publishOutput() {}
    }

    public interface Manager {
        default void flowSwitched(String name, boolean enabled) {}
        default void variableChanged(String name, Object value) {}
    }

    public interface Probe {
        default void publishReading() {}
        default void publishConfiguration() {}
    }

    public interface Attitude {
        default void publishReading(AttitudeReading reading) {}
    }

    public interface Terrain {
        default void publishScan(TerrainScanSnapshot snapshot) {}
        default void publishConfiguration(int degrees) {}
        default void publishOutputConfiguration() {}
        default void publishOutputs() {}
    }
}
