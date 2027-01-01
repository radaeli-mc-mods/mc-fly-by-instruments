package com.radaeli.aeronauticsflybyinstruments.io;

import com.simibubi.create.api.schematic.nbt.PartialSafeNBT;
import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsEndpoint;
import com.radaeli.aeronauticsflybyinstruments.avionics.AvionicsNetworkManager;
import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import com.radaeli.aeronauticsflybyinstruments.integration.PeripheralBinding;
import com.radaeli.aeronauticsflybyinstruments.integration.PeripheralEvents;
import com.radaeli.aeronauticsflybyinstruments.io.flow.FlowKeeper;
import com.radaeli.aeronauticsflybyinstruments.network.FlowNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** The I/O Manager looks at the devices of its network when asked, and keeps and runs the flows that command them. */
public final class IoManagerBlockEntity extends BlockEntity implements AvionicsEndpoint, PartialSafeNBT {
    public static final String TYPE = "io_manager";

    private final PeripheralBinding<PeripheralEvents.Manager> peripheral =
            new PeripheralBinding<>(new PeripheralEvents.Manager() {});
    private final FlowKeeper flows = new FlowKeeper(this);

    public IoManagerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.IO_MANAGER_ENTITY.get(), pos, state);
    }

    @Override
    public String avionicsType() {
        return TYPE;
    }

    public PeripheralBinding<PeripheralEvents.Manager> peripheral() {
        return peripheral;
    }

    /** Server only. */
    public FlowKeeper flows() {
        return flows;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, IoManagerBlockEntity manager) {
        manager.flows.tick();
        manager.flows.tell(manager.peripheral.events());
        FlowNetwork.tick(manager);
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

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        flows.save(tag, true);
    }

    /** What a schematic printed in survival keeps. The flows find their devices again by id. */
    @Override
    public void writeSafe(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        flows.save(tag, false);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        flows.load(tag);
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        components.set(ModBlocks.FLOWS.get(), flows.cargo());
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        var cargo = input.get(ModBlocks.FLOWS.get());
        if (cargo != null) flows.unload(cargo);
    }

    /** The item holds the flows as a component, not as raw data too. */
    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove("Flows");
    }
}
