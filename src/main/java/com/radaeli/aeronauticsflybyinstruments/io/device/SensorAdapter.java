package com.radaeli.aeronauticsflybyinstruments.io.device;

import com.radaeli.aeronauticsflybyinstruments.avionics.ReadingStatus;
import com.radaeli.aeronauticsflybyinstruments.avionics.SensorAvailability;
import com.radaeli.aeronauticsflybyinstruments.config.ModConfig;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ChannelSpec;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** A sensor of one block entity class, described and read by the same list of pins. */
abstract class SensorAdapter<T> implements DeviceAdapter {
    static final List<String> READING_STATUSES = ids(ReadingStatus.values());

    private final Class<T> type;

    SensorAdapter(Class<T> type) {
        this.type = type;
    }

    abstract void pins(DeviceContext context, T sensor, DevicePins pins);

    /** Measures again where that is cheap; a scan keeps its own pace and tells its age. */
    void refresh(T sensor) {
    }

    @Override
    public List<ChannelSpec> reads(DeviceContext context) {
        return pins(context).specs();
    }

    @Override
    public DeviceSample sample(DeviceContext context) {
        refresh(type.cast(context.entity()));
        return DeviceSample.of(pins(context).values());
    }

    private DevicePins pins(DeviceContext context) {
        DevicePins pins = new DevicePins();
        pins(context, type.cast(context.entity()), pins);
        return pins;
    }

    /** Whether the sensor answers, by the same margin the network gives it. */
    static boolean operating(DeviceContext context, SensorAvailability availability) {
        return availability.isOperating(context.now(), ModConfig.SENSOR_SCAN_INTERVAL_TICKS.get() * 2L);
    }

    /** Null for a reading never taken. */
    @Nullable
    static Long age(DeviceContext context, long gameTime) {
        return gameTime <= 0 ? null : Math.max(0, context.now() - gameTime);
    }

    /** Why a reading with this status has no value, or null when it has one. */
    @Nullable
    static NoReading missing(ReadingStatus status, boolean operating) {
        if (status == ReadingStatus.FAILED) return NoReading.FAILED;
        return status == ReadingStatus.VALID && operating ? null : NoReading.UNAVAILABLE;
    }

    static DeviceValue measured(@Nullable NoReading missing, double value) {
        return missing == null ? DeviceValue.of(value) : DeviceValue.none(missing);
    }

    static List<String> ids(Enum<?>[] values) {
        return Arrays.stream(values).map(SensorAdapter::id).toList();
    }

    static String id(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }
}
