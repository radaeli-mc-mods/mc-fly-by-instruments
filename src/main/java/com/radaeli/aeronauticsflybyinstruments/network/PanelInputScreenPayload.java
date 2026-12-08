package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import com.radaeli.aeronauticsflybyinstruments.panel.ModuleVariants;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelInputData;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

/**
 * S2C state for configuring an input module (switch, button, dial). {@code position}/{@code column}/{@code row} are
 * in the panel frame of the table clicked; {@code ownerPos}/{@code localColumn}/{@code localRow} locate the module in
 * the table that owns it, which is what {@link SetModuleVariantPayload} addresses.
 */
public record PanelInputScreenPayload(BlockPos position, int column, int row, String moduleType,
                                      PanelInputData data, boolean buttonPressed, UUID interactionToken,
                                      String variant, BlockPos ownerPos, int localColumn, int localRow)
        implements CustomPacketPayload {
    public static final Type<PanelInputScreenPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "panel_input_screen"));
    public static final StreamCodec<ByteBuf, PanelInputScreenPayload> STREAM_CODEC = StreamCodec.of(
            PanelInputScreenPayload::encode, PanelInputScreenPayload::decode);

    public PanelInputScreenPayload(BlockPos position, int column, int row, String moduleType,
                                   PanelInputData data, boolean buttonPressed, UUID interactionToken) {
        this(position, column, row, moduleType, data, buttonPressed, interactionToken, ModuleVariants.DEFAULT,
                position, column, row);
    }

    public PanelInputScreenPayload {
        position = position.immutable();
        data = data == null ? new PanelInputData() : data.copy();
        variant = variant == null || variant.isEmpty() ? ModuleVariants.DEFAULT : variant;
        ownerPos = (ownerPos == null ? position : ownerPos).immutable();
    }

    private static void encode(ByteBuf buf, PanelInputScreenPayload p) {
        FmsNetworkWire.writePosition(buf, p.position);
        buf.writeLong(p.interactionToken.getMostSignificantBits());
        buf.writeLong(p.interactionToken.getLeastSignificantBits());
        ByteBufCodecs.VAR_INT.encode(buf, p.column);
        ByteBufCodecs.VAR_INT.encode(buf, p.row);
        ByteBufCodecs.STRING_UTF8.encode(buf, p.moduleType);
        PanelInputWire.encode(buf, p.data);
        ByteBufCodecs.BOOL.encode(buf, p.buttonPressed);
        ByteBufCodecs.stringUtf8(SetModuleVariantPayload.MAX_ID).encode(buf, p.variant);
        FmsNetworkWire.writePosition(buf, p.ownerPos);
        ByteBufCodecs.VAR_INT.encode(buf, p.localColumn);
        ByteBufCodecs.VAR_INT.encode(buf, p.localRow);
    }

    private static PanelInputScreenPayload decode(ByteBuf buf) {
        var position = FmsNetworkWire.readPosition(buf);
        var token = new UUID(buf.readLong(), buf.readLong());
        return new PanelInputScreenPayload(position,
                ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                ByteBufCodecs.STRING_UTF8.decode(buf), PanelInputWire.decode(buf),
                ByteBufCodecs.BOOL.decode(buf), token,
                ByteBufCodecs.stringUtf8(SetModuleVariantPayload.MAX_ID).decode(buf),
                FmsNetworkWire.readPosition(buf), ByteBufCodecs.VAR_INT.decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf));
    }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
