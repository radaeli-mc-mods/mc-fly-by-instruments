package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelInputData;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

/** C2S update for configuring an input module (switch, button, dial). */
public record ConfigurePanelInputPayload(BlockPos position, int column, int row, PanelInputData data,
                                         UUID interactionToken) implements CustomPacketPayload {
    public static final Type<ConfigurePanelInputPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "configure_panel_input"));
    public static final StreamCodec<ByteBuf, ConfigurePanelInputPayload> STREAM_CODEC = StreamCodec.of(
            ConfigurePanelInputPayload::encode, ConfigurePanelInputPayload::decode);

    public ConfigurePanelInputPayload {
        position = position.immutable();
        data = data == null ? new PanelInputData() : data.copy();
    }

    private static void encode(ByteBuf buf, ConfigurePanelInputPayload p) {
        FmsNetworkWire.writePosition(buf, p.position);
        buf.writeLong(p.interactionToken.getMostSignificantBits());
        buf.writeLong(p.interactionToken.getLeastSignificantBits());
        ByteBufCodecs.VAR_INT.encode(buf, p.column);
        ByteBufCodecs.VAR_INT.encode(buf, p.row);
        PanelInputWire.encode(buf, p.data);
    }

    private static ConfigurePanelInputPayload decode(ByteBuf buf) {
        var position = FmsNetworkWire.readPosition(buf);
        var token = new UUID(buf.readLong(), buf.readLong());
        return new ConfigurePanelInputPayload(position,
                ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                PanelInputWire.decode(buf), token);
    }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
