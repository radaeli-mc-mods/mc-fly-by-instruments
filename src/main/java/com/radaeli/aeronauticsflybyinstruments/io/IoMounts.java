package com.radaeli.aeronauticsflybyinstruments.io;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;
import org.jetbrains.annotations.Nullable;

/** Where an I/O Port can sit: on a catalogued block as its {@link IoMountData} says, else flat on any full face. */
public final class IoMounts {
    /** Deepest a port sinks into its host, in pixels; the range of the block's depth property. */
    public static final int MAX_DEPTH = 5;

    public static final DataMapType<Block, IoMountData> TYPE = DataMapType
            .builder(ResourceLocation.fromNamespaceAndPath(AeronauticsFlyByInstruments.MOD_ID, "io_mount"),
                    Registries.BLOCK, IoMountData.CODEC)
            .synced(IoMountData.CODEC, false)
            .build();

    /** How deep the port sinks and which way it shifts within the face (null: centred). */
    public record Mount(int depth, @Nullable Direction shift) {
        public static final Mount FLAT = new Mount(0, null);

        /** A table entry ("3", "4d"); null for "x" or anything unreadable. */
        @Nullable
        static Mount parse(String entry) {
            if (entry == null || entry.isEmpty() || !Character.isDigit(entry.charAt(0))) return null;
            int depth = Math.min(MAX_DEPTH, entry.charAt(0) - '0');
            if (entry.length() == 1) return new Mount(depth, null);
            for (Direction direction : Direction.values()) {
                if (direction.getName().charAt(0) == entry.charAt(1)) return new Mount(depth, direction);
            }
            return null;
        }
    }

    private IoMounts() {
    }

    public static void register(RegisterDataMapTypesEvent event) {
        event.register(TYPE);
    }

    @Nullable
    public static IoMountData data(BlockState host) {
        return host.getBlockHolder().getData(TYPE);
    }

    /**
     * The seat of a port on {@code face} of the host, or null when a port cannot go there: a moving part of a catalogued
     * block, or a face of any other block that is not full.
     */
    @Nullable
    public static Mount find(BlockGetter level, BlockPos hostPos, BlockState host, Direction face) {
        IoMountData data = data(host);
        if (data != null) {
            String entry = data.entry(host, face);
            if (entry != null) return Mount.parse(entry);
        }
        return fullFace(level, hostPos, host, face) ? Mount.FLAT : null;
    }

    /**
     * Whether a port already placed may stay: catalogued blocks keep it whatever their state does (a lever moves, a
     * door opens), any other block while the face is full.
     */
    public static boolean holds(BlockGetter level, BlockPos hostPos, BlockState host, Direction face) {
        return data(host) != null || fullFace(level, hostPos, host, face);
    }

    private static boolean fullFace(BlockGetter level, BlockPos pos, BlockState state, Direction face) {
        return !state.isAir() && Block.isFaceFull(state.getBlockSupportShape(level, pos), face);
    }
}
