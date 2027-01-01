package com.radaeli.aeronauticsflybyinstruments.client.flow;

import com.radaeli.aeronauticsflybyinstruments.network.FlowDevicesPayload;
import com.radaeli.aeronauticsflybyinstruments.network.FlowLivePayload;
import com.radaeli.aeronauticsflybyinstruments.network.FlowResultPayload;
import com.radaeli.aeronauticsflybyinstruments.network.FlowStatePayload;

/** Hands what the server says about flows to the open screen. */
public final class FlowClient {
    private FlowClient() {
    }

    public static void state(FlowStatePayload payload) {
    }

    public static void devices(FlowDevicesPayload payload) {
    }

    public static void result(FlowResultPayload payload) {
    }

    public static void live(FlowLivePayload payload) {
    }
}
