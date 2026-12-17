package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import com.radaeli.aeronauticsflybyinstruments.panel.NavDisplayData;
import com.radaeli.aeronauticsflybyinstruments.panel.NavDisplayFeed;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * The live feed of one Navigation Display, sent to the players tracking its table about ten times a second while it
 * changes, and once a second otherwise. The client smooths between samples. Angles are degrees clockwise from north;
 * NaN stands for a missing reading.
 *
 * @param column    origin cell of the module in its table (0-2)
 * @param status    {@link NavDisplayFeed.Status} ordinal
 * @param mode      {@link NavDisplayData.Mode} ordinal
 * @param waypoints the selected one first, then the nearest (at most {@link NavDisplayFeed#MAX_WAYPOINTS})
 * @param terrain   the terrain map packed in one number: bit 0 on, bits 1-2 the {@link NavDisplayFeed.TerrainSource}
 *                  ordinal, bits 3-4 the {@link NavDisplayFeed.TerrainAlert} ordinal ({@link #terrain(boolean,
 *                  NavDisplayFeed.TerrainSource, NavDisplayFeed.TerrainAlert)})
 */
public record NavDisplayPayload(BlockPos position, int column, int row, int status, int mode, boolean northUp,
                                int range, int cdiScale, float heading, List<Waypoint> waypoints, float course,
                                float crossTrack, float groundSpeed, float eta, int terrain)
        implements CustomPacketPayload {
    public static final Type<NavDisplayPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "nav_display"));

    /** Longest waypoint name on the wire (the FMS allows 32 characters). */
    static final int NAME_LIMIT = 64;

    /** One waypoint of the feed; the name is as typed in the FMS. */
    public record Waypoint(String name, float bearing, float distance, boolean active) {}

    public static final StreamCodec<ByteBuf, NavDisplayPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                BlockPos.STREAM_CODEC.encode(buf, payload.position);
                ByteBufCodecs.VAR_INT.encode(buf, payload.column);
                ByteBufCodecs.VAR_INT.encode(buf, payload.row);
                ByteBufCodecs.VAR_INT.encode(buf, payload.status);
                ByteBufCodecs.VAR_INT.encode(buf, payload.mode);
                ByteBufCodecs.BOOL.encode(buf, payload.northUp);
                ByteBufCodecs.VAR_INT.encode(buf, payload.range);
                ByteBufCodecs.VAR_INT.encode(buf, payload.cdiScale);
                ByteBufCodecs.FLOAT.encode(buf, payload.heading);
                ByteBufCodecs.VAR_INT.encode(buf, payload.waypoints.size());
                for (Waypoint waypoint : payload.waypoints) {
                    ByteBufCodecs.stringUtf8(NAME_LIMIT).encode(buf, waypoint.name);
                    ByteBufCodecs.FLOAT.encode(buf, waypoint.bearing);
                    ByteBufCodecs.FLOAT.encode(buf, waypoint.distance);
                    ByteBufCodecs.BOOL.encode(buf, waypoint.active);
                }
                ByteBufCodecs.FLOAT.encode(buf, payload.course);
                ByteBufCodecs.FLOAT.encode(buf, payload.crossTrack);
                ByteBufCodecs.FLOAT.encode(buf, payload.groundSpeed);
                ByteBufCodecs.FLOAT.encode(buf, payload.eta);
                ByteBufCodecs.VAR_INT.encode(buf, payload.terrain);
            },
            buf -> {
                BlockPos position = BlockPos.STREAM_CODEC.decode(buf);
                int column = ByteBufCodecs.VAR_INT.decode(buf), row = ByteBufCodecs.VAR_INT.decode(buf);
                int status = ByteBufCodecs.VAR_INT.decode(buf), mode = ByteBufCodecs.VAR_INT.decode(buf);
                boolean northUp = ByteBufCodecs.BOOL.decode(buf);
                int range = ByteBufCodecs.VAR_INT.decode(buf), cdiScale = ByteBufCodecs.VAR_INT.decode(buf);
                float heading = ByteBufCodecs.FLOAT.decode(buf);
                int count = ByteBufCodecs.VAR_INT.decode(buf);
                if (count < 0 || count > NavDisplayFeed.MAX_WAYPOINTS) {
                    throw new DecoderException("Navigation display waypoint count out of range: " + count);
                }
                List<Waypoint> waypoints = new ArrayList<>();
                for (int i = 0; i < count; i++) {
                    waypoints.add(new Waypoint(ByteBufCodecs.stringUtf8(NAME_LIMIT).decode(buf),
                            ByteBufCodecs.FLOAT.decode(buf), ByteBufCodecs.FLOAT.decode(buf),
                            ByteBufCodecs.BOOL.decode(buf)));
                }
                return new NavDisplayPayload(position, column, row, status, mode, northUp, range, cdiScale, heading,
                        waypoints, ByteBufCodecs.FLOAT.decode(buf), ByteBufCodecs.FLOAT.decode(buf),
                        ByteBufCodecs.FLOAT.decode(buf), ByteBufCodecs.FLOAT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf));
            });

    public NavDisplayPayload {
        position = position.immutable();
        waypoints = List.copyOf(waypoints);
    }

    public static NavDisplayPayload of(BlockPos position, int column, int row, NavDisplayFeed.Sample sample) {
        List<Waypoint> waypoints = new ArrayList<>();
        for (var waypoint : sample.waypoints()) {
            waypoints.add(new Waypoint(waypoint.name(), (float) waypoint.bearing(), (float) waypoint.distance(),
                    waypoint.active()));
        }
        return new NavDisplayPayload(position, column, row, sample.status().ordinal(), sample.mode().ordinal(),
                sample.northUp(), sample.range(), sample.cdiScale(), (float) sample.heading(), waypoints,
                (float) sample.course(), (float) sample.crossTrack(), (float) sample.groundSpeed(),
                (float) sample.eta(), terrain(sample.terrain(), sample.terrainSource(), sample.terrainAlert()));
    }

    /** Packs the terrain map's state into {@link #terrain}. */
    public static int terrain(boolean on, NavDisplayFeed.TerrainSource source, NavDisplayFeed.TerrainAlert alert) {
        return (on ? 1 : 0) | source.ordinal() << 1 | alert.ordinal() << 3;
    }

    public boolean terrainOn() { return (terrain & 1) != 0; }

    public NavDisplayFeed.TerrainSource terrainSource() { return NavDisplayFeed.TerrainSource.of(terrain >> 1 & 3); }

    public NavDisplayFeed.TerrainAlert terrainAlert() { return NavDisplayFeed.TerrainAlert.of(terrain >> 3 & 3); }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
