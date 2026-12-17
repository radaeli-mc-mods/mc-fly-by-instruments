package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import com.radaeli.aeronauticsflybyinstruments.panel.ModuleVariants;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Server state of one Navigation Display for its screen, sent when it opens and after each change. {@code position}
 * is the table that owns the module and {@code column}/{@code row} its origin cell in that table.
 *
 * @param status      {@code ok} or {@code no_data} (no heading)
 * @param attitude    state of the Attitude Reference Unit link: {@code ok}, {@code no_network}, {@code none},
 *                    {@code other_vessel} or {@code stale}
 * @param velocity    the same for the Velocity Sensor
 * @param fms         state of the FMS: {@code ok}, {@code none} or {@code missing} (the linked one is gone)
 * @param heading     degrees clockwise from north
 * @param mode        {@code rose} or {@code arc}
 * @param orientation {@code heading_up} or {@code north_up}
 * @param range       map range in blocks
 * @param cdiScale    blocks per dot of the deviation bar
 * @param displayMode {@code auto}, {@code day} or {@code night}
 * @param waypoint    name of the selected waypoint, empty without one; {@code distance}, {@code groundSpeed},
 *                    {@code eta} and {@code crossTrack} are NaN when unknown
 * @param fmsLink     the FMS the display is linked to, empty for automatic
 * @param choices     the FMS modules it could follow
 * @param variant     the module's visual variant; {@code position}/{@code column}/{@code row} and
 *                    {@code interactionToken} are what SetModuleVariantPayload addresses
 * @param terrain     the terrain map: on, source and alert, packed as {@link NavDisplayPayload#terrain}
 */
public record NavDisplayScreenPayload(BlockPos position, int column, int row, UUID interactionToken, String status,
                                      String attitude, String velocity, String fms, double heading, String mode,
                                      String orientation, int range, int cdiScale, String displayMode,
                                      String waypoint, double distance, double groundSpeed, double eta,
                                      double crossTrack, Optional<UUID> fmsLink, List<Choice> choices, String variant,
                                      int terrain)
        implements CustomPacketPayload {
    public static final Type<NavDisplayScreenPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "nav_display_screen"));
    static final int MAX_CHOICES = 32;

    /** An FMS module the display can follow: its identity, where it is and the waypoint it has selected. */
    public record Choice(UUID id, BlockPos table, int column, int row, String waypoint, boolean onPanel) {
        public Choice {
            table = table.immutable();
        }
    }

    public static final StreamCodec<ByteBuf, NavDisplayScreenPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                BlockPos.STREAM_CODEC.encode(buf, payload.position);
                ByteBufCodecs.VAR_INT.encode(buf, payload.column);
                ByteBufCodecs.VAR_INT.encode(buf, payload.row);
                UUIDUtil.STREAM_CODEC.encode(buf, payload.interactionToken);
                ByteBufCodecs.STRING_UTF8.encode(buf, payload.status);
                ByteBufCodecs.STRING_UTF8.encode(buf, payload.attitude);
                ByteBufCodecs.STRING_UTF8.encode(buf, payload.velocity);
                ByteBufCodecs.STRING_UTF8.encode(buf, payload.fms);
                ByteBufCodecs.DOUBLE.encode(buf, payload.heading);
                ByteBufCodecs.STRING_UTF8.encode(buf, payload.mode);
                ByteBufCodecs.STRING_UTF8.encode(buf, payload.orientation);
                ByteBufCodecs.VAR_INT.encode(buf, payload.range);
                ByteBufCodecs.VAR_INT.encode(buf, payload.cdiScale);
                ByteBufCodecs.STRING_UTF8.encode(buf, payload.displayMode);
                ByteBufCodecs.STRING_UTF8.encode(buf, payload.waypoint);
                ByteBufCodecs.DOUBLE.encode(buf, payload.distance);
                ByteBufCodecs.DOUBLE.encode(buf, payload.groundSpeed);
                ByteBufCodecs.DOUBLE.encode(buf, payload.eta);
                ByteBufCodecs.DOUBLE.encode(buf, payload.crossTrack);
                ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC).encode(buf, payload.fmsLink);
                ByteBufCodecs.VAR_INT.encode(buf, payload.choices.size());
                for (Choice choice : payload.choices) {
                    UUIDUtil.STREAM_CODEC.encode(buf, choice.id);
                    BlockPos.STREAM_CODEC.encode(buf, choice.table);
                    ByteBufCodecs.VAR_INT.encode(buf, choice.column);
                    ByteBufCodecs.VAR_INT.encode(buf, choice.row);
                    ByteBufCodecs.STRING_UTF8.encode(buf, choice.waypoint);
                    ByteBufCodecs.BOOL.encode(buf, choice.onPanel);
                }
                ByteBufCodecs.stringUtf8(SetModuleVariantPayload.MAX_ID).encode(buf, payload.variant);
                ByteBufCodecs.VAR_INT.encode(buf, payload.terrain);
            },
            buf -> {
                BlockPos position = BlockPos.STREAM_CODEC.decode(buf);
                int column = ByteBufCodecs.VAR_INT.decode(buf), row = ByteBufCodecs.VAR_INT.decode(buf);
                UUID token = UUIDUtil.STREAM_CODEC.decode(buf);
                String status = ByteBufCodecs.STRING_UTF8.decode(buf), attitude = ByteBufCodecs.STRING_UTF8.decode(buf);
                String velocity = ByteBufCodecs.STRING_UTF8.decode(buf), fms = ByteBufCodecs.STRING_UTF8.decode(buf);
                double heading = ByteBufCodecs.DOUBLE.decode(buf);
                String mode = ByteBufCodecs.STRING_UTF8.decode(buf), orientation = ByteBufCodecs.STRING_UTF8.decode(buf);
                int range = ByteBufCodecs.VAR_INT.decode(buf), cdiScale = ByteBufCodecs.VAR_INT.decode(buf);
                String displayMode = ByteBufCodecs.STRING_UTF8.decode(buf), waypoint = ByteBufCodecs.STRING_UTF8.decode(buf);
                double distance = ByteBufCodecs.DOUBLE.decode(buf), groundSpeed = ByteBufCodecs.DOUBLE.decode(buf);
                double eta = ByteBufCodecs.DOUBLE.decode(buf), crossTrack = ByteBufCodecs.DOUBLE.decode(buf);
                Optional<UUID> link = ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC).decode(buf);
                int count = ByteBufCodecs.VAR_INT.decode(buf);
                if (count < 0 || count > MAX_CHOICES) throw new DecoderException("Too many FMS choices: " + count);
                List<Choice> choices = new ArrayList<>();
                for (int i = 0; i < count; i++) {
                    choices.add(new Choice(UUIDUtil.STREAM_CODEC.decode(buf), BlockPos.STREAM_CODEC.decode(buf),
                            ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                            ByteBufCodecs.STRING_UTF8.decode(buf), ByteBufCodecs.BOOL.decode(buf)));
                }
                return new NavDisplayScreenPayload(position, column, row, token, status, attitude, velocity, fms,
                        heading, mode, orientation, range, cdiScale, displayMode, waypoint, distance, groundSpeed,
                        eta, crossTrack, link, choices, ByteBufCodecs.stringUtf8(SetModuleVariantPayload.MAX_ID)
                        .decode(buf), ByteBufCodecs.VAR_INT.decode(buf));
            });

    public NavDisplayScreenPayload {
        position = position.immutable();
        fmsLink = fmsLink == null ? Optional.empty() : fmsLink;
        choices = List.copyOf(choices);
        variant = variant == null || variant.isEmpty() ? ModuleVariants.DEFAULT : variant;
    }

    public boolean terrainOn() { return (terrain & 1) != 0; }

    public com.radaeli.aeronauticsflybyinstruments.panel.NavDisplayFeed.TerrainSource terrainSource() {
        return com.radaeli.aeronauticsflybyinstruments.panel.NavDisplayFeed.TerrainSource.of(terrain >> 1 & 3);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
