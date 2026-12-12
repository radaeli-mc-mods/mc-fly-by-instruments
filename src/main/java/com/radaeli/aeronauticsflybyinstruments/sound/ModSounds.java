package com.radaeli.aeronauticsflybyinstruments.sound;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.EnumMap;
import java.util.Map;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, AeronauticsFlyByInstruments.MOD_ID);
    public static final DeferredHolder<SoundEvent, SoundEvent> BUZZER = register("buzzer");
    /** One sound event per callout, {@code callout.<id>}; sounds.json maps each to its audio (docs/callout-audio.md). */
    private static final Map<Callout, DeferredHolder<SoundEvent, SoundEvent>> CALLOUTS = new EnumMap<>(Callout.class);

    static {
        for (Callout callout : Callout.values()) CALLOUTS.put(callout, register(callout.soundPath()));
    }

    private static DeferredHolder<SoundEvent, SoundEvent> register(String path) {
        return SOUNDS.register(path, () -> SoundEvent.createVariableRangeEvent(
                ResourceLocation.fromNamespaceAndPath(AeronauticsFlyByInstruments.MOD_ID, path)));
    }

    public static DeferredHolder<SoundEvent, SoundEvent> callout(Callout callout) {
        return CALLOUTS.get(callout);
    }

    private ModSounds() { }
}
