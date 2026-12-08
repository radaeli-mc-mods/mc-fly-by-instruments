package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.fms.FmsModuleData;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelInputData;
import com.radaeli.aeronauticsflybyinstruments.systems.GaugeModuleLogic;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Wire format of the variant request and the variant in each module screen. */
class ModuleVariantPayloadTest {
    private static <T> T roundTrip(StreamCodec<ByteBuf, T> codec, T payload) {
        var buffer = Unpooled.buffer();
        try {
            codec.encode(buffer, payload);
            T decoded = codec.decode(buffer);
            assertEquals(0, buffer.readableBytes());
            return decoded;
        } finally {
            buffer.release();
        }
    }

    @Test
    void theRequestRoundTrips() {
        var payload = new SetModuleVariantPayload(new BlockPos(4, -60, 12), 2, 1, "chicken_head", UUID.randomUUID());
        assertEquals(payload, roundTrip(SetModuleVariantPayload.STREAM_CODEC, payload));
    }

    @Test
    void anOverlongVariantIdCannotBeSent() {
        var payload = new SetModuleVariantPayload(BlockPos.ZERO, 0, 0, "x".repeat(SetModuleVariantPayload.MAX_ID + 1),
                UUID.randomUUID());
        var buffer = Unpooled.buffer();
        try {
            assertThrows(RuntimeException.class, () -> SetModuleVariantPayload.STREAM_CODEC.encode(buffer, payload));
        } finally {
            buffer.release();
        }
    }

    @Test
    void panelScreensCarryTheVariantAndTheOwnerReference() {
        var token = UUID.randomUUID();
        var payload = new PanelScreenPayload(new BlockPos(1, 2, 3), 4, 5, "lamp", "caution", 100, "ok", false, 1, 0, "",
                token, ItemStack.EMPTY, ItemStack.EMPTY, 1, "amber", List.of(), "jewel", new BlockPos(0, 2, 3), 1, 2);
        var decoded = roundTrip(PanelScreenPayload.STREAM_CODEC, payload);
        assertEquals(payload, decoded);
        assertEquals("jewel", decoded.variant());
        assertEquals(new BlockPos(0, 2, 3), decoded.ownerPos());
        assertEquals(1, decoded.localColumn());
        assertEquals(2, decoded.localRow());
        // The older constructors mean the default look anchored at the clicked table.
        var plain = new PanelScreenPayload(BlockPos.ZERO, -1, -1, "", "", 100, "ok", false, 0, 0, "", token);
        assertEquals("default", plain.variant());
        assertEquals(BlockPos.ZERO, plain.ownerPos());
        assertEquals(plain, roundTrip(PanelScreenPayload.STREAM_CODEC, plain));
    }

    @Test
    void inputScreensCarryTheVariantAndTheOwnerReference() {
        var token = UUID.randomUUID();
        var payload = new PanelInputScreenPayload(new BlockPos(1, 2, 3), 4, 5, PanelInputData.SWITCH,
                new PanelInputData(), false, token, "guarded", new BlockPos(0, 2, 3), 1, 2);
        var decoded = roundTrip(PanelInputScreenPayload.STREAM_CODEC, payload);
        assertEquals("guarded", decoded.variant());
        assertEquals(new BlockPos(0, 2, 3), decoded.ownerPos());
        assertEquals(1, decoded.localColumn());
        assertEquals(2, decoded.localRow());
        assertEquals("default", new PanelInputScreenPayload(BlockPos.ZERO, 0, 0, PanelInputData.DIAL,
                new PanelInputData(), false, token).variant());
    }

    @Test
    void attitudeFmsAndGaugeScreensCarryTheVariant() {
        var token = UUID.randomUUID();
        var attitude = new AttitudeIndicatorScreenPayload(new BlockPos(3, 64, -2), 1, 2, token, "ok", "ok", "ok",
                1.5, -2.5, 12.0, true, "ok", 3.0, false, "auto", "brass");
        assertEquals(attitude, roundTrip(AttitudeIndicatorScreenPayload.STREAM_CODEC, attitude));
        assertEquals("default", new AttitudeIndicatorScreenPayload(BlockPos.ZERO, 0, 0, token, "ok", "ok", "ok", 0, 0,
                0, true, "ok", 0, true, "auto").variant());

        var fms = new FmsScreenPayload(new BlockPos(1, 1, 1), 0, 1, new FmsModuleData(), "minecraft:overworld", 1, 2, 3,
                -1, "", token, "andesite");
        var fmsDecoded = roundTrip(FmsScreenPayload.STREAM_CODEC, fms);
        assertEquals("andesite", fmsDecoded.variant());
        assertEquals(token, fmsDecoded.interactionToken());

        var gauge = new GaugeScreenPayload(new BlockPos(1, 1, 1), 0, 0, "", List.of(), GaugeModuleLogic.Display.NO_SOURCE,
                "needle", token);
        var gaugeDecoded = roundTrip(GaugeScreenPayload.STREAM_CODEC, gauge);
        assertEquals("needle", gaugeDecoded.variant());
        assertEquals(token, gaugeDecoded.moduleToken());
    }
}
