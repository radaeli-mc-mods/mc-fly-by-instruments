package com.radaeli.aeronauticsflybyinstruments.panel;

import com.radaeli.aeronauticsflybyinstruments.block.CopycatPart;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * What a Copycat Modular Table is dressed in: a material block for the rim and another for the top, each with the
 * item the player spent on it (given back when the part is cleared or the table is broken). Immutable; a part with no
 * material has a null state and an empty item. Normal tables hold {@link #EMPTY}.
 */
public record CopycatTableData(@Nullable BlockState rimMaterial, ItemStack rimItem,
                               @Nullable BlockState topMaterial, ItemStack topItem) {
    public static final CopycatTableData EMPTY = new CopycatTableData(null, ItemStack.EMPTY, null, ItemStack.EMPTY);
    static final String RIM = "CopycatRim", RIM_ITEM = "CopycatRimItem", TOP = "CopycatTop", TOP_ITEM = "CopycatTopItem";

    public CopycatTableData {
        if (rimMaterial == null) rimItem = ItemStack.EMPTY;
        if (topMaterial == null) topItem = ItemStack.EMPTY;
        // Stacks are mutable: keep private copies.
        rimItem = rimItem.copy();
        topItem = topItem.copy();
    }

    /** Copies: the data is immutable, stacks are not. */
    @Override
    public ItemStack rimItem() {
        return rimItem.copy();
    }

    @Override
    public ItemStack topItem() {
        return topItem.copy();
    }

    public boolean isEmpty() {
        return rimMaterial == null && topMaterial == null;
    }

    @Nullable
    public BlockState material(CopycatPart part) {
        return part == CopycatPart.RIM ? rimMaterial : topMaterial;
    }

    public ItemStack item(CopycatPart part) {
        return (part == CopycatPart.RIM ? rimItem : topItem).copy();
    }

    /** The same table with {@code part} dressed in {@code material} (null clears it), paid with {@code item}. */
    public CopycatTableData with(CopycatPart part, @Nullable BlockState material, ItemStack item) {
        return part == CopycatPart.RIM
                ? new CopycatTableData(material, item, topMaterial, topItem)
                : new CopycatTableData(rimMaterial, rimItem, material, item);
    }

    public CopycatTableData without(CopycatPart part) {
        return with(part, null, ItemStack.EMPTY);
    }

    /** The items of both parts, as given back when the table is broken. */
    public List<ItemStack> items() {
        var items = new ArrayList<ItemStack>(2);
        if (!rimItem.isEmpty()) items.add(rimItem.copy());
        if (!topItem.isEmpty()) items.add(topItem.copy());
        return items;
    }

    /** Writes the parts that have a material; an empty table writes nothing, so plain saves stay identical. */
    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        write(tag, RIM, RIM_ITEM, rimMaterial, rimItem, registries);
        write(tag, TOP, TOP_ITEM, topMaterial, topItem, registries);
    }

    private static void write(CompoundTag tag, String key, String itemKey, @Nullable BlockState material,
                              ItemStack item, HolderLookup.Provider registries) {
        if (material == null) return;
        tag.put(key, NbtUtils.writeBlockState(material));
        if (!item.isEmpty()) tag.put(itemKey, item.save(registries));
    }

    /** Reads what {@link #save} wrote. A block that no longer exists leaves its part undressed. */
    public static CopycatTableData load(CompoundTag tag, HolderLookup.Provider registries) {
        var rim = read(tag, RIM);
        var top = read(tag, TOP);
        return new CopycatTableData(rim, rim == null ? ItemStack.EMPTY : item(tag, RIM_ITEM, registries),
                top, top == null ? ItemStack.EMPTY : item(tag, TOP_ITEM, registries));
    }

    @Nullable
    private static BlockState read(CompoundTag tag, String key) {
        if (!tag.contains(key, Tag.TAG_COMPOUND)) return null;
        var state = NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), tag.getCompound(key));
        return state.isAir() ? null : state;
    }

    private static ItemStack item(CompoundTag tag, String key, HolderLookup.Provider registries) {
        return tag.contains(key, Tag.TAG_COMPOUND) ? ItemStack.parseOptional(registries, tag.getCompound(key))
                : ItemStack.EMPTY;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof CopycatTableData data && Objects.equals(rimMaterial, data.rimMaterial)
                && Objects.equals(topMaterial, data.topMaterial)
                && ItemStack.matches(rimItem, data.rimItem) && ItemStack.matches(topItem, data.topItem);
    }

    @Override
    public int hashCode() {
        return Objects.hash(rimMaterial, topMaterial, ItemStack.hashItemAndComponents(rimItem),
                ItemStack.hashItemAndComponents(topItem));
    }
}
