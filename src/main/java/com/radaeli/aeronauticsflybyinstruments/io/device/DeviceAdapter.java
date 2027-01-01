package com.radaeli.aeronauticsflybyinstruments.io.device;

import com.radaeli.aeronauticsflybyinstruments.io.catalog.ChannelSpec;

import java.util.List;

/** How one type of device is described and read. Server thread only. */
public interface DeviceAdapter {
    /** What it measures now. The list can change with the block: a port moves to another host, a probe to another tank. */
    List<ChannelSpec> reads(DeviceContext context);

    /** What a node may ask of it, such as which contact of a scan. */
    default List<ChannelSpec> inputs(DeviceContext context) {
        return List.of();
    }

    DeviceSample sample(DeviceContext context);
}
