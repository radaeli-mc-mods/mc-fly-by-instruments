package com.radaeli.aeronauticsflybyinstruments.mixin;

import com.radaeli.aeronauticsflybyinstruments.client.TiltPickingHook;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * After every pick (each frame and each client tick, before the clicks are handled) a tilted table nearer than what
 * the game hit takes the pick: see {@code TiltPicking}.
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererPickMixin {
    @Inject(method = "pick(F)V", at = @At("TAIL"))
    private void aeronauticsFlyByInstruments$pickTiltedTables(float partialTick, CallbackInfo callback) {
        TiltPickingHook.afterPick(partialTick);
    }
}
