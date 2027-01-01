package com.radaeli.aeronauticsflybyinstruments.mixin;

import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The limits a block gives the value a player scrolls on it. */
@Mixin(ScrollValueBehaviour.class)
public interface ScrollValueAccessor {
    @Accessor("min") int aeronauticsFlyByInstruments$min();
    @Accessor("max") int aeronauticsFlyByInstruments$max();
}
