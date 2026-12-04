package com.radaeli.aeronauticsflybyinstruments.network;

import com.radaeli.aeronauticsflybyinstruments.sensor.SensorOutputConfig;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;

/** Compact wire codec for Create Link frequencies (item id + optional dyed RGB). */
public final class FrequencyWire {
    private FrequencyWire() {}

    public static void writeStackIdentity(ByteBuf buf, ItemStack stack) {
        String item = stack == null || stack.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        ByteBufCodecs.STRING_UTF8.encode(buf, item);
        var color = stack == null ? null : stack.get(DataComponents.DYED_COLOR);
        ByteBufCodecs.VAR_INT.encode(buf, color == null ? -1 : color.rgb());
    }

    public static ItemStack readStackIdentity(ByteBuf buf) {
        String item = ByteBufCodecs.STRING_UTF8.decode(buf);
        int color = ByteBufCodecs.VAR_INT.decode(buf);
        ResourceLocation id = ResourceLocation.tryParse(item);
        if (id == null || BuiltInRegistries.ITEM.getHolder(id).isEmpty()) return ItemStack.EMPTY;
        ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.getHolder(id).orElseThrow());
        if (color >= 0 && color <= 0xFFFFFF) stack.set(DataComponents.DYED_COLOR, new DyedItemColor(color, false));
        return stack;
    }

    public static void writePair(ByteBuf buf, SensorOutputConfig.FrequencyPair pair) {
        writeStackIdentity(buf, pair == null ? ItemStack.EMPTY : pair.first());
        writeStackIdentity(buf, pair == null ? ItemStack.EMPTY : pair.second());
    }

    public static SensorOutputConfig.FrequencyPair readPair(ByteBuf buf) {
        return new SensorOutputConfig.FrequencyPair(readStackIdentity(buf), readStackIdentity(buf));
    }
}
