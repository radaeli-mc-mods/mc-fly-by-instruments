package com.radaeli.aeronauticsflybyinstruments.mixin;

import com.radaeli.aeronauticsflybyinstruments.io.command.DirectOverrides;
import dev.simulated_team.simulated.content.blocks.redstone.redstone_accumulator.RedstoneAccumulatorBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lets an I/O Port make the accumulator add or subtract from any side. */
@Mixin(RedstoneAccumulatorBlock.class)
public abstract class RedstoneAccumulatorMixin implements DirectOverrides.Target {
    @Inject(method = "getUpdatedBlockstate", at = @At("RETURN"), cancellable = true)
    private void aeronauticsFlyByInstruments$count(BlockPos pos, BlockState state, Level level,
                                                   CallbackInfoReturnable<BlockState> callback) {
        Double add = DirectOverrides.get(level, pos, "add");
        Double subtract = DirectOverrides.get(level, pos, "subtract");
        if (add == null && subtract == null) return;
        BlockState result = callback.getReturnValue();
        if (add != null) result = result.setValue(BlockStateProperties.POWERED, add > 0);
        if (subtract != null) result = result.setValue(RedstoneAccumulatorBlock.SIDE_POWERED, subtract > 0);
        callback.setReturnValue(result);
    }
}
