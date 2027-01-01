package com.radaeli.aeronauticsflybyinstruments.client.flow;

import com.radaeli.aeronauticsflybyinstruments.network.FlowDevicesPayload;
import com.radaeli.aeronauticsflybyinstruments.network.FlowLivePayload;
import com.radaeli.aeronauticsflybyinstruments.network.FlowResultPayload;
import com.radaeli.aeronauticsflybyinstruments.network.FlowStatePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

import javax.annotation.Nullable;

/** Hands what the server says about flows to the open screen. */
public final class FlowClient {
    private FlowClient() {
    }

    @Nullable
    private static FlowDesk open(BlockPos position) {
        return Minecraft.getInstance().screen instanceof FlowEditorScreen screen && screen.desk().isFor(position) ? screen.desk() : null;
    }

    public static void state(FlowStatePayload payload) {
        if (payload.reason() == FlowStatePayload.Reason.OPEN) {
            Minecraft.getInstance().setScreen(new FlowEditorScreen(payload));
            return;
        }
        FlowDesk desk = open(payload.position());
        if (desk != null) desk.receive(payload);
    }

    public static void devices(FlowDevicesPayload payload) {
        FlowDesk desk = open(payload.position());
        if (desk != null) desk.receive(payload);
    }

    public static void result(FlowResultPayload payload) {
        FlowDesk desk = open(payload.position());
        if (desk != null) desk.receive(payload);
    }

    public static void live(FlowLivePayload payload) {
        FlowDesk desk = open(payload.position());
        if (desk != null) desk.receive(payload);
    }
}
