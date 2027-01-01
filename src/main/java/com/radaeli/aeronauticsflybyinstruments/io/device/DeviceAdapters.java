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
    private static final Map<String, DeviceAdapter> BY_TYPE = Map.of(
            IoPortBlockEntity.TYPE, new IoPortAdapter(),
            "radar_altimeter", new RadarAltimeterAdapter(),
            "terrain_scanner", SCANNER,
            "terrain_scanner_advanced", SCANNER,
            "attitude_reference_unit", new AttitudeReferenceUnitAdapter(),
            SystemProbeBlockEntity.TYPE, new SystemProbeAdapter(),
            VelocitySensorEndpoint.TYPE, new VelocitySensorAdapter(),
            KineticGaugeEndpoint.SPEEDOMETER, GAUGE,
            KineticGaugeEndpoint.STRESSOMETER, GAUGE);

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
