package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.panel.PanelInputData;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;

/** Wire codec for {@link PanelInputData}. */
final class PanelInputWire {
    private PanelInputWire() {}

    static void encode(ByteBuf buf, PanelInputData data) {
        FrequencyWire.writePair(buf, data.frequencies());
        ByteBufCodecs.STRING_UTF8.encode(buf, data.switchAction().name());
        ByteBufCodecs.BOOL.encode(buf, data.switchOn());
        ByteBufCodecs.BOOL.encode(buf, data.inverted());
        ByteBufCodecs.STRING_UTF8.encode(buf, data.gpwsTarget());
        ByteBufCodecs.STRING_UTF8.encode(buf, data.buttonAction().name());
        ByteBufCodecs.VAR_INT.encode(buf, data.pulseTicks());
        ByteBufCodecs.STRING_UTF8.encode(buf, data.dialAction().name());
        ByteBufCodecs.VAR_INT.encode(buf, data.dialSteps());
        ByteBufCodecs.VAR_INT.encode(buf, data.dialValue());
    }

    static PanelInputData decode(ByteBuf buf) {
        PanelInputData data = new PanelInputData();
        data.setFrequencies(FrequencyWire.readPair(buf));
        try { data.setSwitchAction(PanelInputData.SwitchAction.valueOf(ByteBufCodecs.STRING_UTF8.decode(buf))); }
        catch (IllegalArgumentException ignored) {}
        data.setSwitchOn(ByteBufCodecs.BOOL.decode(buf));
        data.setInverted(ByteBufCodecs.BOOL.decode(buf));
        data.setGpwsTarget(ByteBufCodecs.STRING_UTF8.decode(buf));
        try { data.setButtonAction(PanelInputData.ButtonAction.valueOf(ByteBufCodecs.STRING_UTF8.decode(buf))); }
        catch (IllegalArgumentException ignored) {}
        data.setPulseTicks(ByteBufCodecs.VAR_INT.decode(buf));
        try { data.setDialAction(PanelInputData.DialAction.valueOf(ByteBufCodecs.STRING_UTF8.decode(buf))); }
        catch (IllegalArgumentException ignored) {}
        data.setDialSteps(ByteBufCodecs.VAR_INT.decode(buf));
        data.setDialValue(ByteBufCodecs.VAR_INT.decode(buf));
        return data;
    }
}
