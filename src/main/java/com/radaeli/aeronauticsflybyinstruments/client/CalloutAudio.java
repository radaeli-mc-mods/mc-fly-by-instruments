package com.radaeli.aeronauticsflybyinstruments.client;

import com.radaeli.aeronauticsflybyinstruments.network.CalloutPlayPayload;
import com.radaeli.aeronauticsflybyinstruments.network.CalloutStopPayload;
import com.radaeli.aeronauticsflybyinstruments.panel.ModularTableBlockEntity;
import com.radaeli.aeronauticsflybyinstruments.panel.PanelSpatial;
import com.radaeli.aeronauticsflybyinstruments.sound.Callout;
import com.radaeli.aeronauticsflybyinstruments.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * Plays the callouts the server sends, one at a time: a new one replaces the one playing. The voice sits on the
 * Aural Warning Module and follows its table every tick, so it stays on the panel of a moving aircraft. As for the
 * buzzer, loudness comes from the player's own world position (volume and range of the module), never from the
 * camera, while the world coordinates keep the direction and the subtitle.
 */
public final class CalloutAudio {
    private CalloutAudio() {}

    private static Voice current;

    public static void play(CalloutPlayPayload payload) {
        var callout = Callout.byId(payload.callout()).orElse(null);
        var minecraft = Minecraft.getInstance();
        if (callout == null || minecraft.level == null) return;
        stopCurrent();
        current = new Voice(callout, payload);
        if (current.locate()) minecraft.getSoundManager().play(current);
        else current = null;
    }

    public static void stop(CalloutStopPayload payload) {
        if (current != null && current.utterance == payload.utterance()) stopCurrent();
    }

    private static void stopCurrent() {
        if (current != null) Minecraft.getInstance().getSoundManager().stop(current);
        current = null;
    }

    /** True while the module at {@code column}/{@code row} of the table at {@code table} is speaking (its LED is lit). */
    public static boolean isSpeaking(BlockPos table, int column, int row) {
        var voice = current;
        return voice != null && voice.column == column && voice.row == row && voice.table.equals(table)
                && Minecraft.getInstance().getSoundManager().isActive(voice);
    }

    /** Gain at {@code distance} blocks from a module at {@code volume} percent heard up to {@code range} blocks. */
    static float gain(int volume, int range, double distance) {
        if (volume <= 0 || range <= 0 || !Double.isFinite(distance) || distance < 0 || distance >= range) return 0;
        return (float) (Math.min(volume, 100) / 100.0 * (1.0 - distance / range));
    }

    private static final class Voice extends AbstractTickableSoundInstance {
        private final BlockPos table;
        private final int column, row, volumePercent, range, utterance;

        Voice(Callout callout, CalloutPlayPayload payload) {
            super(ModSounds.callout(callout).get(), SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
            this.table = payload.position();
            this.column = payload.column();
            this.row = payload.row();
            this.volumePercent = payload.volume();
            this.range = payload.range();
            this.utterance = payload.utterance();
            this.attenuation = Attenuation.NONE;
            this.relative = false;
            this.looping = false;
        }

        /** Moves the voice to the module and sets its gain for the player; false once the module is gone. */
        boolean locate() {
            var minecraft = Minecraft.getInstance();
            if (minecraft.level == null || minecraft.player == null
                    || !(minecraft.level.getBlockEntity(table) instanceof ModularTableBlockEntity owner)) return false;
            var module = owner.grid().at(column, row)
                    .filter(found -> found.type().equals(ModularTableBlockEntity.AURAL_WARNING)).orElse(null);
            if (module == null) return false;
            Vec3 source = PanelSpatial.moduleWorldPosition(owner, module);
            x = source.x;
            y = source.y;
            z = source.z;
            volume = gain(volumePercent, range, PanelSpatial.entityWorldPosition(minecraft.player).distanceTo(source));
            return true;
        }

        /** The player may step out of range and back in during the word: keep the channel. */
        @Override
        public boolean canStartSilent() { return true; }

        @Override
        public void tick() {
            if (!locate()) stop();
        }
    }
}
