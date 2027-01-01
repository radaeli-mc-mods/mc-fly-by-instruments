package com.radaeli.aeronauticsflybyinstruments.io;

import com.simibubi.create.Create;
import com.simibubi.create.content.redstone.link.IRedstoneLinkable;
import com.simibubi.create.content.redstone.link.RedstoneLinkNetworkHandler.Frequency;
import net.createmod.catnip.data.Couple;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/** The port as a transmitter of Create's Redstone Link network, once two items name its frequency. */
final class PortLink implements IRedstoneLinkable {
    private final IoPortBlockEntity port;
    private Item first = Items.AIR;
    private Item second = Items.AIR;
    private int strength;
    private boolean joined;

    PortLink(IoPortBlockEntity port) {
        this.port = port;
    }

    boolean configured() {
        return first != Items.AIR || second != Items.AIR;
    }

    Item item(int slot) {
        return slot == 0 ? first : second;
    }

    void setItem(int slot, Item item) {
        if (item(slot) == item) return;
        leave();
        if (slot == 0) first = item;
        else second = item;
    }

    int strength() {
        return strength;
    }

    /** Only a signal above zero needs to be on the network. */
    void send(int value) {
        if (strength == value && joined == value > 0) return;
        strength = value;
        if (value <= 0 || !configured()) {
            leave();
        } else if (joined) {
            Create.REDSTONE_LINK_NETWORK_HANDLER.updateNetworkOf(port.getLevel(), this);
        } else {
            joined = true;
            Create.REDSTONE_LINK_NETWORK_HANDLER.addToNetwork(port.getLevel(), this);
        }
    }

    void leave() {
        Level level = port.getLevel();
        if (!joined || level == null || level.isClientSide) return;
        joined = false;
        Create.REDSTONE_LINK_NETWORK_HANDLER.removeFromNetwork(level, this);
    }

    void save(CompoundTag tag) {
        if (!configured()) return;
        tag.putString("LinkFirst", BuiltInRegistries.ITEM.getKey(first).toString());
        tag.putString("LinkSecond", BuiltInRegistries.ITEM.getKey(second).toString());
    }

    void load(CompoundTag tag) {
        first = item(tag.getString("LinkFirst"));
        second = item(tag.getString("LinkSecond"));
    }

    private static Item item(String id) {
        ResourceLocation key = id.isEmpty() ? null : ResourceLocation.tryParse(id);
        return key == null ? Items.AIR : BuiltInRegistries.ITEM.get(key);
    }

    @Override public int getTransmittedStrength() { return strength; }
    @Override public void setReceivedStrength(int power) { }
    @Override public boolean isListening() { return false; }
    @Override public boolean isAlive() { return joined && !port.isRemoved() && port.getLevel() != null; }
    @Override public BlockPos getLocation() { return port.getBlockPos(); }

    @Override
    public Couple<Frequency> getNetworkKey() {
        return Couple.create(Frequency.of(new ItemStack(first)), Frequency.of(new ItemStack(second)));
    }
}
