package com.radaeli.aeronauticsflybyinstruments.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.radaeli.aeronauticsflybyinstruments.io.command.DirectOverrides;
import dev.ryanhcode.offroad.content.blocks.wheel_mount.WheelMountBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Lets an I/O Port steer and brake a wheel from any side: its values stand in for the redstone beside and above it. */
@Mixin(WheelMountBlockEntity.class)
public abstract class WheelMountMixin {
    private static final String SIGNAL =
            "Lnet/minecraft/world/level/Level;getSignal(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)I";

    @WrapOperation(method = "getSteeringSignal", at = @At(value = "INVOKE", target = SIGNAL, ordinal = 0))
    private int aeronauticsFlyByInstruments$clockwise(Level level, BlockPos pos, Direction side, Operation<Integer> original) {
        Double steer = DirectOverrides.get(level, pos.relative(side.getOpposite()), "steer");
        return steer == null ? original.call(level, pos, side) : (int) Math.max(0, Math.round(steer));
    }

    @WrapOperation(method = "getSteeringSignal", at = @At(value = "INVOKE", target = SIGNAL, ordinal = 1))
    private int aeronauticsFlyByInstruments$counterClockwise(Level level, BlockPos pos, Direction side, Operation<Integer> original) {
        Double steer = DirectOverrides.get(level, pos.relative(side.getOpposite()), "steer");
        return steer == null ? original.call(level, pos, side) : (int) Math.max(0, -Math.round(steer));
    }

    @WrapOperation(method = {"sable$physicsTick", "tick"}, at = @At(value = "INVOKE", target = SIGNAL))
    private int aeronauticsFlyByInstruments$brake(Level level, BlockPos pos, Direction side, Operation<Integer> original) {
        Double brake = side == Direction.UP ? DirectOverrides.get(level, pos.below(), "brake") : null;
        return brake == null ? original.call(level, pos, side) : (int) Math.round(brake);
    }
}
