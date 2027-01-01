package com.radaeli.aeronauticsflybyinstruments.mixin;

import com.radaeli.aeronauticsflybyinstruments.io.command.DirectOverrides;
import dev.simulated_team.simulated.content.blocks.redstone.redstone_inductor.RedstoneInductorBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DiodeBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lets an I/O Port set the input of the inductor from any side. */
@Mixin(RedstoneInductorBlock.class)
public abstract class RedstoneInductorMixin extends DiodeBlock implements DirectOverrides.Target {
    private RedstoneInductorMixin(Properties properties) {
        super(properties);
    }

    @Inject(method = "getBackSignal", at = @At("HEAD"), cancellable = true)
    private void aeronauticsFlyByInstruments$input(Level level, BlockPos pos, BlockState state,
                                                   CallbackInfoReturnable<Integer> callback) {
        Double input = DirectOverrides.get(level, pos, "input");
        if (input != null) callback.setReturnValue((int) Math.round(input));
    }

    /** Whether it counts as powered, which starts its clock. */
    @Override
    protected int getInputSignal(Level level, BlockPos pos, BlockState state) {
        Double input = DirectOverrides.get(level, pos, "input");
        return input != null ? (int) Math.round(input) : super.getInputSignal(level, pos, state);
    }
}
