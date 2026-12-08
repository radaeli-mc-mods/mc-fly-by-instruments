package com.radaeli.aeronauticsflybyinstruments.panel;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;

/**
 * One visual look of a module (see docs/module-variants.md). {@code number} is the value of the item predicate
 * {@code aeronautics_fly_by_instruments:variant} and never changes; {@code kind} says whether the look only swaps the
 * material of the housing ({@link Kind#FINISH}) or is another functional part ({@link Kind#SHAPE}).
 */
public record ModuleVariant(String id, int number, Kind kind) {
    public enum Kind { FINISH, SHAPE }

    public ModuleVariant {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("A variant needs an id");
    }

    /** Translation key of the name, the same in every module that offers the variant. */
    public String translationKey() {
        return "variant." + AeronauticsFlyByInstruments.MOD_ID + "." + id;
    }

    public boolean isDefault() { return ModuleVariants.DEFAULT.equals(id); }
}
