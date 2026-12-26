package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.panel.PanelInputData;
import com.radaeli.aeronauticsflybyinstruments.sensor.SensorOutputConfig;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Test;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class PanelPayloadTest {
    @Test void panelActionRoundTripsItsInstallationToken() {
        var p=new PanelActionPayload(BlockPos.ZERO,0,1,"indication","gpws","caution",2,42,"test",.5,UUID.randomUUID());
        var buffer=Unpooled.buffer();
        try { PanelActionPayload.STREAM_CODEC.encode(buffer,p);
            assertEquals(p,PanelActionPayload.STREAM_CODEC.decode(buffer)); assertEquals(0,buffer.readableBytes());
        } finally {buffer.release();}
    }
    @Test void panelScreenRoundTripsItsTableToken() {
        var p=new PanelScreenPayload(BlockPos.ZERO,-1,-1,"","",100,"ok",false,2,1,
                "lamp,0,0,warning,red",UUID.randomUUID());
        var buffer=Unpooled.buffer();
        try { PanelScreenPayload.STREAM_CODEC.encode(buffer,p);
            assertEquals(p,PanelScreenPayload.STREAM_CODEC.decode(buffer)); assertEquals(0,buffer.readableBytes());
        } finally {buffer.release();}
    }
    @Test void wrenchScrollRoundTripsTheHit() {
        var p=new PanelScrollPayload(BlockPos.ZERO.above(),net.minecraft.core.Direction.UP,
                new net.minecraft.world.phys.Vec3(.25,1,.75),-1);
        var buffer=Unpooled.buffer();
        try { PanelScrollPayload.STREAM_CODEC.encode(buffer,p);
            assertEquals(p,PanelScrollPayload.STREAM_CODEC.decode(buffer)); assertEquals(0,buffer.readableBytes());
        } finally {buffer.release();}
    }
    @Test void avionicsComputerScreenRoundTripsSensorsAndFunctions() {
        var p=new AvionicsComputerScreenPayload(BlockPos.ZERO,"caution","terrain","normal","cruise","connected",
                java.util.List.of(new AvionicsComputerScreenPayload.SensorLine("radar_altimeter","primary","ok",14.25,"")),
                java.util.List.of(new AvionicsComputerScreenPayload.FunctionLine("terrain","active","caution","")),
                java.util.List.of(), java.util.List.of(), true);
        var buffer=Unpooled.buffer();
        try { AvionicsComputerScreenPayload.STREAM_CODEC.encode(buffer,p);
            assertEquals(p,AvionicsComputerScreenPayload.STREAM_CODEC.decode(buffer)); assertEquals(0,buffer.readableBytes());
        } finally {buffer.release();}
    }
    @Test void configureLampLinkRoundTripsFrequenciesThresholdAndColor() {
        var p = new ConfigureLampLinkPayload(new BlockPos(1, 2, 3), 2, 1,
                new ItemStack(Items.REDSTONE), new ItemStack(Items.GOLD_INGOT), 7, "red", UUID.randomUUID());
        var buffer = Unpooled.buffer();
        try {
            ConfigureLampLinkPayload.STREAM_CODEC.encode(buffer, p);
            assertEquals(p, ConfigureLampLinkPayload.STREAM_CODEC.decode(buffer));
            assertEquals(0, buffer.readableBytes());
        } finally { buffer.release(); }
    }
    @Test void panelInputPayloadsRoundTripAllFields() {
        PanelInputData data = new PanelInputData();
        data.setFrequencies(new SensorOutputConfig.FrequencyPair(new ItemStack(Items.LEVER), new ItemStack(Items.COPPER_INGOT)));
        data.setSwitchAction(PanelInputData.SwitchAction.GPWS_INHIBIT);
        data.setSwitchOn(true);
        data.setInverted(true);
        data.setGpwsTarget("pull_up");
        data.setButtonAction(PanelInputData.ButtonAction.REDSTONE_LINK_PULSE);
        data.setPulseTicks(25);
        data.setDialAction(PanelInputData.DialAction.REDSTONE_LINK);
        data.setDialSteps(10);
        data.setDialValue(6);

        var screen = new PanelInputScreenPayload(new BlockPos(4, 5, 6), 1, 2, PanelInputData.SWITCH, data, true, UUID.randomUUID());
        var buf1 = Unpooled.buffer();
        try {
            PanelInputScreenPayload.STREAM_CODEC.encode(buf1, screen);
            assertEquals(screen, PanelInputScreenPayload.STREAM_CODEC.decode(buf1));
            assertEquals(0, buf1.readableBytes());
        } finally { buf1.release(); }

        var cfg = new ConfigurePanelInputPayload(new BlockPos(4, 5, 6), 1, 2, data, UUID.randomUUID());
        var buf2 = Unpooled.buffer();
        try {
            ConfigurePanelInputPayload.STREAM_CODEC.encode(buf2, cfg);
            assertEquals(cfg, ConfigurePanelInputPayload.STREAM_CODEC.decode(buf2));
            assertEquals(0, buf2.readableBytes());
        } finally { buf2.release(); }
    }
}
