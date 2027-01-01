package com.radaeli.aeronauticsflybyinstruments.mixin;

import com.radaeli.aeronauticsflybyinstruments.io.command.DirectOverrides;
import dev.ryanhcode.offroad.content.blocks.wheel_mount.WheelMountBlock;
import org.spongepowered.asm.mixin.Mixin;

/** Marks the block whose entity {@link WheelMountMixin} changes. */
@Mixin(WheelMountBlock.class)
public abstract class WheelMountBlockMixin implements DirectOverrides.Target {
}
