package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.panel.AttitudeIndicatorFeed.Link;
import com.radaeli.aeronauticsflybyinstruments.panel.NavDisplayData;
import com.radaeli.aeronauticsflybyinstruments.panel.NavDisplayFeed;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Wire format of the Navigation Display feed, screen and action. */
class NavDisplayPayloadTest {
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

    private static NavDisplayFeed.Sample sample() {
        return new NavDisplayFeed.Sample(NavDisplayFeed.Status.OK, Link.OK, Link.NONE, NavDisplayFeed.FmsState.OK,
                271.5, List.of(new NavDisplayFeed.Waypoint("Home", 12.5, 480, true),
                new NavDisplayFeed.Waypoint("Dock", 200, 90.25, false)), 8, -17.5, 12.25, 39,
                NavDisplayData.Mode.ARC, true, 1000, 10);
    }

    @Test
    void theFeedRoundTrips() {
        var payload = NavDisplayPayload.of(new BlockPos(4, -60, 12), 1, 2, sample());
        var decoded = roundTrip(NavDisplayPayload.STREAM_CODEC, payload);
        assertEquals(payload, decoded);
        assertEquals(NavDisplayFeed.Status.OK.ordinal(), decoded.status());
        assertEquals(NavDisplayData.Mode.ARC.ordinal(), decoded.mode());
        assertTrue(decoded.northUp());
        assertEquals(1000, decoded.range());
        assertEquals(10, decoded.cdiScale());
        assertEquals(271.5f, decoded.heading());
        assertEquals(2, decoded.waypoints().size());
        assertEquals(new NavDisplayPayload.Waypoint("Home", 12.5f, 480f, true), decoded.waypoints().get(0));
        assertEquals(-17.5f, decoded.crossTrack());
        assertEquals(39f, decoded.eta());
    }

    @Test
    void missingReadingsTravelAsNaN() {
        var sample = new NavDisplayFeed.Sample(NavDisplayFeed.Status.NO_DATA, Link.NONE, Link.NONE,
                NavDisplayFeed.FmsState.NONE, 0, List.of(), Double.NaN, Double.NaN, Double.NaN, Double.NaN,
                NavDisplayData.Mode.ROSE, false, 500, 25);
        var decoded = roundTrip(NavDisplayPayload.STREAM_CODEC, NavDisplayPayload.of(BlockPos.ZERO, 0, 0, sample));
        assertTrue(Float.isNaN(decoded.course()) && Float.isNaN(decoded.crossTrack()));
        assertTrue(Float.isNaN(decoded.groundSpeed()) && Float.isNaN(decoded.eta()));
        assertTrue(decoded.waypoints().isEmpty());
        assertEquals(NavDisplayFeed.Status.NO_DATA.ordinal(), decoded.status());
    }

    @Test
    void aFeedWithTooManyWaypointsIsRefused() {
        var buffer = Unpooled.buffer();
        try {
            BlockPos.STREAM_CODEC.encode(buffer, BlockPos.ZERO);
            for (int i = 0; i < 2; i++) buffer.writeByte(0);
            buffer.writeByte(0);
            buffer.writeByte(0);
            buffer.writeBoolean(false);
            net.minecraft.network.VarInt.write(buffer, 500);
            net.minecraft.network.VarInt.write(buffer, 25);
            buffer.writeFloat(0);
            net.minecraft.network.VarInt.write(buffer, NavDisplayFeed.MAX_WAYPOINTS + 1);
            assertThrows(RuntimeException.class, () -> NavDisplayPayload.STREAM_CODEC.decode(buffer));
        } finally {
            buffer.release();
        }
    }

    @Test
    void theActionRoundTripsWithAndWithoutAnFms() {
        var token = UUID.randomUUID();
        var plain = new NavDisplayActionPayload(new BlockPos(1, 2, 3), 2, 1, token, "range", 1000, Optional.empty());
        assertEquals(plain, roundTrip(NavDisplayActionPayload.STREAM_CODEC, plain));
        var linked = new NavDisplayActionPayload(new BlockPos(1, 2, 3), 0, 0, token, "fms", 0,
                Optional.of(UUID.randomUUID()));
        assertEquals(linked, roundTrip(NavDisplayActionPayload.STREAM_CODEC, linked));
    }

    @Test
    void theScreenRoundTripsAndCarriesTheSettingsAndTheChoices() {
        var fms = UUID.randomUUID();
        var data = new NavDisplayData();
        data.setMode(NavDisplayData.Mode.ARC);
        data.setRange(250);
        data.setFmsLink(fms);
        var payload = NavDisplayNetwork.screen(new BlockPos(7, 8, 9), 1, 1, data, UUID.randomUUID(), "brass", sample(),
                List.of(new ModularTableBlockEntity.NavFmsChoice(fms, new BlockPos(7, 8, 9), 0, 0, "Home", true),
                        new ModularTableBlockEntity.NavFmsChoice(UUID.randomUUID(), new BlockPos(1, 1, 1), 2, 0, "", false)));
        var decoded = roundTrip(NavDisplayScreenPayload.STREAM_CODEC, payload);
        assertEquals(payload, decoded);
        assertEquals("ok", decoded.status());
        assertEquals("ok", decoded.fms());
        assertEquals("arc", decoded.mode());
        assertEquals("heading_up", decoded.orientation());
        assertEquals(250, decoded.range());
        assertEquals("Home", decoded.waypoint());
        assertEquals(480, decoded.distance(), 1e-9);
        assertEquals(fms, decoded.fmsLink().orElseThrow());
        assertEquals(2, decoded.choices().size());
        assertEquals("brass", decoded.variant());
        assertFalse(decoded.terrainOn());
        assertEquals(NavDisplayFeed.TerrainSource.NONE, decoded.terrainSource());
    }

    @Test
    void theTerrainMapTravelsInTheFeedAndTheScreen() {
        var sample = sample().withTerrain(NavDisplayFeed.TerrainSource.ADVANCED, NavDisplayFeed.TerrainAlert.WARNING);
        var data = new NavDisplayData();
        data.setTerrain(true);
        sample = sample.withSettings(data);
        var decoded = roundTrip(NavDisplayPayload.STREAM_CODEC, NavDisplayPayload.of(BlockPos.ZERO, 0, 0, sample));
        assertTrue(decoded.terrainOn());
        assertEquals(NavDisplayFeed.TerrainSource.ADVANCED, decoded.terrainSource());
        assertEquals(NavDisplayFeed.TerrainAlert.WARNING, decoded.terrainAlert());
        for (var source : NavDisplayFeed.TerrainSource.values()) {
            for (var alert : NavDisplayFeed.TerrainAlert.values()) {
                for (boolean on : new boolean[]{false, true}) {
                    var packed = new NavDisplayPayload(BlockPos.ZERO, 0, 0, 0, 0, false, 500, 25, 0, List.of(), 0, 0,
                            0, 0, NavDisplayPayload.terrain(on, source, alert));
                    assertEquals(on, packed.terrainOn());
                    assertEquals(source, packed.terrainSource());
                    assertEquals(alert, packed.terrainAlert());
                }
            }
        }
        var screen = roundTrip(NavDisplayScreenPayload.STREAM_CODEC, NavDisplayNetwork.screen(BlockPos.ZERO, 0, 0, data,
                UUID.randomUUID(), "andesite", sample, List.of()));
        assertTrue(screen.terrainOn());
        assertEquals(NavDisplayFeed.TerrainSource.ADVANCED, screen.terrainSource());
    }
}
