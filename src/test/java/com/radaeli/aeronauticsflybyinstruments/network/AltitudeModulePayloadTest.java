package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.panel.AltitudeAlert;
import com.radaeli.aeronauticsflybyinstruments.panel.AltitudeModuleData;
import com.radaeli.aeronauticsflybyinstruments.panel.AltitudeModuleFeed;
import com.radaeli.aeronauticsflybyinstruments.panel.AttitudeIndicatorFeed.Link;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Wire format of the altitude instruments' feed, screen and action. */
class AltitudeModulePayloadTest {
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

    private static AltitudeModuleFeed.Sample sample() {
        return new AltitudeModuleFeed.Sample(AltitudeModuleFeed.Status.OK, Link.OK, 137.5, 200.5, -3.25,
                AltitudeModuleData.Reference.FIELD, 63, 250, true, AltitudeAlert.Phase.APPROACHING,
                AltitudeModuleData.Unit.BLOCKS_PER_MINUTE);
    }

    @Test
    void theFeedRoundTrips() {
        var payload = AltitudeDisplayPayload.of(new BlockPos(4, -60, 12), 1, 2, sample());
        var decoded = roundTrip(AltitudeDisplayPayload.STREAM_CODEC, payload);
        assertEquals(payload, decoded);
        assertEquals(AltitudeModuleFeed.Status.OK.ordinal(), decoded.status());
        assertEquals(137.5f, decoded.altitude());
        assertEquals(-3.25f, decoded.verticalSpeed());
        assertEquals(AltitudeModuleData.Reference.FIELD.ordinal(), decoded.reference());
        assertEquals(250, decoded.selectedAltitude());
        assertEquals(AltitudeAlert.Phase.APPROACHING.ordinal(), decoded.alert());
        assertEquals(AltitudeModuleData.Unit.BLOCKS_PER_MINUTE.ordinal(), decoded.unit());
    }

    @Test
    void missingReadingsTravelAsNaN() {
        var payload = AltitudeDisplayPayload.of(BlockPos.ZERO, 0, 0, AltitudeModuleFeed.Sample.DISCONNECTED);
        var decoded = roundTrip(AltitudeDisplayPayload.STREAM_CODEC, payload);
        assertTrue(Float.isNaN(decoded.altitude()));
        assertTrue(Float.isNaN(decoded.verticalSpeed()));
        assertEquals(AltitudeModuleFeed.Status.NO_DATA.ordinal(), decoded.status());
    }

    @Test
    void theScreenRoundTripsWithEverythingTheScreenDraws() {
        var data = new AltitudeModuleData(AltitudeModuleData.Kind.ALTIMETER);
        data.setReference(AltitudeModuleData.Reference.FIELD);
        data.setFieldElevation(63);
        data.setSelectedAltitude(250);
        data.setUnit(AltitudeModuleData.Unit.BLOCKS_PER_MINUTE);
        var token = UUID.randomUUID();
        var payload = AltitudeModuleNetwork.screen(new BlockPos(3, 64, -2), 1, 2, data, token, "default", sample());
        var decoded = roundTrip(AltitudeModuleScreenPayload.STREAM_CODEC, payload);
        assertEquals(payload, decoded);
        assertEquals("altimeter", decoded.kind());
        assertEquals("ok", decoded.status());
        assertEquals("field", decoded.reference());
        assertEquals(63, decoded.fieldElevation());
        assertEquals(250, decoded.selectedAltitude());
        assertTrue(decoded.alertEnabled());
        assertEquals("approaching", decoded.alert());
        assertEquals("bpm", decoded.unit());
        assertEquals(token, decoded.interactionToken());
    }

    @Test
    void anEmptyVariantReadsAsTheStandardLook() {
        var data = new AltitudeModuleData(AltitudeModuleData.Kind.VSI);
        var payload = AltitudeModuleNetwork.screen(BlockPos.ZERO, 0, 0, data, UUID.randomUUID(), "", sample());
        assertEquals("default", payload.variant());
        assertEquals("vsi", payload.kind());
    }

    @Test
    void theActionRoundTrips() {
        var payload = new AltitudeModuleActionPayload(new BlockPos(1, 2, 3), 2, 1, UUID.randomUUID(),
                "selected_altitude", -4000);
        assertEquals(payload, roundTrip(AltitudeModuleActionPayload.STREAM_CODEC, payload));
    }
}
