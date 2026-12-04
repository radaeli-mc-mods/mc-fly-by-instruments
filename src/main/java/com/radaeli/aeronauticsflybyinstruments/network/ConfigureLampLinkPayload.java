package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.Objects;
import java.util.UUID;

/** C2S update for a Lamp Module's Redstone Link receiver settings. */
public record ConfigureLampLinkPayload(BlockPos position, int column, int row, ItemStack first, ItemStack second,
                                       int minPower, String color, UUID interactionToken)
        implements CustomPacketPayload {
    public static final Type<ConfigureLampLinkPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "configure_lamp_link"));
    public static final StreamCodec<ByteBuf, ConfigureLampLinkPayload> STREAM_CODEC = StreamCodec.of(
            ConfigureLampLinkPayload::encode, ConfigureLampLinkPayload::decode);

    public ConfigureLampLinkPayload {
        position = position.immutable();
        first = first == null ? ItemStack.EMPTY : first.copyWithCount(1);
        second = second == null ? ItemStack.EMPTY : second.copyWithCount(1);
        minPower = Math.clamp(minPower, 1, 15);
        color = "red".equals(color) ? "red" : "amber";
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof ConfigureLampLinkPayload p
                && position.equals(p.position)
                && column == p.column
                && row == p.row
                && ItemStack.isSameItemSameComponents(first, p.first)
                && ItemStack.isSameItemSameComponents(second, p.second)
                && minPower == p.minPower
                && color.equals(p.color)
                && interactionToken.equals(p.interactionToken);
    }

    @Override
    public int hashCode() {
        return Objects.hash(position, column, row, minPower, color, interactionToken);
    }

    private static void encode(ByteBuf buf, ConfigureLampLinkPayload p) {
        FmsNetworkWire.writePosition(buf, p.position);
        buf.writeLong(p.interactionToken.getMostSignificantBits());
        buf.writeLong(p.interactionToken.getLeastSignificantBits());
        ByteBufCodecs.VAR_INT.encode(buf, p.column);
        ByteBufCodecs.VAR_INT.encode(buf, p.row);
        FrequencyWire.writeStackIdentity(buf, p.first);
        FrequencyWire.writeStackIdentity(buf, p.second);
        ByteBufCodecs.VAR_INT.encode(buf, p.minPower);
        ByteBufCodecs.STRING_UTF8.encode(buf, p.color);
    }

    private static ConfigureLampLinkPayload decode(ByteBuf buf) {
        var position = FmsNetworkWire.readPosition(buf);
        var token = new UUID(buf.readLong(), buf.readLong());
        return new ConfigureLampLinkPayload(position,
                ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                FrequencyWire.readStackIdentity(buf), FrequencyWire.readStackIdentity(buf),
                ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.STRING_UTF8.decode(buf), token);
    }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
