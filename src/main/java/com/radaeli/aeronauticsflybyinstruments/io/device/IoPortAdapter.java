package com.radaeli.aeronauticsflybyinstruments.io.device;

import com.radaeli.aeronauticsflybyinstruments.io.IoPortBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.io.IoRanges;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ChannelSpec;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.IoCatalog;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.IoValue;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ValueRange;
import com.radaeli.aeronauticsflybyinstruments.io.catalog.ValueType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The I/O Port: the channels of the block it sits on, then its own output. */
final class IoPortAdapter implements DeviceAdapter {
    @Override
    public List<ChannelSpec> reads(DeviceContext context) {
        var port = (IoPortBlockEntity) context.entity();
        Map<String, Double> numbers = new HashMap<>();
        for (IoValue value : port.values()) {
            Double number = value.asNumber();
            if (number != null) numbers.put(value.channel(), number);
        }
        List<ChannelSpec> result = new ArrayList<>();
        var host = port.hostContext();
        if (host != null) {
            for (ChannelSpec spec : IoCatalog.describe(host)) {
                ValueRange range = spec.range() == null ? IoRanges.range(spec.id(), numbers) : spec.range();
                result.add(spec.type() == ValueType.NUMBER ? spec.withRange(range) : spec);
            }
        }
        result.add(ChannelSpec.number(IoPortBlockEntity.OUTPUT_CHANNEL, "", ValueRange.REDSTONE));
        return List.copyOf(result);
    }

    @Override
    public DeviceSample sample(DeviceContext context) {
        var port = (IoPortBlockEntity) context.entity();
        port.sample();
        Map<String, DeviceValue> result = new HashMap<>();
        for (IoValue value : port.values()) result.put(value.channel(), of(value));
        return DeviceSample.of(result);
    }

    private static DeviceValue of(IoValue value) {
        if (value.available()) return new DeviceValue(value.value(), null);
        return DeviceValue.none(value.failed() ? NoReading.FAILED : NoReading.NO_TARGET);
    }
}
