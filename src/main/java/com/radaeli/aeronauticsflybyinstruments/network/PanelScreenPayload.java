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

/**
 * Table screen state. General panel: {@code column == -1}, {@code litSummary} lists the lit lamps as
 * {@code type,column,row,indication,color} joined by {@code ;}. Module screen: its type, indication, volume,
 * and optional Lamp Redstone Link receiver settings.
 */
public record PanelScreenPayload(BlockPos position, int column, int row, String moduleType, String indication,
                                 int volume, String status, boolean muted, int moduleCount, int activeCount,
                                 String litSummary, java.util.UUID interactionToken,
                                 ItemStack linkFirst, ItemStack linkSecond, int linkMinPower,
                                 String linkColor) implements CustomPacketPayload {
    public static final Type<PanelScreenPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            AeronauticsFlyByInstruments.MOD_ID, "panel_screen"));
    public static final StreamCodec<ByteBuf, PanelScreenPayload> STREAM_CODEC = StreamCodec.of(
            PanelScreenPayload::encode, PanelScreenPayload::decode);

    public PanelScreenPayload(BlockPos position, int column, int row, String moduleType, String indication,
                              int volume, String status, boolean muted, int moduleCount, int activeCount,
                              String litSummary, java.util.UUID interactionToken) {
        this(position, column, row, moduleType, indication, volume, status, muted, moduleCount, activeCount,
                litSummary, interactionToken, ItemStack.EMPTY, ItemStack.EMPTY, 1, "amber");
    }

    public PanelScreenPayload {
        position = position.immutable();
        linkFirst = linkFirst == null ? ItemStack.EMPTY : linkFirst.copyWithCount(1);
        linkSecond = linkSecond == null ? ItemStack.EMPTY : linkSecond.copyWithCount(1);
        linkMinPower = Math.clamp(linkMinPower, 1, 15);
        linkColor = "red".equals(linkColor) ? "red" : "amber";
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof PanelScreenPayload p
                && position.equals(p.position)
                && column == p.column
                && row == p.row
                && moduleType.equals(p.moduleType)
                && indication.equals(p.indication)
                && volume == p.volume
                && status.equals(p.status)
                && muted == p.muted
                && moduleCount == p.moduleCount
                && activeCount == p.activeCount
                && litSummary.equals(p.litSummary)
                && interactionToken.equals(p.interactionToken)
                && ItemStack.isSameItemSameComponents(linkFirst, p.linkFirst)
                && ItemStack.isSameItemSameComponents(linkSecond, p.linkSecond)
                && linkMinPower == p.linkMinPower
                && linkColor.equals(p.linkColor);
    }

    @Override
    public int hashCode() {
        return Objects.hash(position, column, row, moduleType, indication, volume, status, muted,
                moduleCount, activeCount, litSummary, interactionToken, linkMinPower, linkColor);
    }

    private static void encode(ByteBuf buf, PanelScreenPayload p) {
        FmsNetworkWire.writePosition(buf, p.position);
        buf.writeLong(p.interactionToken.getMostSignificantBits());
        buf.writeLong(p.interactionToken.getLeastSignificantBits());
        ByteBufCodecs.VAR_INT.encode(buf, p.column); ByteBufCodecs.VAR_INT.encode(buf, p.row);
        ByteBufCodecs.STRING_UTF8.encode(buf, p.moduleType); ByteBufCodecs.STRING_UTF8.encode(buf, p.indication);
        ByteBufCodecs.VAR_INT.encode(buf, p.volume); ByteBufCodecs.STRING_UTF8.encode(buf, p.status);
        ByteBufCodecs.BOOL.encode(buf, p.muted); ByteBufCodecs.VAR_INT.encode(buf, p.moduleCount);
        ByteBufCodecs.VAR_INT.encode(buf, p.activeCount); ByteBufCodecs.STRING_UTF8.encode(buf, p.litSummary);
        FrequencyWire.writeStackIdentity(buf, p.linkFirst);
        FrequencyWire.writeStackIdentity(buf, p.linkSecond);
        ByteBufCodecs.VAR_INT.encode(buf, p.linkMinPower);
        ByteBufCodecs.STRING_UTF8.encode(buf, p.linkColor);
    }

    private static PanelScreenPayload decode(ByteBuf buf) {
        var position = FmsNetworkWire.readPosition(buf);
        var token = new java.util.UUID(buf.readLong(), buf.readLong());
        return new PanelScreenPayload(position, ByteBufCodecs.VAR_INT.decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.STRING_UTF8.decode(buf),
                ByteBufCodecs.STRING_UTF8.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                ByteBufCodecs.STRING_UTF8.decode(buf), ByteBufCodecs.BOOL.decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                ByteBufCodecs.STRING_UTF8.decode(buf), token,
                FrequencyWire.readStackIdentity(buf), FrequencyWire.readStackIdentity(buf),
                ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.STRING_UTF8.decode(buf));
    }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
