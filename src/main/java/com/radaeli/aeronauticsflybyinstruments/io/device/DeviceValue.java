package com.radaeli.aeronauticsflybyinstruments.io.device;

import org.jetbrains.annotations.Nullable;

/** What a channel reads now: a number, a yes or no or a text, or the reason there is none. */
public record DeviceValue(@Nullable Object value, @Nullable NoReading missing) {
    public DeviceValue {
        if ((value == null) == (missing == null)) throw new IllegalArgumentException("Either a value or a reason");
        if (value != null && !(value instanceof Double || value instanceof Boolean || value instanceof String)) {
            throw new IllegalArgumentException("Unsupported value " + value.getClass());
        }
    }

    /** A number that is not finite is a failed reading. */
    public static DeviceValue of(double number) {
        return Double.isFinite(number) ? new DeviceValue(number, null) : none(NoReading.FAILED);
    }

    public static DeviceValue of(boolean flag) {
        return new DeviceValue(flag, null);
    }

    public static DeviceValue of(String text) {
        return new DeviceValue(text, null);
    }

    public static DeviceValue none(NoReading reason) {
        return new DeviceValue(null, reason);
    }

    public boolean available() {
        return value != null;
    }
}
