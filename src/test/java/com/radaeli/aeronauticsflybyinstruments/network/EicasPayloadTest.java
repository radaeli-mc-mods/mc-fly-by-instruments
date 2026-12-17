package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.systems.EicasReading;
import com.radaeli.aeronauticsflybyinstruments.systems.SystemSource;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasScreenData;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasSampling;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasSampling.CasMessage;
import com.radaeli.aeronauticsflybyinstruments.systems.eicas.EicasWidgetType;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Wire format of the EICAS screens. */
class EicasPayloadTest {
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

    private static EicasScreenData layout() {
        return new EicasScreenData(1, 9, List.of(new EicasScreenData.Page("ENG", List.of(
                EicasScreenData.Widget.of(EicasWidgetType.BAR, 0, 0, 1, 2)
                        .withSources(List.of("probe:Fuel"))))), 0, true,
                EicasScreenData.DisplayMode.NIGHT);
    }

    @Test
    void readingsRoundTrip() {
        var sample = new EicasSampling.Sample(9, 0, List.of(List.of(
                new EicasReading("ok", "fluid", "Fuel", 0.4f, 400, 1000, "mB", 2), EicasReading.NO_SOURCE)),
                List.of(1), new EicasSampling.Cas(true, List.of(new CasMessage("FUEL LOW", 2, false)),
                List.of(new CasMessage("PULL UP", 3, false))));
        var payload = EicasReadingsPayload.of(new BlockPos(1, 2, 3), 2, 1, sample);
        var decoded = roundTrip(EicasReadingsPayload.STREAM_CODEC, payload);
        assertEquals(payload.revision(), decoded.revision());
        assertEquals(payload.readings().get(0).get(0), decoded.readings().get(0).get(0));
        assertTrue(Double.isNaN(decoded.readings().get(0).get(1).value()));
        assertEquals(payload.cas(), decoded.cas());
        assertEquals(payload.gpws(), decoded.gpws());
        assertTrue(decoded.computer());
    }

    @Test
    void layoutRoundTripsWithItsRevision() {
        var payload = new EicasLayoutPayload(new BlockPos(1, 2, 3), 0, 1, layout());
        var decoded = roundTrip(EicasLayoutPayload.STREAM_CODEC, payload);
        assertEquals(layout().save().toString(), decoded.layout().save().toString());
        assertEquals(9, decoded.layout().revision());
    }

    @Test
    void requestEditResultAndActionRoundTrip() {
        var pos = new BlockPos(-4, 70, 9);
        var request = new EicasLayoutRequestPayload(pos, 1, 2, 7);
        assertEquals(request, roundTrip(EicasLayoutRequestPayload.STREAM_CODEC, request));
        var action = new EicasActionPayload(pos, 1, 2, EicasActionPayload.Action.MODE, 2);
        assertEquals(action, roundTrip(EicasActionPayload.STREAM_CODEC, action));
        var turn = new EicasActionPayload(pos, 1, 2, EicasActionPayload.Action.TURN, -1);
        assertEquals(turn, roundTrip(EicasActionPayload.STREAM_CODEC, turn));
        assertEquals(3, EicasActionPayload.Action.TURN.ordinal());
        var token = UUID.randomUUID();
        var edit = roundTrip(EicasEditPayload.STREAM_CODEC, new EicasEditPayload(pos, 1, 2, token, layout()));
        assertEquals(token, edit.token());
        var result = roundTrip(EicasEditResultPayload.STREAM_CODEC,
                new EicasEditResultPayload(pos, 1, 2, false, "too many pages", layout()));
        assertFalse(result.accepted());
        assertEquals("too many pages", result.reason());
    }

    @Test
    void screenPayloadCarriesTheTokenLimitsAndSources() {
        var token = UUID.randomUUID();
        var sources = List.of(
                new EicasScreenPayload.Source("probe:Fuel", "Fuel", "fluid", "ok", true, 1, 2, 3),
                new EicasScreenPayload.Source("stress:0,0,0", "", "stress", "ok", true, 0, 0, 0));
        var payload = new EicasScreenPayload(new BlockPos(5, 6, 7), 1, 0, token, layout(), 3, 2, 3, 2, "brass",
                new EicasScreenData.Limits(16, 4, 12), sources);
        var decoded = roundTrip(EicasScreenPayload.STREAM_CODEC, payload);
        assertEquals(token, decoded.token());
        assertEquals(sources, decoded.sources());
        assertEquals("brass", decoded.variant());
        assertEquals(new EicasScreenData.Limits(16, 4, 12), decoded.limits());
        assertEquals(3, decoded.slotsW());
    }

    @Test
    void sourceOptionsKeepTheKeyAndWhereTheSourceIs() {
        var options = EicasNetwork.sourceOptions(List.of(
                new SystemSource(com.radaeli.aeronauticsflybyinstruments.systems.SystemProbeBlockEntity.TYPE, "Fuel", 1, 2, 3, "ok", "fluid", 0.5f, 500, 1000, "mB", 0)));
        assertTrue(options.stream().anyMatch(option -> option.key().equals("probe:Fuel") && option.positioned()
                && option.x() == 1 && option.y() == 2 && option.z() == 3));
    }

    @Test
    void layoutRequestsAreLimitedToOnceASecondPerScreen() {
        var player = UUID.randomUUID();
        var pos = new BlockPos(900, 70, 900);
        var request = new EicasLayoutRequestPayload(pos, 0, 0, 1);
        assertTrue(EicasNetwork.allowRequest(player, request, 1000));
        assertFalse(EicasNetwork.allowRequest(player, request, 1010));
        assertTrue(EicasNetwork.allowRequest(player, new EicasLayoutRequestPayload(pos, 1, 0, 1), 1010));
        assertTrue(EicasNetwork.allowRequest(player, request, 1000 + EicasNetwork.LAYOUT_REQUEST_TICKS));
    }
}
