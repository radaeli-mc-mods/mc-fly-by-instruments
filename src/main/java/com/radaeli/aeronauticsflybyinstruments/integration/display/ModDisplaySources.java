package com.radaeli.aeronauticsflybyinstruments.integration.display;

import com.radaeli.aeronauticsflybyinstruments.AeronauticsFlyByInstruments;
import com.radaeli.aeronauticsflybyinstruments.block.ModBlocks;
import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.api.registry.CreateRegistries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Create Display Link sources of the flight instruments, and the blocks each one reads. */
public final class ModDisplaySources {
    public static final DeferredRegister<DisplaySource> SOURCES =
            DeferredRegister.create(CreateRegistries.DISPLAY_SOURCE, AeronauticsFlyByInstruments.MOD_ID);

    public static final DeferredHolder<DisplaySource, GpwsStatusDisplaySource> GPWS_STATUS =
            SOURCES.register("gpws_status", GpwsStatusDisplaySource::new);
    public static final DeferredHolder<DisplaySource, RadarAltimeterDisplaySource> RADAR_ALTIMETER =
            SOURCES.register("radar_altimeter", RadarAltimeterDisplaySource::new);
    public static final DeferredHolder<DisplaySource, AttitudeDisplaySource> ATTITUDE =
            SOURCES.register("attitude", AttitudeDisplaySource::new);
    public static final DeferredHolder<DisplaySource, TerrainScannerDisplaySource> TERRAIN_SCANNER =
            SOURCES.register("terrain_scanner", TerrainScannerDisplaySource::new);
    public static final DeferredHolder<DisplaySource, FmsDisplaySource> FMS =
            SOURCES.register("fms", FmsDisplaySource::new);
    public static final DeferredHolder<DisplaySource, SystemsStatusDisplaySource> SYSTEMS_STATUS =
            SOURCES.register("systems_status", SystemsStatusDisplaySource::new);
    public static final DeferredHolder<DisplaySource, SystemProbeDisplaySource> SYSTEM_PROBE =
            SOURCES.register("system_probe", SystemProbeDisplaySource::new);
    public static final DeferredHolder<DisplaySource, IoPortDisplaySource> IO_PORT =
            SOURCES.register("io_port", IoPortDisplaySource::new);

    private ModDisplaySources() {}

    public static void register(IEventBus modEventBus) {
        SOURCES.register(modEventBus);
        modEventBus.addListener(ModDisplaySources::onCommonSetup);
    }

    /** Block entity types and sources both exist only after registration. */
    private static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            DisplaySource.BY_BLOCK_ENTITY.add(ModBlocks.AVIONICS_COMPUTER_ENTITY.get(), GPWS_STATUS.get());
            DisplaySource.BY_BLOCK_ENTITY.add(ModBlocks.AVIONICS_COMPUTER_ENTITY.get(), SYSTEMS_STATUS.get());
            DisplaySource.BY_BLOCK_ENTITY.add(ModBlocks.SYSTEM_PROBE_ENTITY.get(), SYSTEM_PROBE.get());
            DisplaySource.BY_BLOCK_ENTITY.add(ModBlocks.IO_PORT_ENTITY.get(), IO_PORT.get());
            DisplaySource.BY_BLOCK_ENTITY.add(ModBlocks.RADAR_ALTIMETER_ENTITY.get(), RADAR_ALTIMETER.get());
            DisplaySource.BY_BLOCK_ENTITY.add(ModBlocks.ATTITUDE_REFERENCE_UNIT_ENTITY.get(), ATTITUDE.get());
            // Both scanners share one block entity type.
            DisplaySource.BY_BLOCK_ENTITY.add(ModBlocks.TERRAIN_SCANNER_ENTITY.get(), TERRAIN_SCANNER.get());
            DisplaySource.BY_BLOCK_ENTITY.add(ModBlocks.MODULAR_TABLE_ENTITY.get(), FMS.get());
        });
    }
}
