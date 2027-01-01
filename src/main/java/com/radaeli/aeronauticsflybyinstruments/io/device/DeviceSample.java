package com.radaeli.aeronauticsflybyinstruments.io.device;

import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.function.Function;

/**
 * Every channel of a device at one moment. It does not change afterwards: what depends on an input of the node (the
 * contact of a Terrain Scanner) is picked by {@link #with} from the same moment.
 */
public final class DeviceSample {
    private final Map<String, DeviceValue> values;
    /** Reason given for the channels the sample does not have. */
    private final NoReading otherwise;
    @Nullable private final Function<Map<String, Double>, Map<String, DeviceValue>> byInput;

    private DeviceSample(Map<String, DeviceValue> values, NoReading otherwise,
                         @Nullable Function<Map<String, Double>, Map<String, DeviceValue>> byInput) {
        this.values = Map.copyOf(values);
        this.otherwise = otherwise;
        this.byInput = byInput;
    }

    public static DeviceSample of(Map<String, DeviceValue> values) {
        return new DeviceSample(values, NoReading.NO_CHANNEL, null);
    }

    /** {@code byInput} answers the channels that depend on the inputs; an empty map of inputs means the defaults. */
    public static DeviceSample of(Map<String, DeviceValue> values,
                                  Function<Map<String, Double>, Map<String, DeviceValue>> byInput) {
        return new DeviceSample(values, NoReading.NO_CHANNEL, byInput).with(Map.of());
    }

    /** No channel reads, all for the same reason. */
    public static DeviceSample none(NoReading reason) {
        return new DeviceSample(Map.of(), reason, null);
    }

    /** The same moment seen with these inputs. */
    public DeviceSample with(Map<String, Double> inputs) {
        if (byInput == null) return this;
        var merged = new java.util.HashMap<>(values);
        merged.putAll(byInput.apply(inputs));
        return new DeviceSample(merged, otherwise, byInput);
    }

    public DeviceValue value(String channel) {
        DeviceValue value = values.get(channel);
        return value == null ? DeviceValue.none(otherwise) : value;
    }

    public Map<String, DeviceValue> values() {
        return values;
    }
}
