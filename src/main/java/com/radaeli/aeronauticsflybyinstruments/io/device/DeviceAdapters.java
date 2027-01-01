package com.radaeli.aeronauticsflybyinstruments.io.device;

import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsEndpoints;
import com.radaeli.aeronauticsflybyinstruments.avionics.VelocitySensorEndpoint;
import com.radaeli.aeronauticsflybyinstruments.io.IoPortBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.systems.KineticGaugeEndpoint;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemProbeBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Set;

/** The adapter of each type of device on the avionics network. Types without one are not offered to flows yet. */
public final class DeviceAdapters {
    private static final DeviceAdapter SCANNER = new TerrainScannerAdapter();
    private static final DeviceAdapter GAUGE = new KineticGaugeAdapter();
    private static final DeviceAdapter MODULE = new TableModuleAdapter();
    private static final Map<String, DeviceAdapter> BY_TYPE = Map.ofEntries(
            Map.entry(IoPortBlockEntity.TYPE, new IoPortAdapter()),
            Map.entry("radar_altimeter", new RadarAltimeterAdapter()),
            Map.entry("terrain_scanner", SCANNER),
            Map.entry("terrain_scanner_advanced", SCANNER),
            Map.entry("attitude_reference_unit", new AttitudeReferenceUnitAdapter()),
            Map.entry(SystemProbeBlockEntity.TYPE, new SystemProbeAdapter()),
            Map.entry(VelocitySensorEndpoint.TYPE, new VelocitySensorAdapter()),
            Map.entry(KineticGaugeEndpoint.SPEEDOMETER, GAUGE),
            Map.entry(KineticGaugeEndpoint.STRESSOMETER, GAUGE),
            Map.entry("avionics_computer", new AvionicsComputerAdapter()),
            Map.entry(TableModules.FMS, MODULE),
            Map.entry(TableModules.LAMP, MODULE),
            Map.entry(TableModules.BUZZER, MODULE),
            Map.entry(TableModules.SWITCH, MODULE),
            Map.entry(TableModules.BUTTON, MODULE),
            Map.entry(TableModules.DIAL, MODULE));

    private DeviceAdapters() {
    }

    public static Set<String> types() {
        return BY_TYPE.keySet();
    }

    @Nullable
    public static DeviceAdapter of(@Nullable String type) {
        return type == null ? null : BY_TYPE.get(type);
    }

    @Nullable
    public static DeviceAdapter of(BlockEntity entity) {
        return of(AvionicsEndpoints.typeOf(entity));
    }
}
