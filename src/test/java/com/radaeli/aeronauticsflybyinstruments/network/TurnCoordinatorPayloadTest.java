package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.panel.AttitudeIndicatorData;
import com.radaeli.aeronauticsflybyinstruments.panel.AttitudeIndicatorFeed.Link;
import com.radaeli.aeronauticsflybyinstruments.panel.TurnCoordinatorData;
import com.radaeli.aeronauticsflybyinstruments.panel.TurnCoordinatorFeed;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Wire format of the Turn Coordinator's feed, screen and action. */
class TurnCoordinatorPayloadTest {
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

    private static TurnCoordinatorFeed.Sample sample() {
        return new TurnCoordinatorFeed.Sample(TurnCoordinatorFeed.Status.OK, Link.OK, -2.5, 3.25, 4.5);
    }

    @Test
    void theFeedRoundTrips() {
        var payload = TurnCoordinatorDisplayPayload.of(new BlockPos(4, -60, 12), 1, 2, sample());
        var decoded = roundTrip(TurnCoordinatorDisplayPayload.STREAM_CODEC, payload);
        assertEquals(payload, decoded);
        assertEquals(TurnCoordinatorFeed.Status.OK.ordinal(), decoded.status());
        assertEquals(-2.5f, decoded.turnRate());
        assertEquals(3.25f, decoded.slip());
        assertEquals(4.5f, decoded.standardRate());
    }

    @Test
    void missingReadingsTravelAsNaN() {
        var payload = TurnCoordinatorDisplayPayload.of(BlockPos.ZERO, 0, 0, TurnCoordinatorFeed.Sample.DISCONNECTED);
        var decoded = roundTrip(TurnCoordinatorDisplayPayload.STREAM_CODEC, payload);
        assertTrue(Float.isNaN(decoded.turnRate()));
        assertTrue(Float.isNaN(decoded.slip()));
        assertEquals(TurnCoordinatorFeed.Status.NO_DATA.ordinal(), decoded.status());
        assertEquals(3f, decoded.standardRate());
    }

    @Test
    void theScreenStateRoundTrips() {
        var data = new TurnCoordinatorData();
        data.setStandardRate(2);
        data.setDisplayMode(AttitudeIndicatorData.DisplayMode.DAY);
        var token = UUID.randomUUID();
        var payload = TurnCoordinatorNetwork.screen(new BlockPos(1, 2, 3), 0, 1, data, token, "brass", sample());
        var decoded = roundTrip(TurnCoordinatorScreenPayload.STREAM_CODEC, payload);
        assertEquals(payload, decoded);
        assertEquals(token, decoded.interactionToken());
        assertEquals("ok", decoded.status());
        assertEquals("ok", decoded.attitude());
        assertEquals(-2.5, decoded.turnRate());
        assertEquals(3.25, decoded.slip());
        assertEquals(2, decoded.standardRate());
        assertEquals("day", decoded.displayMode());
        assertEquals("brass", decoded.variant());
    }

    @Test
    void anEmptyVariantReadsAsTheDefault() {
        var payload = TurnCoordinatorNetwork.screen(BlockPos.ZERO, 0, 0, new TurnCoordinatorData(),
                UUID.randomUUID(), "", TurnCoordinatorFeed.Sample.DISCONNECTED);
        assertEquals("default", payload.variant());
        assertEquals("no_data", payload.status());
        assertEquals("no_network", payload.attitude());
    }

    @Test
    void theActionRoundTrips() {
        var payload = new TurnCoordinatorActionPayload(new BlockPos(9, 8, 7), 2, 1, UUID.randomUUID(),
                "standard_rate", 45);
        assertEquals(payload, roundTrip(TurnCoordinatorActionPayload.STREAM_CODEC, payload));
    }
}
