package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import io.netty.buffer.ByteBuf;
import java.util.UUID;

/**
 * The player picked another look for an installed module. {@code ownerPos} is the table that owns the module,
 * {@code localColumn}/{@code localRow} any cell of it in that table's own frame (the screen payloads carry them), and
 * {@code moduleToken} the installation token the screen was opened with.
 */
public record SetModuleVariantPayload(BlockPos ownerPos, int localColumn, int localRow, String variant,
                                      UUID moduleToken) implements CustomPacketPayload {
    /** Longest variant id accepted on the wire. */
    public static final int MAX_ID = 32;
    public static final Type<SetModuleVariantPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "set_module_variant"));
    public static final StreamCodec<ByteBuf, SetModuleVariantPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, SetModuleVariantPayload::ownerPos,
            ByteBufCodecs.VAR_INT, SetModuleVariantPayload::localColumn,
            ByteBufCodecs.VAR_INT, SetModuleVariantPayload::localRow,
            ByteBufCodecs.stringUtf8(MAX_ID), SetModuleVariantPayload::variant,
            UUIDUtil.STREAM_CODEC, SetModuleVariantPayload::moduleToken,
            SetModuleVariantPayload::new);

    public SetModuleVariantPayload {
        ownerPos = ownerPos.immutable();
    }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
