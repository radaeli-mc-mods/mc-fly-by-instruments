package com.radaeli.aeronauticsflybyinstruments.io;

import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsEndpoint;
import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsNetworkManager;
import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import com.radaeli.aeronauticsflybyinstruments.integration.PeripheralBinding;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** The I/O Manager holds nothing of its own: it looks at the ports of its network when asked. */
public final class IoManagerBlockEntity extends BlockEntity implements AvionicsEndpoint {
    public static final String TYPE = "io_manager";

    private final PeripheralBinding<Object> peripheral = new PeripheralBinding<>(new Object());

    public IoManagerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.IO_MANAGER_ENTITY.get(), pos, state);
    }

    @Override
    public String avionicsType() {
        return TYPE;
    }

    public PeripheralBinding<Object> peripheral() {
        return peripheral;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide) AvionicsNetworkManager.markDirty(level);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null && !level.isClientSide) AvionicsNetworkManager.markDirty(level);
    }
}
