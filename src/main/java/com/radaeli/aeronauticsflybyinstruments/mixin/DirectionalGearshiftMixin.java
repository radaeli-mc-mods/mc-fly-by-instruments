package com.radaeli.aeronauticsflybyinstruments.mixin;

import com.radaeli.aeronauticsflybyinstruments.io.command.DirectOverrides;
import dev.simulated_team.simulated.content.blocks.directional_gearshift.DirectionalGearshiftBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lets an I/O Port choose the way the gearshift turns from any side. */
@Mixin(DirectionalGearshiftBlock.class)
public abstract class DirectionalGearshiftMixin implements DirectOverrides.Target {
    @Inject(method = "getPoweredState", at = @At("RETURN"), cancellable = true)
    private void aeronauticsFlyByInstruments$direction(Level level, BlockState state, BlockPos pos,
                                                       CallbackInfoReturnable<BlockState> callback) {
        Double direction = DirectOverrides.get(level, pos, "direction");
        if (direction == null) return;
        callback.setReturnValue(callback.getReturnValue()
                .setValue(DirectionalGearshiftBlock.LEFT_POWERED, direction <= -0.5)
                .setValue(DirectionalGearshiftBlock.RIGHT_POWERED, direction >= 0.5));
    }
}
